package com.rizqy.docscanner.domain.usecase

import com.rizqy.docscanner.data.file.FileStorageManager
import com.rizqy.docscanner.data.pdf.PdfExporter
import com.rizqy.docscanner.domain.repository.DocumentRepository
import java.io.File
import javax.inject.Inject

/** Exports the current pages to a PDF and remembers the path on the document. */
class ExportPdfUseCase @Inject constructor(
    private val repository: DocumentRepository,
    private val pdfExporter: PdfExporter,
    private val storage: FileStorageManager,
) {
    suspend operator fun invoke(documentId: Long): File {
        val document = repository.getDocument(documentId)
            ?: error("Document $documentId not found")
        val file = pdfExporter.export(document.pages, storage.exportPdfFile(documentId))
        repository.setPdfPath(documentId, file.absolutePath)
        return file
    }
}
