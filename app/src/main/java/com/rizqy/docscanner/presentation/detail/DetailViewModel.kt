package com.rizqy.docscanner.presentation.detail

import android.net.Uri
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rizqy.docscanner.domain.model.Document
import com.rizqy.docscanner.domain.model.ExportFormat
import com.rizqy.docscanner.domain.repository.DocumentRepository
import com.rizqy.docscanner.domain.repository.SettingsRepository
import com.rizqy.docscanner.domain.usecase.DeleteDocumentUseCase
import com.rizqy.docscanner.domain.usecase.ExportPdfUseCase
import com.rizqy.docscanner.domain.usecase.PrepareShareUseCase
import com.rizqy.docscanner.domain.usecase.RecognizeDocumentTextUseCase
import com.rizqy.docscanner.domain.usecase.RenameDocumentUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class DetailMessage {
    SHARE_FAILED,
    EXPORT_DONE,
    OCR_EMPTY,
    GENERIC_FAILURE,
}

data class DetailUiState(
    val isBusy: Boolean = false,
    val shareUris: List<Uri>? = null,
    val shareMime: String = "application/pdf",
    val ocrText: String? = null,
    val message: DetailMessage? = null,
    val defaultFormat: ExportFormat = ExportFormat.PDF,
)

sealed interface DetailEvent {
    data object Deleted : DetailEvent
}

@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val repository: DocumentRepository,
    private val settingsRepository: SettingsRepository,
    private val prepareShare: PrepareShareUseCase,
    private val exportPdf: ExportPdfUseCase,
    private val recognizeText: RecognizeDocumentTextUseCase,
    private val renameDocument: RenameDocumentUseCase,
    private val deleteDocument: DeleteDocumentUseCase,
) : ViewModel() {

    private val documentId: Long = savedStateHandle.get<Long>("documentId") ?: 0L

    val document: StateFlow<Document?> = repository.observeDocument(documentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private val _events = Channel<DetailEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val format = runCatching { settingsRepository.settings.first().defaultFormat }.getOrNull()
            if (format != null) _uiState.update { it.copy(defaultFormat = format) }
        }
    }

    fun share(format: ExportFormat = _uiState.value.defaultFormat) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            runCatching { prepareShare(documentId, format) }
                .onSuccess { uris ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            shareUris = uris,
                            shareMime = if (format == ExportFormat.PDF) "application/pdf" else "image/jpeg",
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(isBusy = false, message = DetailMessage.SHARE_FAILED)
                    }
                }
        }
    }

    /**
     * Writes the exported PDF into a location the user picked with the system
     * file picker. No storage permission is needed: the picker grants access
     * to the chosen document only.
     */
    fun exportTo(target: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            runCatching {
                val pdf = exportPdf(documentId)
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(target)
                        ?: error("Cannot open the selected file")
                    output.use { stream ->
                        pdf.inputStream().use { input -> input.copyTo(stream) }
                    }
                }
            }
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(isBusy = false, message = DetailMessage.EXPORT_DONE)
                    }
                }
                .onFailure {
                    _uiState.update { state ->
                        state.copy(isBusy = false, message = DetailMessage.GENERIC_FAILURE)
                    }
                }
        }
    }

    fun extractText() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            runCatching { recognizeText(documentId) }
                .onSuccess { text ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            ocrText = text.ifBlank { null },
                            message = if (text.isBlank()) DetailMessage.OCR_EMPTY else null,
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(isBusy = false, message = DetailMessage.GENERIC_FAILURE) }
                }
        }
    }

    fun rename(title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { runCatching { renameDocument(documentId, title) } }
    }

    fun delete() {
        viewModelScope.launch {
            runCatching { deleteDocument(documentId) }
                .onSuccess { _events.send(DetailEvent.Deleted) }
                .onFailure { _uiState.update { it.copy(message = DetailMessage.GENERIC_FAILURE) } }
        }
    }

    fun consumeShare() {
        _uiState.update { it.copy(shareUris = null) }
    }

    fun dismissOcr() {
        _uiState.update { it.copy(ocrText = null) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
