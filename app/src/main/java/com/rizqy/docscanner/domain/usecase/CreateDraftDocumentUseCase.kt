package com.rizqy.docscanner.domain.usecase

import com.rizqy.docscanner.domain.repository.DocumentRepository
import com.rizqy.docscanner.domain.util.FileNames
import javax.inject.Inject

/** Creates the hidden draft a scan session writes into. */
class CreateDraftDocumentUseCase @Inject constructor(
    private val repository: DocumentRepository,
) {
    suspend operator fun invoke(title: String = FileNames.defaultDocumentTitle()): Long =
        repository.createDraft(title)
}
