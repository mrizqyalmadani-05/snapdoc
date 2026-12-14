package com.rizqy.docscanner.data.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import com.rizqy.docscanner.domain.model.FilterType
import com.rizqy.docscanner.domain.model.Quad
import com.rizqy.docscanner.domain.util.SignatureLayout
import com.rizqy.docscanner.domain.util.SignaturePlacement
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * All bitmap work in one place. Everything is CPU/file bound and must be called
 * from a background dispatcher by the caller.
 */
@Singleton
class ImageProcessor @Inject constructor() {

    fun decode(file: File, maxDimension: Int): Bitmap {
        if (!file.exists()) throw IOException("Missing image: ${file.absolutePath}")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("Unreadable image: ${file.absolutePath}")
        }

        var sample = 1
        val longest = max(bounds.outWidth, bounds.outHeight)
        while (longest / (sample * 2) >= maxDimension) sample *= 2

        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bitmap = BitmapFactory.decodeFile(file.absolutePath, options)
            ?: throw IOException("Unreadable image: ${file.absolutePath}")

        val exifRotation = runCatching { ExifInterface(file).rotationDegrees }.getOrDefault(0)
        if (exifRotation != 0) {
            bitmap = rotate(bitmap, exifRotation)
        }

        val bitmapLongest = max(bitmap.width, bitmap.height)
        if (bitmapLongest > maxDimension) {
            val scale = maxDimension.toFloat() / bitmapLongest
            val targetW = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = bitmap.scale(targetW, targetH)
            if (scaled !== bitmap) bitmap.recycle()
            bitmap = scaled
        }
        return bitmap
    }

    fun rotate(source: Bitmap, degrees: Int): Bitmap {
        val normalised = ((degrees % 360) + 360) % 360
        if (normalised == 0) return source
        val matrix = Matrix().apply { postRotate(normalised.toFloat()) }
        val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (rotated !== source) source.recycle()
        return rotated
    }

    /** Crops and straightens the paper using the four normalised corners. */
    fun warp(source: Bitmap, quad: Quad): Bitmap {
        val width = source.width.toFloat()
        val height = source.height.toFloat()

        val src = floatArrayOf(
            quad.topLeft.x * width, quad.topLeft.y * height,
            quad.topRight.x * width, quad.topRight.y * height,
            quad.bottomRight.x * width, quad.bottomRight.y * height,
            quad.bottomLeft.x * width, quad.bottomLeft.y * height,
        )

        val outWidth = max(distance(quad.topLeft, quad.topRight), distance(quad.bottomLeft, quad.bottomRight))
            .times(width).roundToInt().coerceAtLeast(1)
        val outHeight = max(distance(quad.topLeft, quad.bottomLeft), distance(quad.topRight, quad.bottomRight))
            .times(height).roundToInt().coerceAtLeast(1)

        val dst = floatArrayOf(
            0f, 0f,
            outWidth.toFloat(), 0f,
            outWidth.toFloat(), outHeight.toFloat(),
            0f, outHeight.toFloat(),
        )

        val matrix = Matrix()
        if (!matrix.setPolyToPoly(src, 0, dst, 0, 4)) {
            return Bitmap.createBitmap(source)
        }

        val output = createBitmap(outWidth, outHeight)
        val canvas = Canvas(output)
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.drawBitmap(
            source,
            matrix,
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
        )
        return output
    }

    fun applyFilter(source: Bitmap, filter: FilterType, threshold: Int = 150): Bitmap =
        when (filter) {
            FilterType.COLOR -> source
            FilterType.GRAYSCALE -> withColorMatrix(source, saturationZero())
            FilterType.ENHANCED -> withColorMatrix(source, highContrast(1.35f))
            FilterType.BLACK_AND_WHITE -> blackAndWhite(source, threshold)
        }

    fun blackAndWhite(source: Bitmap, threshold: Int): Bitmap {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        for (index in pixels.indices) {
            val pixel = pixels[index]
            val red = (pixel shr 16) and 0xFF
            val green = (pixel shr 8) and 0xFF
            val blue = pixel and 0xFF
            val luminance = (red * 299 + green * 587 + blue * 114) / 1000
            pixels[index] = if (luminance > threshold) WHITE else BLACK
        }
        val output = createBitmap(width, height)
        output.setPixels(pixels, 0, width, 0, 0, width, height)
        if (output !== source) source.recycle()
        return output
    }

    /**
     * Rebuilds a page from its untouched original: warp, then rotate, then filter.
     * Deriving everything from the original keeps crop and rotation non destructive.
     */
    fun render(
        original: File,
        corners: Quad?,
        rotationDegrees: Int,
        filter: FilterType,
        maxDimension: Int,
        signature: File? = null,
        placement: SignaturePlacement? = null,
    ): Bitmap {
        var bitmap = decode(original, maxDimension)
        if (corners != null) {
            val warped = warp(bitmap, corners)
            if (warped !== bitmap) bitmap.recycle()
            bitmap = warped
        }
        if (rotationDegrees % 360 != 0) {
            bitmap = rotate(bitmap, rotationDegrees)
        }
        val filtered = applyFilter(bitmap, filter)
        if (filtered !== bitmap) bitmap.recycle()
        return if (signature != null) stampSignature(filtered, signature, placement) else filtered
    }

    /**
     * Draws the saved signature on top of the finished page. The signature is a
     * transparent PNG; it goes where the user placed it, or to the bottom-right
     * corner when the page has no stored placement.
     */
    private fun stampSignature(
        page: Bitmap,
        signatureFile: File,
        placement: SignaturePlacement?,
    ): Bitmap {
        if (!signatureFile.exists()) return page
        val mutable = page.copy(Bitmap.Config.ARGB_8888, true) ?: return page
        if (mutable !== page) page.recycle()
        val signature = runCatching {
            BitmapFactory.decodeFile(signatureFile.absolutePath)
        }.getOrNull() ?: return mutable
        try {
            val bounds = if (placement == null) {
                SignatureLayout.defaultBounds(
                    pageWidth = mutable.width,
                    pageHeight = mutable.height,
                    signatureWidth = signature.width,
                    signatureHeight = signature.height,
                )
            } else {
                SignatureLayout.bounds(
                    placement = placement,
                    pageWidth = mutable.width,
                    pageHeight = mutable.height,
                    signatureWidth = signature.width,
                    signatureHeight = signature.height,
                )
            }
            val destination = RectF(
                bounds.left,
                bounds.top,
                bounds.left + bounds.width,
                bounds.top + bounds.height,
            )
            Canvas(mutable).drawBitmap(
                signature,
                null,
                destination,
                Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
            )
        } finally {
            signature.recycle()
        }
        return mutable
    }

    fun save(bitmap: Bitmap, destination: File, quality: Int = 88): File {
        destination.parentFile?.mkdirs()
        val temp = File(destination.parentFile, destination.name + ".tmp")
        FileOutputStream(temp).use { stream ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)) {
                throw IOException("Could not encode image")
            }
        }
        if (destination.exists()) destination.delete()
        if (!temp.renameTo(destination)) {
            throw IOException("Could not write ${destination.absolutePath}")
        }
        return destination
    }

    /**
     * Saves a signature drawing as a transparent PNG, trimming the empty border
     * so the stamped signature is tightly cropped.
     */
    fun saveSignature(source: Bitmap, destination: File): File {
        val trimmed = trimTransparent(source)
        try {
            destination.parentFile?.mkdirs()
            FileOutputStream(destination).use { stream ->
                if (!trimmed.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                    throw IOException("Could not encode signature")
                }
            }
        } finally {
            if (trimmed !== source) trimmed.recycle()
        }
        return destination
    }

    /** Crops transparent edges; returns the source when nothing can be trimmed. */
    fun trimTransparent(source: Bitmap, alphaThreshold: Int = 8): Bitmap {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        for (y in 0 until height) {
            for (x in 0 until width) {
                if ((pixels[y * width + x] ushr 24) > alphaThreshold) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return source

        val padding = 4
        val left = (minX - padding).coerceAtLeast(0)
        val top = (minY - padding).coerceAtLeast(0)
        val right = (maxX + padding).coerceAtMost(width - 1)
        val bottom = (maxY + padding).coerceAtMost(height - 1)
        if (left == 0 && top == 0 && right == width - 1 && bottom == height - 1) return source
        return Bitmap.createBitmap(source, left, top, right - left + 1, bottom - top + 1)
    }

    private fun withColorMatrix(source: Bitmap, matrix: ColorMatrix): Bitmap {
        val output = createBitmap(source.width, source.height)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    private fun saturationZero(): ColorMatrix = ColorMatrix().apply { setSaturation(0f) }

    private fun highContrast(contrast: Float): ColorMatrix {
        val translate = (1f - contrast) * 128f
        return ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
    }

    private fun distance(a: com.rizqy.docscanner.domain.model.Point, b: com.rizqy.docscanner.domain.model.Point): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }

    private companion object {
        const val WHITE = -0x1
        const val BLACK = -0x1000000
    }
}
