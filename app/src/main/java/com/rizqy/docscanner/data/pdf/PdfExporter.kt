package com.rizqy.docscanner.data.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.rizqy.docscanner.data.file.FileStorageManager
import com.rizqy.docscanner.data.image.ImageProcessor
import com.rizqy.docscanner.di.IoDispatcher
import com.rizqy.docscanner.domain.model.DocumentPage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min

/**
 * Builds a PDF where every page is an A4 sheet with the scan fitted inside a margin.
 *
 * PdfDocument works in PostScript points (1/72 inch), not pixels: using the bitmap
 * size directly would produce pages several times bigger than A4.
 */
@Singleton
class PdfExporter @Inject constructor(
    private val imageProcessor: ImageProcessor,
    private val storage: FileStorageManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    suspend fun export(pages: List<DocumentPage>, destination: File): File = withContext(ioDispatcher) {
        if (pages.isEmpty()) throw IOException("No pages to export")
        require(destination.absolutePath.startsWith(storage.documentsRoot.absolutePath)) {
            "PDF must be written inside app storage"
        }

        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, page ->
                val bitmap = imageProcessor.decode(File(page.processedPath), EXPORT_MAX_DIMENSION)
                try {
                    drawPage(document, bitmap, index)
                } finally {
                    bitmap.recycle()
                }
            }
            val temp = File(destination.parentFile, destination.name + ".tmp")
            temp.outputStream().use { document.writeTo(it) }
            if (destination.exists()) destination.delete()
            if (!temp.renameTo(destination)) {
                throw IOException("Could not write ${destination.absolutePath}")
            }
        } finally {
            document.close()
        }
        destination
    }

    suspend fun exportJpg(page: DocumentPage, destination: File): File = withContext(ioDispatcher) {
        val bitmap = imageProcessor.decode(File(page.processedPath), EXPORT_MAX_DIMENSION)
        try {
            imageProcessor.save(bitmap, destination, quality = 92)
        } finally {
            bitmap.recycle()
        }
    }

    suspend fun createThumbnail(page: DocumentPage, destination: File): File = withContext(ioDispatcher) {
        val bitmap = imageProcessor.decode(File(page.processedPath), THUMBNAIL_DIMENSION)
        try {
            imageProcessor.save(bitmap, destination, quality = 82)
        } finally {
            bitmap.recycle()
        }
    }

    private fun drawPage(document: PdfDocument, bitmap: Bitmap, index: Int) {
        val portrait = bitmap.height >= bitmap.width
        val pageWidth = if (portrait) A4_WIDTH else A4_HEIGHT
        val pageHeight = if (portrait) A4_HEIGHT else A4_WIDTH

        val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
        val page = document.startPage(info)
        try {
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val availableWidth = pageWidth - MARGIN * 2
            val availableHeight = pageHeight - MARGIN * 2
            val scale = min(
                availableWidth / bitmap.width.toFloat(),
                availableHeight / bitmap.height.toFloat(),
            )
            val drawWidth = bitmap.width * scale
            val drawHeight = bitmap.height * scale
            val left = (pageWidth - drawWidth) / 2f
            val top = (pageHeight - drawHeight) / 2f

            canvas.drawBitmap(
                bitmap,
                null,
                RectF(left, top, left + drawWidth, top + drawHeight),
                Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
            )
        } finally {
            document.finishPage(page)
        }
    }

    private companion object {
        const val A4_WIDTH = 595
        const val A4_HEIGHT = 842
        const val MARGIN = 12f
        const val EXPORT_MAX_DIMENSION = 2200
        const val THUMBNAIL_DIMENSION = 420
    }
}
