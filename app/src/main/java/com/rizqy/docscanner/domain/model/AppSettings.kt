package com.rizqy.docscanner.domain.model

/** Maximum length of the longest side of a processed page, in pixels. */
enum class ScanQuality(val maxDimension: Int) {
    LOW(1600),
    MEDIUM(2480),
    HIGH(3500),
}

enum class ExportFormat {
    PDF,
    JPG,
}

data class AppSettings(
    val quality: ScanQuality = ScanQuality.MEDIUM,
    val defaultFormat: ExportFormat = ExportFormat.PDF,
    val defaultFilter: FilterType = FilterType.ENHANCED,
)
