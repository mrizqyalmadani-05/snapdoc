package com.rizqy.docscanner.data.ocr

import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.rizqy.docscanner.data.image.ImageProcessor
import com.rizqy.docscanner.di.IoDispatcher
import com.rizqy.docscanner.domain.ocr.TextRecognizerService
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Bundled Latin recogniser: it works offline and does not need Play services.
 * The model is included in the APK, which is what makes OCR available immediately.
 */
@Singleton
class MlKitTextRecognizer @Inject constructor(
    private val imageProcessor: ImageProcessor,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : TextRecognizerService {

    private val client by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    override suspend fun recognize(imagePath: String): String = withContext(ioDispatcher) {
        val bitmap = imageProcessor.decode(File(imagePath), MAX_OCR_DIMENSION)
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            suspendCancellableCoroutine { continuation ->
                client.process(image)
                    .addOnSuccessListener { result -> continuation.resume(result.text) }
                    .addOnFailureListener { error -> continuation.resumeWithException(error) }
            }
        } finally {
            bitmap.recycle()
        }
    }

    private companion object {
        const val MAX_OCR_DIMENSION = 2400
    }
}
