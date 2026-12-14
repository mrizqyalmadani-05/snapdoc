package com.rizqy.docscanner.domain.usecase

import com.rizqy.docscanner.data.file.FileStorageManager
import com.rizqy.docscanner.domain.repository.DocumentRepository
import javax.inject.Inject

/**
 * Runs once when the home screen starts: removes scan sessions that were
 * abandoned (process death, user pressing back) and folders without a row.
 */
class StartupCleanupUseCase @Inject constructor(
    private val repository: DocumentRepository,
    private val storage: FileStorageManager,
) {
    suspend operator fun invoke() {
        repository.deleteAbandonedDrafts()
        storage.sweepOrphanFolders(repository.allDocumentIds())
    }
}
