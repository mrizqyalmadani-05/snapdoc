package com.rizqy.docscanner.presentation.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rizqy.docscanner.R
import com.rizqy.docscanner.domain.util.SignatureLayout
import com.rizqy.docscanner.domain.util.SignaturePlacement
import kotlin.math.max
import kotlin.math.min

/**
 * Full-screen editor for the signature position. The page is shown without the
 * signature burned in, so the drawing can be dragged with one finger and scaled
 * with two. Everything is stored as fractions of the page, so the result does
 * not depend on the preview resolution.
 */
@Composable
fun SignaturePlacementDialog(
    pageBitmap: Bitmap,
    signatureBitmap: Bitmap,
    initial: SignaturePlacement,
    onDismiss: () -> Unit,
    onSave: (SignaturePlacement) -> Unit,
) {
    var placement by remember(initial) { mutableStateOf(initial) }
    val current by rememberUpdatedState(placement)
    val pageAspect = pageBitmap.width.toFloat() / pageBitmap.height.toFloat()
    val signatureAspect = signatureBitmap.width.toFloat() / signatureBitmap.height.toFloat()
    val defaultPlacement = remember(initial, pageAspect, signatureAspect) {
        clampPlacement(
            SignaturePlacement(
                leftFraction = 1f - SignatureLayout.MARGIN_FRACTION -
                    SignatureLayout.WIDTH_FRACTION,
                topFraction = 1f - SignatureLayout.MARGIN_FRACTION -
                    (SignatureLayout.WIDTH_FRACTION / signatureAspect) * pageAspect,
                widthFraction = SignatureLayout.WIDTH_FRACTION,
            ),
            pageAspect = pageAspect,
            signatureAspect = signatureAspect,
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .systemBarsPadding()
                .padding(12.dp),
        ) {
            Text(
                text = stringResource(R.string.signature_position_title),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.signature_position_hint),
                color = Color.White.copy(alpha = 0.75f),
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(8.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF101418)),
                contentAlignment = Alignment.Center,
            ) {
                val maxWidth = constraints.maxWidth.toFloat()
                val maxHeight = constraints.maxHeight.toFloat()
                var canvasWidth = maxWidth
                var canvasHeight = canvasWidth / pageAspect
                if (canvasHeight > maxHeight) {
                    canvasHeight = maxHeight
                    canvasWidth = canvasHeight * pageAspect
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(pageBitmap, signatureBitmap) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val canvas = size.toSize()
                                if (canvas.width <= 0f || canvas.height <= 0f) return@detectTransformGestures
                                val pageWidth = canvas.width / canvasWidth * pageBitmap.width
                                val pageHeight = canvas.height / canvasHeight * pageBitmap.height

                                val previous = current
                                val newWidthFraction = (previous.widthFraction * zoom)
                                    .coerceIn(
                                        SignatureLayout.MIN_WIDTH_FRACTION,
                                        SignatureLayout.MAX_WIDTH_FRACTION,
                                    )
                                // Keep the page-height cap honest while dragging.
                                val widthPx = pageWidth * newWidthFraction
                                val heightPx = widthPx / signatureAspect
                                val maxHeightPx = pageHeight * SignatureLayout.MAX_HEIGHT_FRACTION
                                val fittedWidthFraction = if (heightPx > maxHeightPx) {
                                    (maxHeightPx / signatureAspect) / pageWidth
                                } else {
                                    newWidthFraction
                                }

                                val next = SignaturePlacement(
                                    leftFraction = previous.leftFraction + pan.x / canvas.width,
                                    topFraction = previous.topFraction + pan.y / canvas.height,
                                    widthFraction = fittedWidthFraction,
                                )
                                placement = clampPlacement(
                                    next,
                                    pageAspect = pageAspect,
                                    signatureAspect = signatureAspect,
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val offsetX = (size.width - canvasWidth) / 2f
                        val offsetY = (size.height - canvasHeight) / 2f
                        drawImage(
                            image = pageBitmap.asImageBitmap(),
                            dstOffset = androidx.compose.ui.unit.IntOffset(
                                offsetX.toInt(),
                                offsetY.toInt(),
                            ),
                            dstSize = androidx.compose.ui.unit.IntSize(
                                canvasWidth.toInt(),
                                canvasHeight.toInt(),
                            ),
                        )

                        val bounds = SignatureLayout.bounds(
                            placement = current,
                            pageWidth = pageBitmap.width,
                            pageHeight = pageBitmap.height,
                            signatureWidth = signatureBitmap.width,
                            signatureHeight = signatureBitmap.height,
                        )
                        val scale = canvasWidth / pageBitmap.width
                        val left = offsetX + bounds.left * scale
                        val top = offsetY + bounds.top * scale
                        val width = bounds.width * scale
                        val height = bounds.height * scale

                        drawImage(
                            image = signatureBitmap.asImageBitmap(),
                            dstOffset = androidx.compose.ui.unit.IntOffset(
                                left.toInt(),
                                top.toInt(),
                            ),
                            dstSize = androidx.compose.ui.unit.IntSize(
                                max(1f, width).toInt(),
                                max(1f, height).toInt(),
                            ),
                        )
                        drawRect(
                            color = Color(0xFF64B5F6),
                            topLeft = Offset(left, top),
                            size = androidx.compose.ui.geometry.Size(max(1f, width), max(1f, height)),
                            style = Stroke(width = 2f),
                        )
                    }

                    if (current.widthFraction <= SignatureLayout.MIN_WIDTH_FRACTION + 0.001f) {
                        Text(
                            text = stringResource(R.string.signature_position_min),
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { placement = defaultPlacement },
                ) {
                    Text(
                        text = stringResource(R.string.signature_position_reset),
                        color = Color.White,
                    )
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = Color.White,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { onSave(placement) }) {
                    Text(stringResource(R.string.signature_position_save))
                }
            }
        }
    }
}

/**
 * Keeps the drawing inside the page by moving it back rather than shrinking it,
 * so a held position never jumps in size unexpectedly.
 */
fun clampPlacement(
    placement: SignaturePlacement,
    pageAspect: Float,
    signatureAspect: Float,
): SignaturePlacement {
    val width = placement.widthFraction.coerceIn(
        SignatureLayout.MIN_WIDTH_FRACTION,
        SignatureLayout.MAX_WIDTH_FRACTION,
    )
    // Height as a fraction of the page height, given the drawing's aspect ratio.
    val heightFraction = (width / signatureAspect) * pageAspect
    val maxHeight = SignatureLayout.MAX_HEIGHT_FRACTION
    val fittedWidth = if (heightFraction > maxHeight) {
        maxHeight * signatureAspect / pageAspect
    } else {
        width
    }
    val fittedHeight = (fittedWidth / signatureAspect) * pageAspect

    return SignaturePlacement(
        leftFraction = placement.leftFraction.coerceIn(0f, max(0f, 1f - fittedWidth)),
        topFraction = placement.topFraction.coerceIn(0f, max(0f, 1f - fittedHeight)),
        widthFraction = fittedWidth,
    )
}
