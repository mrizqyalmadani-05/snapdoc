package com.rizqy.docscanner.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class QuadTest {

    @Test
    fun `storage round trip keeps every corner`() {
        val quad = Quad(
            topLeft = Point(0.1f, 0.2f),
            topRight = Point(0.9f, 0.15f),
            bottomRight = Point(0.85f, 0.95f),
            bottomLeft = Point(0.05f, 0.8f),
        )

        val restored = Quad.fromStorage(quad.toStorage())

        assertNotNull(restored)
        assertEquals(quad, restored)
    }

    @Test
    fun `invalid storage returns null`() {
        assertNull(Quad.fromStorage(null))
        assertNull(Quad.fromStorage(""))
        assertNull(Quad.fromStorage("0.1,0.1;0.9,0.1"))
        assertNull(Quad.fromStorage("a,b;c,d;e,f;g,h"))
    }
}
