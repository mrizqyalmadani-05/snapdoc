package com.rizqy.docscanner.domain.usecase

import com.rizqy.docscanner.domain.ocr.TextRecognizerService
import com.rizqy.docscanner.domain.repository.DocumentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Runs OCR over every page and stores the text so the home search can match it.
 * Returns the concatenated text of the document.
 */
class RecognizeDocumentTextUseCase @Inject constructor(
    private val repository: DocumentRepository,
    private val recognizer: TextRecognizerService,
) {
    suspend operator fun invoke(documentId: Long): String = withContext(Dispatchers.IO) {
        val document = repository.getDocument(documentId)
            ?: error("Document $documentId not found")

        val builder = StringBuilder()
        for (page in document.pages) {
            val text = runCatching { recognizer.recognize(page.processedPath) }.getOrDefault("")
            if (text.isNotBlank()) {
                repository.setPageText(page.id, text)
                if (builder.isNotEmpty()) builder.append("\n\n")
                builder.append(text.trim())
            }
        }
        builder.toString()
    }
}
