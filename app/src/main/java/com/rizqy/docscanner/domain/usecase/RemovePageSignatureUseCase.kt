package com.rizqy.docscanner.domain.usecase

import com.rizqy.docscanner.data.file.FileStorageManager
import com.rizqy.docscanner.domain.model.DocumentPage
import com.rizqy.docscanner.domain.repository.DocumentRepository
import com.rizqy.docscanner.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Removes the page signature file and re-renders the page without it. */
class RemovePageSignatureUseCase @Inject constructor(
    private val repository: DocumentRepository,
    private val storage: FileStorageManager,
    private val renderPage: RenderPageUseCase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    suspend operator fun invoke(page: DocumentPage): DocumentPage = withContext(ioDispatcher) {
        storage.deleteSignatureFiles(page.documentId, page.id)
        val rendered = renderPage(page)
        repository.updatePage(rendered)
        rendered
    }
}
