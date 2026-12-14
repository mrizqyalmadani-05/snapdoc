package com.rizqy.docscanner.domain.scanner

import android.app.Activity
import android.content.IntentSender
import android.net.Uri

/**
 * Automatic document scanner. The ML Kit implementation is the only one for now,
 * and it is intentionally hidden behind this interface so a CameraX/OpenCV
 * implementation can be added later without touching the UI.
 */
interface DocumentScanner {
    /** False on devices without Google Play services; the UI then hides the auto mode. */
    fun isAvailable(): Boolean

    /** Intent sender that opens the scanner UI; the caller launches it with an ActivityResult launcher. */
    suspend fun createScanIntentSender(activity: Activity): IntentSender

    /** Extracts page image URIs from the activity result intent. */
    fun parseResult(resultIntent: android.content.Intent): List<Uri>
}
