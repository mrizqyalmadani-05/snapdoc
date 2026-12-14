package com.rizqy.docscanner.domain.repository

import com.rizqy.docscanner.domain.model.Document
import com.rizqy.docscanner.domain.model.DocumentPage
import com.rizqy.docscanner.domain.model.DocumentSummary
import kotlinx.coroutines.flow.Flow

interface DocumentRepository {

    fun observeSummaries(query: String): Flow<List<DocumentSummary>>

    fun observeDocument(id: Long): Flow<Document?>

    suspend fun getDocument(id: Long): Document?

    /** Creates an empty document that is hidden from the home list until it is saved. */
    suspend fun createDraft(title: String): Long

    suspend fun addPage(page: DocumentPage): Long

    suspend fun updatePage(page: DocumentPage)

    suspend fun deletePage(pageId: Long, documentId: Long)

    suspend fun reorderPages(documentId: Long, orderedPageIds: List<Long>)

    /** Marks the draft as a real document and stores its generated artefacts. */
    suspend fun finalizeDocument(
        id: Long,
        title: String,
        pdfPath: String?,
        thumbnailPath: String?,
    )

    suspend fun renameDocument(id: Long, title: String)

    suspend fun setPdfPath(id: Long, path: String?)

    suspend fun setPageText(pageId: Long, text: String)

    suspend fun deleteDocument(id: Long)

    /** Removes drafts left behind when the user abandons a scan session. */
    suspend fun deleteAbandonedDrafts()

    suspend fun countPages(documentId: Long): Int

    suspend fun allDocumentIds(): Set<Long>
}
