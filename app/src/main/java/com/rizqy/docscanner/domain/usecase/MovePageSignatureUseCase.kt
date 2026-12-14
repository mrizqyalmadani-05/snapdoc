package com.rizqy.docscanner.domain.usecase

import com.rizqy.docscanner.data.file.FileStorageManager
import com.rizqy.docscanner.domain.model.DocumentPage
import com.rizqy.docscanner.domain.repository.DocumentRepository
import com.rizqy.docscanner.domain.util.SignaturePlacement
import com.rizqy.docscanner.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Stores a new position/size for a signature and re-renders the page so the
 * moved signature is baked into the processed image used by previews, PDF and
 * sharing. The drawing itself is untouched, so the position can change again.
 */
class MovePageSignatureUseCase @Inject constructor(
    private val repository: DocumentRepository,
    private val storage: FileStorageManager,
    private val renderPage: RenderPageUseCase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    suspend operator fun invoke(
        page: DocumentPage,
        placement: SignaturePlacement,
    ): DocumentPage = withContext(ioDispatcher) {
        storage.writeSignaturePlacement(page.documentId, page.id, placement)
        val rendered = renderPage(page)
        repository.updatePage(rendered)
        rendered
    }
}
