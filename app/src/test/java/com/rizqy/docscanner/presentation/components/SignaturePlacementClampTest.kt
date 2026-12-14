package com.rizqy.docscanner.presentation.components

import com.rizqy.docscanner.domain.util.SignatureLayout
import com.rizqy.docscanner.domain.util.SignaturePlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SignaturePlacementClampTest {

    private val pageAspect = 1f / 1.4f // portrait A4-ish
    private val signatureAspect = 4f     // wide drawing

    @Test
    fun `drawing dragged past the right edge is pulled back`() {
        val clamped = clampPlacement(
            placement = SignaturePlacement(1.4f, 0.5f, 0.3f),
            pageAspect = pageAspect,
            signatureAspect = signatureAspect,
        )

        assertEquals(1f - 0.3f, clamped.leftFraction, 0.0001f)
    }

    @Test
    fun `drawing dragged past the bottom edge is pulled back`() {
        val clamped = clampPlacement(
            placement = SignaturePlacement(0.1f, 2f, 0.3f),
            pageAspect = pageAspect,
            signatureAspect = signatureAspect,
        )

        // Height fraction = (w / sigAspect) * pageAspect = 0.3/4*0.714 = 0.0536
        val heightFraction = (0.3f / signatureAspect) * pageAspect
        assertEquals(1f - heightFraction, clamped.topFraction, 0.0001f)
    }

    @Test
    fun `negative position is clamped to the top left`() {
        val clamped = clampPlacement(
            placement = SignaturePlacement(-0.5f, -0.5f, 0.3f),
            pageAspect = pageAspect,
            signatureAspect = signatureAspect,
        )

        assertEquals(0f, clamped.leftFraction, 0.0001f)
        assertEquals(0f, clamped.topFraction, 0.0001f)
    }

    @Test
    fun `pinch below the minimum stops at the minimum`() {
        val clamped = clampPlacement(
            placement = SignaturePlacement(0.2f, 0.2f, 0.001f),
            pageAspect = pageAspect,
            signatureAspect = signatureAspect,
        )

        assertEquals(SignatureLayout.MIN_WIDTH_FRACTION, clamped.widthFraction, 0.0001f)
    }

    @Test
    fun `pinch above the maximum stops at the maximum`() {
        val clamped = clampPlacement(
            placement = SignaturePlacement(0f, 0f, 5f),
            pageAspect = pageAspect,
            signatureAspect = signatureAspect,
        )

        assertEquals(SignatureLayout.MAX_WIDTH_FRACTION, clamped.widthFraction, 0.0001f)
        assertTrue(clamped.leftFraction >= 0f)
        assertTrue(clamped.topFraction >= 0f)
    }

    @Test
    fun `tall drawing is shrunk to fit the page height cap`() {
        val tallSignatureAspect = 0.2f // very tall drawing

        val clamped = clampPlacement(
            placement = SignaturePlacement(0.1f, 0.1f, 0.6f),
            pageAspect = pageAspect,
            signatureAspect = tallSignatureAspect,
        )

        val heightFraction = (clamped.widthFraction / tallSignatureAspect) * pageAspect
        assertTrue(heightFraction <= SignatureLayout.MAX_HEIGHT_FRACTION + 0.0001f)
    }
}
