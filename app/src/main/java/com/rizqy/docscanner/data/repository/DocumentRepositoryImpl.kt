package com.rizqy.docscanner.data.repository

import com.rizqy.docscanner.data.file.FileStorageManager
import com.rizqy.docscanner.data.local.DocumentDao
import com.rizqy.docscanner.data.local.entity.DocumentEntity
import com.rizqy.docscanner.data.mapper.toDomain
import com.rizqy.docscanner.data.mapper.toEntity
import com.rizqy.docscanner.di.IoDispatcher
import com.rizqy.docscanner.domain.model.Document
import com.rizqy.docscanner.domain.model.DocumentPage
import com.rizqy.docscanner.domain.model.DocumentSummary
import com.rizqy.docscanner.domain.repository.DocumentRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DocumentRepositoryImpl @Inject constructor(
    private val dao: DocumentDao,
    private val storage: FileStorageManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : DocumentRepository {

    override fun observeSummaries(query: String): Flow<List<DocumentSummary>> =
        dao.observeSummaries(query.trim()).map { rows -> rows.map { it.toDomain() } }

    override fun observeDocument(id: Long): Flow<Document?> =
        dao.observeDocumentWithPages(id).map { it?.toDomain() }

    override suspend fun getDocument(id: Long): Document? = withContext(ioDispatcher) {
        dao.getDocumentWithPages(id)?.toDomain()
    }

    override suspend fun createDraft(title: String): Long = withContext(ioDispatcher) {
        val now = System.currentTimeMillis()
        val id = dao.insertDocument(
            DocumentEntity(
                title = title,
                createdAt = now,
                updatedAt = now,
                pdfPath = null,
                thumbnailPath = null,
                isDraft = true,
            ),
        )
        storage.documentDir(id)
        id
    }

    override suspend fun addPage(page: DocumentPage): Long = withContext(ioDispatcher) {
        val id = dao.insertPage(page.toEntity())
        dao.touchDocument(page.documentId, System.currentTimeMillis())
        id
    }

    override suspend fun updatePage(page: DocumentPage) = withContext(ioDispatcher) {
        dao.updatePage(page.toEntity())
        // Any edit makes a previously exported PDF stale.
        dao.updatePdfPath(page.documentId, null, System.currentTimeMillis())
    }

    override suspend fun deletePage(pageId: Long, documentId: Long): Unit =
        withContext(ioDispatcher) {
            val document = dao.getDocumentWithPages(documentId)
            val page = document?.pages?.firstOrNull { it.id == pageId }
            dao.deletePage(pageId)
            dao.updatePdfPath(documentId, null, System.currentTimeMillis())
            page?.let {
                File(it.originalPath).delete()
                File(it.processedPath).delete()
                storage.deleteSignatureFiles(documentId, pageId)
            }
            Unit
        }

    override suspend fun reorderPages(documentId: Long, orderedPageIds: List<Long>) =
        withContext(ioDispatcher) {
            orderedPageIds.forEachIndexed { index, pageId ->
                dao.updatePageOrder(pageId, index)
            }
            dao.touchDocument(documentId, System.currentTimeMillis())
        }

    override suspend fun finalizeDocument(
        id: Long,
        title: String,
        pdfPath: String?,
        thumbnailPath: String?,
    ) = withContext(ioDispatcher) {
        dao.finalizeDocument(
            id = id,
            title = title,
            pdfPath = pdfPath,
            thumbnailPath = thumbnailPath,
            updatedAt = System.currentTimeMillis(),
        )
    }

    override suspend fun renameDocument(id: Long, title: String) = withContext(ioDispatcher) {
        dao.renameDocument(id, title, System.currentTimeMillis())
    }

    override suspend fun setPdfPath(id: Long, path: String?) = withContext(ioDispatcher) {
        dao.updatePdfPath(id, path, System.currentTimeMillis())
    }

    override suspend fun setPageText(pageId: Long, text: String) = withContext(ioDispatcher) {
        dao.updatePageText(pageId, text)
    }

    override suspend fun deleteDocument(id: Long) = withContext(ioDispatcher) {
        dao.deleteDocument(id) // pages are removed by the foreign key cascade
        storage.deleteDocumentFolder(id)
    }

    override suspend fun deleteAbandonedDrafts() = withContext(ioDispatcher) {
        val drafts = dao.draftIds()
        drafts.forEach { id ->
            dao.deleteDocument(id)
            storage.deleteDocumentFolder(id)
        }
    }

    override suspend fun countPages(documentId: Long): Int = withContext(ioDispatcher) {
        dao.countPages(documentId)
    }

    override suspend fun allDocumentIds(): Set<Long> = withContext(ioDispatcher) {
        dao.allDocumentIds().toSet()
    }
}
