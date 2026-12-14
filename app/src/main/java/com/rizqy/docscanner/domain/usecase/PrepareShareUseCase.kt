package com.rizqy.docscanner.domain.usecase

import android.net.Uri
import com.rizqy.docscanner.data.file.FileStorageManager
import com.rizqy.docscanner.data.pdf.PdfExporter
import com.rizqy.docscanner.domain.model.ExportFormat
import com.rizqy.docscanner.domain.repository.DocumentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** Produces the content URIs that are handed to ACTION_SEND. */
class PrepareShareUseCase @Inject constructor(
    private val repository: DocumentRepository,
    private val pdfExporter: PdfExporter,
    private val storage: FileStorageManager,
    private val exportPdf: ExportPdfUseCase,
) {

    suspend operator fun invoke(documentId: Long, format: ExportFormat): List<Uri> =
        withContext(Dispatchers.IO) {
            val document = repository.getDocument(documentId)
                ?: error("Document $documentId not found")
            if (document.pages.isEmpty()) error("Document has no pages")

            val files: List<File> = when (format) {
                ExportFormat.PDF -> listOf(exportPdf(documentId))
                ExportFormat.JPG -> document.pages.mapIndexed { index, page ->
                    pdfExporter.exportJpg(page, storage.exportJpgFile(documentId, index))
                }
            }
            files.map { storage.contentUri(it) }
        }
}
