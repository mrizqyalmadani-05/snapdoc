package com.rizqy.docscanner.domain.util

/** Position of the signature inside the final page, in pixels. */
data class SignatureBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

/**
 * Where the user wants the signature on the final page. Stored as fractions of
 * the page (0..1) so it stays valid whatever resolution the page is rendered at.
 */
data class SignaturePlacement(
    val leftFraction: Float,
    val topFraction: Float,
    val widthFraction: Float,
) {
    fun toStorage(): String = "$leftFraction,$topFraction,$widthFraction"

    companion object {
        fun fromStorage(value: String?): SignaturePlacement? {
            if (value.isNullOrBlank()) return null
            val parts = value.split(',')
            if (parts.size != 3) return null
            val left = parts[0].trim().toFloatOrNull() ?: return null
            val top = parts[1].trim().toFloatOrNull() ?: return null
            val width = parts[2].trim().toFloatOrNull() ?: return null
            if (!left.isFinite() || !top.isFinite() || !width.isFinite()) return null
            return SignaturePlacement(left, top, width)
        }
    }
}

/**
 * Turns a [SignaturePlacement] into concrete pixels for a page, keeping the
 * signature fully inside the page.
 *
 * The width is clamped to [MIN_WIDTH_FRACTION]..[MAX_WIDTH_FRACTION] of the page
 * and the height is capped at [MAX_HEIGHT_FRACTION] so a tall drawing cannot
 * cover the whole sheet. The aspect ratio of the drawing is always preserved.
 * Pure math so it can be unit tested without Android.
 */
object SignatureLayout {

    const val WIDTH_FRACTION = 0.36f
    const val MAX_HEIGHT_FRACTION = 0.40f
    const val MIN_WIDTH_FRACTION = 0.10f
    const val MAX_WIDTH_FRACTION = 0.80f
    const val MARGIN_FRACTION = 0.04f

    /** Default position: bottom-right with a small margin, used when none is stored. */
    fun defaultBounds(
        pageWidth: Int,
        pageHeight: Int,
        signatureWidth: Int,
        signatureHeight: Int,
    ): SignatureBounds {
        val margin = pageWidth * MARGIN_FRACTION
        val sized = sizeFor(
            pageWidth = pageWidth,
            pageHeight = pageHeight,
            signatureWidth = signatureWidth,
            signatureHeight = signatureHeight,
            widthFraction = WIDTH_FRACTION,
        )
        return SignatureBounds(
            left = pageWidth - margin - sized.first,
            top = pageHeight - margin - sized.second,
            width = sized.first,
            height = sized.second,
        )
    }

    /** Bounds for a stored placement, clamped so the drawing never leaves the page. */
    fun bounds(
        placement: SignaturePlacement,
        pageWidth: Int,
        pageHeight: Int,
        signatureWidth: Int,
        signatureHeight: Int,
    ): SignatureBounds {
        val sized = sizeFor(
            pageWidth = pageWidth,
            pageHeight = pageHeight,
            signatureWidth = signatureWidth,
            signatureHeight = signatureHeight,
            widthFraction = placement.widthFraction,
        )
        val width = sized.first
        val height = sized.second

        val left = (placement.leftFraction * pageWidth).coerceIn(0f, pageWidth - width)
        val top = (placement.topFraction * pageHeight).coerceIn(0f, pageHeight - height)

        return SignatureBounds(left = left, top = top, width = width, height = height)
    }

    /** width/height pair for the drawing, keeping its aspect ratio and both caps. */
    private fun sizeFor(
        pageWidth: Int,
        pageHeight: Int,
        signatureWidth: Int,
        signatureHeight: Int,
        widthFraction: Float,
    ): Pair<Float, Float> {
        require(pageWidth > 0 && pageHeight > 0) { "Page must have a size" }
        require(signatureWidth > 0 && signatureHeight > 0) { "Signature must have a size" }

        val fraction = widthFraction.coerceIn(MIN_WIDTH_FRACTION, MAX_WIDTH_FRACTION)
        var width = pageWidth * fraction
        var height = width * signatureHeight / signatureWidth

        val maxHeight = pageHeight * MAX_HEIGHT_FRACTION
        if (height > maxHeight) {
            height = maxHeight
            width = height * signatureWidth / signatureHeight
        }
        return width to height
    }
}
