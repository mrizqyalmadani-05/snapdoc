package com.rizqy.docscanner.domain.usecase

import android.graphics.Bitmap
import com.rizqy.docscanner.data.file.FileStorageManager
import com.rizqy.docscanner.data.image.ImageProcessor
import com.rizqy.docscanner.domain.model.DocumentPage
import com.rizqy.docscanner.domain.repository.DocumentRepository
import com.rizqy.docscanner.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Stores the drawn signature next to the document and re-renders the page from
 * its original image. The drawing itself is never modified or rotated, so the
 * signature survives later crop/filter/rotate edits.
 */
class SignPageUseCase @Inject constructor(
    private val repository: DocumentRepository,
    private val storage: FileStorageManager,
    private val imageProcessor: ImageProcessor,
    private val renderPage: RenderPageUseCase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    suspend operator fun invoke(page: DocumentPage, drawing: Bitmap): DocumentPage =
        withContext(ioDispatcher) {
            try {
                imageProcessor.saveSignature(
                    drawing,
                    storage.signatureFile(page.documentId, page.id),
                )
            } finally {
                drawing.recycle()
            }
            val rendered = renderPage(page)
            repository.updatePage(rendered)
            rendered
        }
}
