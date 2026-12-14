package com.rizqy.docscanner.domain.model

/** Filter that can be applied to a page without destroying the original scan. */
enum class FilterType {
    COLOR,
    GRAYSCALE,
    BLACK_AND_WHITE,
    ENHANCED,
}

data class Point(val x: Float, val y: Float)

/**
 * Four corners of the paper inside the original photo.
 * All coordinates are normalised to 0..1 so they stay valid whatever
 * resolution the image is decoded at.
 */
data class Quad(
    val topLeft: Point,
    val topRight: Point,
    val bottomRight: Point,
    val bottomLeft: Point,
) {
    fun toStorage(): String = buildString {
        append(topLeft.x).append(',').append(topLeft.y).append(';')
        append(topRight.x).append(',').append(topRight.y).append(';')
        append(bottomRight.x).append(',').append(bottomRight.y).append(';')
        append(bottomLeft.x).append(',').append(bottomLeft.y)
    }

    companion object {
        val FULL = Quad(
            topLeft = Point(0f, 0f),
            topRight = Point(1f, 0f),
            bottomRight = Point(1f, 1f),
            bottomLeft = Point(0f, 1f),
        )

        fun fromStorage(value: String?): Quad? {
            if (value.isNullOrBlank()) return null
            val points = value.split(';').mapNotNull { chunk ->
                val parts = chunk.split(',')
                val x = parts.getOrNull(0)?.toFloatOrNull() ?: return@mapNotNull null
                val y = parts.getOrNull(1)?.toFloatOrNull() ?: return@mapNotNull null
                Point(x, y)
            }
            if (points.size != 4) return null
            return Quad(points[0], points[1], points[2], points[3])
        }
    }
}

data class DocumentPage(
    val id: Long = 0L,
    val documentId: Long,
    val originalPath: String,
    val processedPath: String,
    val order: Int,
    val filter: FilterType = FilterType.COLOR,
    val rotationDegrees: Int = 0,
    val corners: Quad? = null,
    val recognizedText: String? = null,
)

data class Document(
    val id: Long = 0L,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pages: List<DocumentPage> = emptyList(),
    val pdfPath: String? = null,
    val thumbnailPath: String? = null,
    val isDraft: Boolean = false,
)

/** Light model used by the home list so pages are never loaded for the whole library. */
data class DocumentSummary(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pageCount: Int,
    val thumbnailPath: String?,
)
