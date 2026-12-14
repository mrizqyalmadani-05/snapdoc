package com.rizqy.docscanner.data.local.model

data class DocumentSummaryRow(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val thumbnailPath: String?,
    val pageCount: Int,
)
