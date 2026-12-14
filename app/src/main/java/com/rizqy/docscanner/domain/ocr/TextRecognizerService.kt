package com.rizqy.docscanner.domain.ocr

interface TextRecognizerService {
    /** Returns the recognised text, or an empty string when nothing was found. */
    suspend fun recognize(imagePath: String): String
}
