package com.rizqy.docscanner.domain.usecase

import android.net.Uri
import com.rizqy.docscanner.data.file.FileStorageManager
import com.rizqy.docscanner.data.image.ImageProcessor
import com.rizqy.docscanner.domain.model.DocumentPage
import com.rizqy.docscanner.domain.model.FilterType
import com.rizqy.docscanner.domain.model.Quad
import com.rizqy.docscanner.domain.repository.DocumentRepository
import com.rizqy.docscanner.domain.repository.SettingsRepository
import com.rizqy.docscanner.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * Copies one captured or imported page into the document folder, renders it and
 * stores the row. The untouched original is kept so crop, rotation and filter
 * stay reversible.
 *
 * When [replacePageId] is set the existing page keeps its order, but its image
 * and any attached signature are replaced.
 */
class CreatePageUseCase @Inject constructor(
    private val repository: DocumentRepository,
    private val storage: FileStorageManager,
    private val imageProcessor: ImageProcessor,
    private val settingsRepository: SettingsRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    suspend operator fun invoke(
        documentId: Long,
        source: Uri,
        corners: Quad? = null,
        filter: FilterType? = null,
        replacePageId: Long? = null,
    ): Long = withContext(ioDispatcher) {
        val settings = settingsRepository.current()
        val appliedFilter = filter ?: settings.defaultFilter

        val existingPages = repository.getDocument(documentId)?.pages.orEmpty()
        val replacing = replacePageId?.let { pageId ->
            existingPages.firstOrNull { it.id == pageId }
                ?: error("Page $pageId does not belong to document $documentId")
        }

        val original = replacing?.let { File(it.originalPath) }
            ?: storage.newOriginalFile(documentId)
        storage.copyInto(source, original)

        val processed = replacing?.let { File(it.processedPath) }
            ?: storage.newProcessedFile(documentId)
        val bitmap = imageProcessor.render(
            original = original,
            corners = corners,
            rotationDegrees = 0,
            filter = appliedFilter,
            maxDimension = settings.quality.maxDimension,
        )
        try {
            imageProcessor.save(bitmap, processed)
        } finally {
            bitmap.recycle()
        }

        if (replacing != null) {
            // The new photo invalidates a signature drawn on the old one.
            storage.deleteSignatureFiles(documentId, replacing.id)
            repository.updatePage(
                replacing.copy(
                    filter = appliedFilter,
                    rotationDegrees = 0,
                    corners = corners,
                    recognizedText = null,
                ),
            )
            replacing.id
        } else {
            val nextOrder = (existingPages.maxOfOrNull { it.order } ?: -1) + 1
            repository.addPage(
                DocumentPage(
                    documentId = documentId,
                    originalPath = original.absolutePath,
                    processedPath = processed.absolutePath,
                    order = nextOrder,
                    filter = appliedFilter,
                    rotationDegrees = 0,
                    corners = corners,
                ),
            )
        }
    }

    /** Convenience overload for flows that already hold a plain file. */
    suspend operator fun invoke(
        documentId: Long,
        sourceFile: File,
        corners: Quad?,
        filter: FilterType? = null,
        replacePageId: Long? = null,
    ): Long = invoke(
        documentId = documentId,
        source = Uri.fromFile(sourceFile),
        corners = corners,
        filter = filter,
        replacePageId = replacePageId,
    )
}
