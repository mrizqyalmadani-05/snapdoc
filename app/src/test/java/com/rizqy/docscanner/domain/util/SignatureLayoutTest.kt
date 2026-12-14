package com.rizqy.docscanner.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SignatureLayoutTest {

    @Test
    fun `default placement keeps width fraction and sits in the bottom right`() {
        val bounds = SignatureLayout.defaultBounds(
            pageWidth = 1000,
            pageHeight = 1400,
            signatureWidth = 400,
            signatureHeight = 100,
        )

        // 36% of the page width, aspect ratio preserved.
        assertEquals(360f, bounds.width, 0.01f)
        assertEquals(90f, bounds.height, 0.01f)

        // 4% margin on the right and bottom.
        assertEquals(1000f - 40f - 360f, bounds.left, 0.01f)
        assertEquals(1400f - 40f - 90f, bounds.top, 0.01f)
        assertTrue(bounds.left + bounds.width <= 1000f)
        assertTrue(bounds.top + bounds.height <= 1400f)
    }

    @Test
    fun `tall signature is capped by the height fraction`() {
        val bounds = SignatureLayout.defaultBounds(
            pageWidth = 1000,
            pageHeight = 1400,
            signatureWidth = 100,
            signatureHeight = 400,
        )

        val maxHeight = 1400f * SignatureLayout.MAX_HEIGHT_FRACTION
        assertEquals(maxHeight, bounds.height, 0.01f)
        assertEquals(maxHeight / 4f, bounds.width, 0.01f)
        assertTrue(bounds.top >= 0f)
        assertTrue(bounds.left >= 0f)
    }

    @Test
    fun `placement round trips through storage`() {
        val original = SignaturePlacement(
            leftFraction = 0.6f,
            topFraction = 0.78f,
            widthFraction = 0.36f,
        )

        val restored = SignaturePlacement.fromStorage(original.toStorage())

        requireNotNull(restored)
        assertEquals(0.6f, restored.leftFraction, 0.0001f)
        assertEquals(0.78f, restored.topFraction, 0.0001f)
        assertEquals(0.36f, restored.widthFraction, 0.0001f)
    }

    @Test
    fun `garbage placement is rejected`() {
        assertNull(SignaturePlacement.fromStorage(null))
        assertNull(SignaturePlacement.fromStorage(""))
        assertNull(SignaturePlacement.fromStorage("not,a,placement"))
        assertNull(SignaturePlacement.fromStorage("0.1,0.2"))
    }

    @Test
    fun `placement is honoured where the user put it`() {
        val placement = SignaturePlacement(
            leftFraction = 0.10f,
            topFraction = 0.20f,
            widthFraction = 0.25f,
        )

        val bounds = SignatureLayout.bounds(
            placement = placement,
            pageWidth = 1000,
            pageHeight = 1400,
            signatureWidth = 400,
            signatureHeight = 100,
        )

        assertEquals(250f, bounds.width, 0.01f)
        assertEquals(62.5f, bounds.height, 0.01f)
        assertEquals(100f, bounds.left, 0.01f)
        assertEquals(280f, bounds.top, 0.01f)
    }

    @Test
    fun `placement near the edge is kept inside the page`() {
        val placement = SignaturePlacement(
            leftFraction = 0.95f,
            topFraction = 0.98f,
            widthFraction = 0.36f,
        )

        val bounds = SignatureLayout.bounds(
            placement = placement,
            pageWidth = 1000,
            pageHeight = 1400,
            signatureWidth = 400,
            signatureHeight = 100,
        )

        assertTrue(bounds.left >= 0f)
        assertTrue(bounds.top >= 0f)
        assertTrue(bounds.left + bounds.width <= 1000f)
        assertTrue(bounds.top + bounds.height <= 1400f)
        assertEquals(1000f - bounds.width, bounds.left, 0.01f)
        assertEquals(1400f - bounds.height, bounds.top, 0.01f)
    }

    @Test
    fun `out of range widths are clamped to the allowed range`() {
        val tooWide = SignatureLayout.bounds(
            placement = SignaturePlacement(0f, 0f, 5f),
            pageWidth = 1000,
            pageHeight = 1400,
            signatureWidth = 400,
            signatureHeight = 100,
        )
        assertEquals(1000f * SignatureLayout.MAX_WIDTH_FRACTION, tooWide.width, 0.01f)

        val tooNarrow = SignatureLayout.bounds(
            placement = SignaturePlacement(0f, 0f, 0.001f),
            pageWidth = 1000,
            pageHeight = 1400,
            signatureWidth = 400,
            signatureHeight = 100,
        )
        assertEquals(1000f * SignatureLayout.MIN_WIDTH_FRACTION, tooNarrow.width, 0.01f)
    }

    @Test
    fun `image height never exceeds the max height fraction`() {
        val bounds = SignatureLayout.bounds(
            placement = SignaturePlacement(0f, 0f, 0.8f),
            pageWidth = 1000,
            pageHeight = 800,
            signatureWidth = 100,
            signatureHeight = 900,
        )

        assertTrue(bounds.height <= 800f * SignatureLayout.MAX_HEIGHT_FRACTION + 0.01f)
        assertTrue(bounds.width <= 1000f)
        assertTrue(bounds.height > 0f)
    }
}
