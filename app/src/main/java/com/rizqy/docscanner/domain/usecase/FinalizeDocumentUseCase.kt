package com.rizqy.docscanner.domain.usecase

import android.net.Uri
import com.rizqy.docscanner.data.file.FileStorageManager
import com.rizqy.docscanner.data.pdf.PdfExporter
import com.rizqy.docscanner.domain.model.ExportFormat
import com.rizqy.docscanner.domain.repository.DocumentRepository
import com.rizqy.docscanner.domain.util.FileNames
import java.io.File
import javax.inject.Inject

/**
 * Turns a draft into a real document: exports the PDF, builds a thumbnail and
 * stores the final title. Also returns the files that should be shared.
 */
class FinalizeDocumentUseCase @Inject constructor(
    private val repository: DocumentRepository,
    private val pdfExporter: PdfExporter,
    private val storage: FileStorageManager,
    private val exportPdf: ExportPdfUseCase,
) {

    suspend operator fun invoke(
        documentId: Long,
        title: String,
        format: ExportFormat,
    ): File {
        val document = repository.getDocument(documentId)
            ?: error("Document $documentId not found")
        require(document.pages.isNotEmpty()) { "Document has no pages" }

        val safeTitle = FileNames.sanitize(title, FileNames.defaultDocumentTitle())
        val pdf: File = exportPdf(documentId)
        val thumbnail = pdfExporter.createThumbnail(
            document.pages.first(),
            storage.thumbnailFile(documentId),
        )

        repository.finalizeDocument(
            id = documentId,
            title = safeTitle,
            pdfPath = pdf.absolutePath,
            thumbnailPath = thumbnail.absolutePath,
        )

        return when (format) {
            ExportFormat.PDF -> pdf
            ExportFormat.JPG -> File(document.pages.first().processedPath)
        }
    }
}
