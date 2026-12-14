package com.rizqy.docscanner.domain.usecase

import com.rizqy.docscanner.domain.repository.DocumentRepository
import javax.inject.Inject

class DeleteDocumentUseCase @Inject constructor(
    private val repository: DocumentRepository,
) {
    suspend operator fun invoke(documentId: Long) = repository.deleteDocument(documentId)
}
