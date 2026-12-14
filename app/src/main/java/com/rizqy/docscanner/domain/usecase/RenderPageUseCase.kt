package com.rizqy.docscanner.domain.usecase

import com.rizqy.docscanner.data.file.FileStorageManager
import com.rizqy.docscanner.data.image.ImageProcessor
import com.rizqy.docscanner.di.IoDispatcher
import com.rizqy.docscanner.domain.model.DocumentPage
import com.rizqy.docscanner.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * Re-renders a page from its original image after crop, rotation or filter changes.
 * Returns the page with the same paths; the caller persists the changes.
 */
class RenderPageUseCase @Inject constructor(
    private val imageProcessor: ImageProcessor,
    private val settingsRepository: SettingsRepository,
    private val storage: FileStorageManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    suspend operator fun invoke(page: DocumentPage): DocumentPage = withContext(ioDispatcher) {
        val settings = settingsRepository.current()
        val signature = storage.signatureFile(page.documentId, page.id)
            .takeIf { it.exists() }
        val placement = storage.readSignaturePlacement(page.documentId, page.id)
        val bitmap = imageProcessor.render(
            original = File(page.originalPath),
            corners = page.corners,
            rotationDegrees = page.rotationDegrees,
            filter = page.filter,
            maxDimension = settings.quality.maxDimension,
            signature = signature,
            placement = placement,
        )
        try {
            imageProcessor.save(bitmap, File(page.processedPath))
        } finally {
            bitmap.recycle()
        }
        page
    }
}
