package com.rizqy.docscanner.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rizqy.docscanner.domain.model.DocumentSummary
import com.rizqy.docscanner.domain.repository.DocumentRepository
import com.rizqy.docscanner.domain.usecase.DeleteDocumentUseCase
import com.rizqy.docscanner.domain.usecase.RenameDocumentUseCase
import com.rizqy.docscanner.domain.usecase.StartupCleanupUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SortMode { RECENT, NAME }

data class HomeUiState(
    val documents: List<DocumentSummary> = emptyList(),
    val isLoading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: DocumentRepository,
    private val deleteDocument: DeleteDocumentUseCase,
    private val renameDocument: RenameDocumentUseCase,
    private val startupCleanup: StartupCleanupUseCase,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val sortMode = MutableStateFlow(SortMode.RECENT)

    init {
        viewModelScope.launch { runCatching { startupCleanup() } }
    }

    val uiState: StateFlow<HomeUiState> =
        combine(query.debounce(220), sortMode) { text, sort -> text to sort }
            .flatMapLatest { (text, sort) ->
                repository.observeSummaries(text).map { documents ->
                    val ordered = if (sort == SortMode.NAME) {
                        documents.sortedBy { it.title.lowercase() }
                    } else {
                        documents
                    }
                    HomeUiState(documents = ordered, isLoading = false)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = HomeUiState(),
            )

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun onSortChange(mode: SortMode) {
        sortMode.value = mode
    }

    fun delete(documentId: Long) {
        viewModelScope.launch { runCatching { deleteDocument(documentId) } }
    }

    fun rename(documentId: Long, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { runCatching { renameDocument(documentId, title) } }
    }
}
