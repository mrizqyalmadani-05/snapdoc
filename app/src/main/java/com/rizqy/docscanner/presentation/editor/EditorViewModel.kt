package com.rizqy.docscanner.presentation.editor

import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rizqy.docscanner.data.file.FileStorageManager
import com.rizqy.docscanner.data.image.ImageProcessor
import com.rizqy.docscanner.domain.model.Document
import com.rizqy.docscanner.domain.model.DocumentPage
import com.rizqy.docscanner.domain.model.ExportFormat
import com.rizqy.docscanner.domain.model.FilterType
import com.rizqy.docscanner.domain.model.Quad
import com.rizqy.docscanner.domain.repository.DocumentRepository
import com.rizqy.docscanner.domain.repository.SettingsRepository
import com.rizqy.docscanner.domain.util.SignaturePlacement
import com.rizqy.docscanner.domain.usecase.DeleteDocumentUseCase
import com.rizqy.docscanner.domain.usecase.FinalizeDocumentUseCase
import com.rizqy.docscanner.domain.usecase.MovePageSignatureUseCase
import com.rizqy.docscanner.domain.usecase.RemovePageSignatureUseCase
import com.rizqy.docscanner.domain.usecase.RenderPageUseCase
import com.rizqy.docscanner.domain.usecase.SignPageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

enum class EditorValidationError { EMPTY_TITLE, NO_PAGES }

data class EditorUiState(
    val isProcessing: Boolean = false,
    val isSaving: Boolean = false,
    val defaultFormat: ExportFormat = ExportFormat.PDF,
    val validationError: EditorValidationError? = null,
    val failed: Boolean = false,
)

sealed interface EditorEvent {
    data class Saved(val documentId: Long) : EditorEvent
}

@HiltViewModel
class EditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: DocumentRepository,
    private val renderPage: RenderPageUseCase,
    private val finalizeDocument: FinalizeDocumentUseCase,
    private val deleteDocument: DeleteDocumentUseCase,
    private val signPageUseCase: SignPageUseCase,
    private val removePageSignatureUseCase: RemovePageSignatureUseCase,
    private val movePageSignatureUseCase: MovePageSignatureUseCase,
    private val settingsRepository: SettingsRepository,
    private val imageProcessor: ImageProcessor,
    private val storage: FileStorageManager,
) : ViewModel() {

    private val documentId: Long = savedStateHandle.get<Long>("documentId") ?: 0L

    val document: StateFlow<Document?> = repository.observeDocument(documentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val _events = Channel<EditorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val settings = runCatching { settingsRepository.current() }.getOrNull()
            if (settings != null) {
                _uiState.update { it.copy(defaultFormat = settings.defaultFormat) }
            }
        }
    }

    fun rotate(pageIndex: Int) = mutatePage(pageIndex) { page ->
        page.copy(rotationDegrees = (page.rotationDegrees + 90) % 360)
    }

    fun setFilter(pageIndex: Int, filter: FilterType) = mutatePage(pageIndex) { page ->
        page.copy(filter = filter)
    }

    fun applyCorners(pageIndex: Int, corners: Quad?) = mutatePage(pageIndex) { page ->
        page.copy(corners = corners)
    }

    fun signPage(pageIndex: Int, drawing: Bitmap) {
        val page = document.value?.pages?.getOrNull(pageIndex) ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            runCatching { signPageUseCase(page, drawing) }
                .onFailure { _uiState.update { state -> state.copy(failed = true) } }
            _uiState.update { it.copy(isProcessing = false) }
        }
    }

    fun removeSignature(pageIndex: Int) {
        val page = document.value?.pages?.getOrNull(pageIndex) ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            runCatching { removePageSignatureUseCase(page) }
                .onFailure { _uiState.update { state -> state.copy(failed = true) } }
            _uiState.update { it.copy(isProcessing = false) }
        }
    }

    fun moveSignature(pageIndex: Int, placement: SignaturePlacement) {
        val page = document.value?.pages?.getOrNull(pageIndex) ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            runCatching { movePageSignatureUseCase(page, placement) }
                .onFailure { _uiState.update { state -> state.copy(failed = true) } }
            _uiState.update { it.copy(isProcessing = false) }
        }
    }

    /** Position last saved for the page, or null when it still uses the default corner. */
    fun signaturePlacement(pageId: Long): SignaturePlacement? =
        storage.readSignaturePlacement(documentId, pageId)

    /** Renders the page without the signature, to be used as a clean reference. */
    suspend fun loadUnsignedPreview(page: DocumentPage): Bitmap? = withContext(Dispatchers.Default) {
        runCatching {
            val settings = settingsRepository.current()
            val bitmap = imageProcessor.render(
                original = File(page.originalPath),
                corners = page.corners,
                rotationDegrees = page.rotationDegrees,
                filter = page.filter,
                maxDimension = PREVIEW_DIMENSION,
            )
            bitmap
        }.getOrNull()
    }

    /** Decodes the stored signature drawing, if there is one. */
    suspend fun loadSignature(pageId: Long): Bitmap? = withContext(Dispatchers.Default) {
        val file = storage.signatureFile(documentId, pageId)
        runCatching { imageProcessor.decode(file, PREVIEW_DIMENSION) }.getOrNull()
    }

    fun deletePage(pageIndex: Int) {
        val page = document.value?.pages?.getOrNull(pageIndex) ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            runCatching {
                repository.deletePage(page.id, page.documentId)
                document.value?.pages
                    ?.filter { it.id != page.id }
                    ?.mapIndexed { index, remaining -> remaining.id to index }
                    ?.let { repository.reorderPages(page.documentId, it.map { pair -> pair.first }) }
            }.onFailure { _uiState.update { state -> state.copy(failed = true) } }
            _uiState.update { it.copy(isProcessing = false) }
        }
    }

    fun save(title: String, format: ExportFormat) {
        val current = document.value
        if (title.isBlank()) {
            _uiState.update { it.copy(validationError = EditorValidationError.EMPTY_TITLE) }
            return
        }
        if (current == null || current.pages.isEmpty()) {
            _uiState.update { it.copy(validationError = EditorValidationError.NO_PAGES) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, validationError = null) }
            runCatching { finalizeDocument(documentId, title, format) }
                .onSuccess { _events.send(EditorEvent.Saved(documentId)) }
                .onFailure { _uiState.update { state -> state.copy(failed = true) } }
            _uiState.update { it.copy(isSaving = false) }
        }
    }

    fun clearValidationError() {
        _uiState.update { it.copy(validationError = null) }
    }

    fun clearFailure() {
        _uiState.update { it.copy(failed = false) }
    }

    /** Drops the scan session when the user leaves without saving the document. */
    fun discardDraftIfNeeded() {
        val current = document.value ?: return
        if (!current.isDraft) return
        viewModelScope.launch { runCatching { deleteDocument(current.id) } }
    }

    fun pageHasSignature(pageId: Long): Boolean = storage.signatureExists(documentId, pageId)

    suspend fun loadPreview(path: String): Bitmap? = withContext(Dispatchers.Default) {
        runCatching { imageProcessor.decode(File(path), PREVIEW_DIMENSION) }.getOrNull()
    }

    private fun mutatePage(pageIndex: Int, transform: (DocumentPage) -> DocumentPage) {
        val page = document.value?.pages?.getOrNull(pageIndex) ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            runCatching {
                val rendered = renderPage(transform(page))
                repository.updatePage(rendered)
            }.onFailure { _uiState.update { state -> state.copy(failed = true) } }
            _uiState.update { it.copy(isProcessing = false) }
        }
    }

    private companion object {
        const val PREVIEW_DIMENSION = 1400
    }
}
