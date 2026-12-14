package com.rizqy.docscanner.data.local.model

import androidx.room.Embedded
import androidx.room.Relation
import com.rizqy.docscanner.data.local.entity.DocumentEntity
import com.rizqy.docscanner.data.local.entity.PageEntity

data class DocumentWithPages(
    @Embedded val document: DocumentEntity,
    @Relation(parentColumn = "id", entityColumn = "documentId")
    val pages: List<PageEntity>,
)
