package com.rizqy.docscanner.data.scanner

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.rizqy.docscanner.domain.scanner.DocumentScanner
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Automatic scanner backed by Google Play services. The scanning module is
 * downloaded on first use, hence the availability check: devices without
 * Play services fall back to manual CameraX capture.
 */
@Singleton
class MlKitDocumentScanner @Inject constructor(
    @ApplicationContext private val context: Context,
) : DocumentScanner {

    override fun isAvailable(): Boolean = try {
        context.packageManager.getPackageInfo(GMS_PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    override suspend fun createScanIntentSender(activity: Activity): IntentSender {
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(false)
            .setPageLimit(PAGE_LIMIT)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()

        return suspendCancellableCoroutine { continuation ->
            GmsDocumentScanning.getClient(options)
                .getStartScanIntent(activity)
                .addOnSuccessListener { sender -> continuation.resume(sender) }
                .addOnFailureListener { error -> continuation.resumeWithException(error) }
        }
    }

    override fun parseResult(resultIntent: Intent): List<Uri> =
        GmsDocumentScanningResult.fromActivityResultIntent(resultIntent)
            ?.pages
            ?.mapNotNull { it.imageUri }
            ?: emptyList()

    private companion object {
        const val GMS_PACKAGE = "com.google.android.gms"
        const val PAGE_LIMIT = 100
    }
}
