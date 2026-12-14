package com.rizqy.docscanner.domain.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FileNames {

    private val ILLEGAL = Regex("""[\\/:*?"<>|\p{Cntrl}]""")

    /** Keeps user-provided names safe to use as file names. */
    fun sanitize(raw: String, fallback: String): String {
        val cleaned = raw.trim()
            .replace(ILLEGAL, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimEnd('.')
            .take(80)
        return cleaned.ifBlank { fallback }
    }

    fun defaultDocumentTitle(now: Long = System.currentTimeMillis()): String =
        "Scan_" + SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(now))
}
