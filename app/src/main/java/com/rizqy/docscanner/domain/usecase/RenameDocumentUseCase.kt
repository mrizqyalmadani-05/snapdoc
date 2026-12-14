package com.rizqy.docscanner.domain.usecase

import com.rizqy.docscanner.domain.repository.DocumentRepository
import com.rizqy.docscanner.domain.util.FileNames
import javax.inject.Inject

class RenameDocumentUseCase @Inject constructor(
    private val repository: DocumentRepository,
) {
    suspend operator fun invoke(documentId: Long, title: String) {
        val current = repository.getDocument(documentId) ?: return
        val safeTitle = FileNames.sanitize(title, current.title)
        repository.renameDocument(documentId, safeTitle)
    }
}
