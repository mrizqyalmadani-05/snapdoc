package com.rizqy.docscanner.data.mapper

import com.rizqy.docscanner.data.local.entity.DocumentEntity
import com.rizqy.docscanner.data.local.entity.PageEntity
import com.rizqy.docscanner.data.local.model.DocumentSummaryRow
import com.rizqy.docscanner.data.local.model.DocumentWithPages
import com.rizqy.docscanner.domain.model.Document
import com.rizqy.docscanner.domain.model.DocumentPage
import com.rizqy.docscanner.domain.model.DocumentSummary
import com.rizqy.docscanner.domain.model.FilterType
import com.rizqy.docscanner.domain.model.Quad

fun PageEntity.toDomain(): DocumentPage = DocumentPage(
    id = id,
    documentId = documentId,
    originalPath = originalPath,
    processedPath = processedPath,
    order = pageOrder,
    filter = runCatching { FilterType.valueOf(filter) }.getOrDefault(FilterType.COLOR),
    rotationDegrees = rotation,
    corners = Quad.fromStorage(corners),
    recognizedText = recognizedText,
)

fun DocumentPage.toEntity(): PageEntity = PageEntity(
    id = id,
    documentId = documentId,
    originalPath = originalPath,
    processedPath = processedPath,
    pageOrder = order,
    filter = filter.name,
    rotation = rotationDegrees,
    corners = corners?.toStorage(),
    recognizedText = recognizedText,
)

fun DocumentWithPages.toDomain(): Document = Document(
    id = document.id,
    title = document.title,
    createdAt = document.createdAt,
    updatedAt = document.updatedAt,
    pages = pages.sortedBy { it.pageOrder }.map { it.toDomain() },
    pdfPath = document.pdfPath,
    thumbnailPath = document.thumbnailPath,
    isDraft = document.isDraft,
)

fun Document.toEntity(): DocumentEntity = DocumentEntity(
    id = id,
    title = title,
    createdAt = createdAt,
    updatedAt = updatedAt,
    pdfPath = pdfPath,
    thumbnailPath = thumbnailPath,
    isDraft = isDraft,
)

fun DocumentSummaryRow.toDomain(): DocumentSummary = DocumentSummary(
    id = id,
    title = title,
    createdAt = createdAt,
    updatedAt = updatedAt,
    pageCount = pageCount,
    thumbnailPath = thumbnailPath,
)
