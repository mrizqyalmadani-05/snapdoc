package com.rizqy.docscanner.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileNamesTest {

    @Test
    fun `illegal characters are removed`() {
        val sanitized = FileNames.sanitize("Laporan: 2026/12 *final*?", "fallback")
        assertFalse(sanitized.contains(":"))
        assertFalse(sanitized.contains("/"))
        assertFalse(sanitized.contains("*"))
        assertFalse(sanitized.contains("?"))
    }

    @Test
    fun `blank names fall back to the default title`() {
        assertEquals("fallback", FileNames.sanitize("   ", "fallback"))
    }

    @Test
    fun `default title follows the scan pattern`() {
        assertTrue(FileNames.defaultDocumentTitle(0L).startsWith("Scan_"))
    }
}
