package com.rizqy.docscanner.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.rizqy.docscanner.data.local.entity.DocumentEntity
import com.rizqy.docscanner.data.local.entity.PageEntity
import com.rizqy.docscanner.data.local.model.DocumentSummaryRow
import com.rizqy.docscanner.data.local.model.DocumentWithPages
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {

    @Query(
        """
        SELECT d.id AS id,
               d.title AS title,
               d.createdAt AS createdAt,
               d.updatedAt AS updatedAt,
               d.thumbnailPath AS thumbnailPath,
               (SELECT COUNT(*) FROM pages p WHERE p.documentId = d.id) AS pageCount
        FROM documents d
        WHERE d.isDraft = 0
          AND (
            :query = ''
            OR d.title LIKE '%' || :query || '%'
            OR EXISTS (
                SELECT 1 FROM pages p2
                WHERE p2.documentId = d.id AND p2.recognizedText LIKE '%' || :query || '%'
            )
          )
        ORDER BY d.updatedAt DESC
        """,
    )
    fun observeSummaries(query: String): Flow<List<DocumentSummaryRow>>

    @Transaction
    @Query("SELECT * FROM documents WHERE id = :id")
    fun observeDocumentWithPages(id: Long): Flow<DocumentWithPages?>

    @Transaction
    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun getDocumentWithPages(id: Long): DocumentWithPages?

    @Insert
    suspend fun insertDocument(document: DocumentEntity): Long

    @Update
    suspend fun updateDocument(document: DocumentEntity)

    @Insert
    suspend fun insertPage(page: PageEntity): Long

    @Update
    suspend fun updatePage(page: PageEntity)

    @Query("DELETE FROM pages WHERE id = :pageId")
    suspend fun deletePage(pageId: Long)

    @Query("UPDATE pages SET pageOrder = :order WHERE id = :pageId")
    suspend fun updatePageOrder(pageId: Long, order: Int)

    @Query("UPDATE pages SET recognizedText = :text WHERE id = :pageId")
    suspend fun updatePageText(pageId: Long, text: String)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteDocument(id: Long)

    @Query("UPDATE documents SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameDocument(id: Long, title: String, updatedAt: Long)

    @Query("UPDATE documents SET pdfPath = :path, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updatePdfPath(id: Long, path: String?, updatedAt: Long)

    @Query(
        """
        UPDATE documents
        SET title = :title,
            pdfPath = :pdfPath,
            thumbnailPath = :thumbnailPath,
            updatedAt = :updatedAt,
            isDraft = 0
        WHERE id = :id
        """,
    )
    suspend fun finalizeDocument(
        id: Long,
        title: String,
        pdfPath: String?,
        thumbnailPath: String?,
        updatedAt: Long,
    )

    @Query("UPDATE documents SET updatedAt = :updatedAt WHERE id = :id")
    suspend fun touchDocument(id: Long, updatedAt: Long)

    @Query("SELECT COUNT(*) FROM pages WHERE documentId = :documentId")
    suspend fun countPages(documentId: Long): Int

    @Query("SELECT id FROM documents WHERE isDraft = 1")
    suspend fun draftIds(): List<Long>

    @Query("SELECT id FROM documents")
    suspend fun allDocumentIds(): List<Long>
}
