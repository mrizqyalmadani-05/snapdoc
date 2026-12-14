package com.rizqy.docscanner.presentation.scan

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rizqy.docscanner.data.file.FileStorageManager
import com.rizqy.docscanner.data.image.ImageProcessor
import com.rizqy.docscanner.domain.model.FilterType
import com.rizqy.docscanner.domain.model.Quad
import com.rizqy.docscanner.domain.repository.DocumentRepository
import com.rizqy.docscanner.domain.scanner.DocumentScanner
import com.rizqy.docscanner.domain.usecase.CreateDraftDocumentUseCase
import com.rizqy.docscanner.domain.usecase.CreatePageUseCase
import com.rizqy.docscanner.domain.usecase.DeleteDocumentUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

enum class ScanError {
    AUTO_SCAN_FAILED,
    AUTO_SCAN_UNAVAILABLE,
    CAPTURE_FAILED,
    IMPORT_FAILED,
    EMPTY_DOCUMENT,
}

data class ScanUiState(
    val autoAvailable: Boolean = true,
    val pageCount: Int = 0,
    val isProcessing: Boolean = false,
    val error: ScanError? = null,
)

sealed interface ScanEvent {
    data class OpenEditor(val documentId: Long) : ScanEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ScanViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: DocumentRepository,
    private val createDraft: CreateDraftDocumentUseCase,
    private val createPage: CreatePageUseCase,
    private val deleteDocument: DeleteDocumentUseCase,
    private val storage: FileStorageManager,
    private val imageProcessor: ImageProcessor,
    private val scanner: DocumentScanner,
) : ViewModel() {

    private val requestedDocumentId: Long = savedStateHandle.get<Long>("documentId") ?: 0L
    private val replacePageId: Long? =
        savedStateHandle.get<Long>("replacePageId")?.takeIf { it > 0L }
    private var documentId: Long = requestedDocumentId

    private val currentDocumentId = MutableStateFlow(requestedDocumentId)

    private val _uiState = MutableStateFlow(ScanUiState(autoAvailable = scanner.isAvailable()))
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    private val _preview = MutableStateFlow<Bitmap?>(null)
    val preview: StateFlow<Bitmap?> = _preview.asStateFlow()

    private val _events = Channel<ScanEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var pendingCapture: File? = null

    init {
        viewModelScope.launch {
            currentDocumentId
                .filter { it != 0L }
                .flatMapLatest { id -> repository.observeDocument(id) }
                .collect { document ->
                    _uiState.update { it.copy(pageCount = document?.pages?.size ?: 0) }
                }
        }
    }

    fun newCaptureFile(): File = storage.cameraTempFile()

    fun onCaptureSaved(file: File) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.Default) {
                runCatching { imageProcessor.decode(file, PREVIEW_DIMENSION) }.getOrNull()
            }
            if (bitmap == null) {
                file.delete()
                _uiState.update { it.copy(error = ScanError.CAPTURE_FAILED) }
                return@launch
            }
            pendingCapture = file
            _preview.value = bitmap
        }
    }

    fun onCaptureFailed() {
        _uiState.update { it.copy(error = ScanError.CAPTURE_FAILED) }
    }

    fun cancelCornerAdjust() {
        pendingCapture?.delete()
        pendingCapture = null
        _preview.value = null
    }

    fun confirmCorners(corners: Quad) {
        val source = pendingCapture ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val result = runCatching {
                val id = ensureDraft()
                createPage(
                    documentId = id,
                    sourceFile = source,
                    corners = corners,
                    replacePageId = replacePageId,
                )
                id
            }
            source.delete()
            pendingCapture = null
            _preview.value = null
            _uiState.update { it.copy(isProcessing = false) }
            result
                .onSuccess { id -> onPageAdded(id) }
                .onFailure {
                    _uiState.update { state -> state.copy(error = ScanError.CAPTURE_FAILED) }
                }
        }
    }

    /**
     * Imports pictures chosen in the system photo picker. Imported pages keep
     * their original colours; the user can crop or filter them in the editor.
     */
    fun importFromGallery(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val result = runCatching {
                val id = ensureDraft()
                val replacing = replacePageId
                if (replacing != null) {
                    createPage(
                        documentId = id,
                        source = uris.first(),
                        filter = FilterType.COLOR,
                        replacePageId = replacing,
                    )
                } else {
                    uris.forEach { uri ->
                        createPage(
                            documentId = id,
                            source = uri,
                            filter = FilterType.COLOR,
                        )
                    }
                }
                id
            }
            _uiState.update { it.copy(isProcessing = false) }
            result
                .onSuccess { id -> onPageAdded(id) }
                .onFailure { _uiState.update { state -> state.copy(error = ScanError.IMPORT_FAILED) } }
        }
    }

    fun startAutoScan(activity: Activity, onIntentSender: (IntentSender) -> Unit) {
        if (!_uiState.value.autoAvailable) {
            _uiState.update { it.copy(error = ScanError.AUTO_SCAN_UNAVAILABLE) }
            return
        }
        viewModelScope.launch {
            runCatching { scanner.createScanIntentSender(activity) }
                .onSuccess(onIntentSender)
                .onFailure {
                    _uiState.update { state ->
                        state.copy(error = ScanError.AUTO_SCAN_UNAVAILABLE)
                    }
                }
        }
    }

    fun onAutoScanResult(resultIntent: Intent) {
        val uris = scanner.parseResult(resultIntent)
        if (uris.isEmpty()) {
            _uiState.update { it.copy(error = ScanError.AUTO_SCAN_FAILED) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val result = runCatching {
                val id = ensureDraft()
                uris.forEach { uri -> createPage(documentId = id, source = uri, corners = null) }
                id
            }
            _uiState.update { it.copy(isProcessing = false) }
            result
                .onSuccess { id ->
                    if (replacePageId != null) {
                        _events.send(ScanEvent.OpenEditor(id))
                    } else if (requestedDocumentId == 0L) {
                        _events.send(ScanEvent.OpenEditor(id))
                    }
                }
                .onFailure { _uiState.update { it.copy(error = ScanError.AUTO_SCAN_FAILED) } }
        }
    }

    fun finish() {
        viewModelScope.launch {
            val id = documentId
            if (id == 0L) {
                _uiState.update { it.copy(error = ScanError.EMPTY_DOCUMENT) }
                return@launch
            }
            val pages = repository.countPages(id)
            if (pages == 0) {
                _uiState.update { it.copy(error = ScanError.EMPTY_DOCUMENT) }
                return@launch
            }
            _events.send(ScanEvent.OpenEditor(id))
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    /**
     * Called when the user leaves the scan screen without finishing. A draft
     * created by this session is removed so no pages are left behind; drafts
     * belonging to a document the user opened for "add page" are kept.
     */
    fun discardDraft() {
        val id = documentId
        if (requestedDocumentId != 0L || id == 0L) return
        documentId = 0L
        currentDocumentId.value = 0L
        pendingCapture?.delete()
        pendingCapture = null
        _preview.value = null
        viewModelScope.launch { runCatching { deleteDocument(id) } }
    }

    private suspend fun ensureDraft(): Long {
        if (documentId == 0L) {
            documentId = createDraft()
            currentDocumentId.value = documentId
        }
        return documentId
    }

    /**
     * After a page is stored: a replacement goes straight back to the editor,
     * a brand new document opens the editor, and adding pages to an existing
     * document stays on the camera so several pages can be captured in a row.
     */
    private suspend fun onPageAdded(id: Long) {
        if (replacePageId != null || requestedDocumentId == 0L) {
            _events.send(ScanEvent.OpenEditor(id))
        }
    }

    private companion object {
        const val PREVIEW_DIMENSION = 1600
    }
}
