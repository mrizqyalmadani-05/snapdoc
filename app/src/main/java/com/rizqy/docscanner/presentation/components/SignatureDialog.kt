package com.rizqy.docscanner.presentation.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.Path as ComposePath
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rizqy.docscanner.R
import kotlin.math.max

/**
 * Full-screen signature pad. Strokes stay as vectors until "Use" is tapped,
 * then they are rasterised into a transparent bitmap at pad resolution.
 */
@Composable
fun SignatureDialog(
    onDismiss: () -> Unit,
    onConfirm: (Bitmap) -> Unit,
) {
    val density = LocalDensity.current
    val strokeWidthPx = with(density) { 3.dp.toPx() }
    val dotRadiusPx = with(density) { 2.dp.toPx() }

    var strokes by remember { mutableStateOf<List<List<Offset>>>(emptyList()) }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .systemBarsPadding()
                .padding(16.dp),
        ) {
            Text(
                text = stringResource(R.string.signature_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.signature_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(ComposeColor.White)
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset -> currentStroke = listOf(offset) },
                            onDrag = { change, _ ->
                                change.consume()
                                currentStroke = currentStroke + change.position
                            },
                            onDragEnd = {
                                if (currentStroke.isNotEmpty()) {
                                    strokes = strokes + listOf(currentStroke)
                                }
                                currentStroke = emptyList()
                            },
                            onDragCancel = { currentStroke = emptyList() },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val visible = if (currentStroke.isEmpty()) {
                        strokes
                    } else {
                        strokes + listOf(currentStroke)
                    }
                    visible.forEach { stroke ->
                        if (stroke.size == 1) {
                            drawCircle(
                                color = ComposeColor.Black,
                                radius = dotRadiusPx,
                                center = stroke.first(),
                            )
                        } else {
                            val path = ComposePath().apply {
                                moveTo(stroke.first().x, stroke.first().y)
                                stroke.drop(1).forEach { lineTo(it.x, it.y) }
                            }
                            drawPath(
                                path = path,
                                color = ComposeColor.Black,
                                style = Stroke(
                                    width = strokeWidthPx,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }
                    }
                }
                if (strokes.isEmpty() && currentStroke.isEmpty()) {
                    Text(
                        text = stringResource(R.string.signature_hint),
                        color = ComposeColor(0xFF9AA0A6),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        strokes = emptyList()
                        currentStroke = emptyList()
                    },
                    enabled = strokes.isNotEmpty() || currentStroke.isNotEmpty(),
                ) {
                    Text(stringResource(R.string.signature_clear))
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val bitmap = renderSignature(
                            strokes = strokes,
                            width = canvasSize.width,
                            height = canvasSize.height,
                        )
                        if (bitmap != null) onConfirm(bitmap)
                    },
                    enabled = strokes.isNotEmpty(),
                ) {
                    Text(stringResource(R.string.signature_apply))
                }
            }
        }
    }
}

/**
 * Rasterises the recorded strokes to a transparent bitmap. Stroke width follows
 * the pad size, so the result keeps its proportions when stamped.
 */
fun renderSignature(strokes: List<List<Offset>>, width: Int, height: Int): Bitmap? {
    if (width <= 0 || height <= 0) return null
    if (strokes.flatten().isEmpty()) return null

    val bitmap = androidx.core.graphics.createBitmap(width, height)
    val canvas = Canvas(bitmap)
    val strokeWidth = max(6f, width / 90f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        this.strokeWidth = strokeWidth
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    strokes.forEach { stroke ->
        if (stroke.isEmpty()) return@forEach
        if (stroke.size == 1) {
            canvas.drawCircle(stroke.first().x, stroke.first().y, strokeWidth / 2f, paint)
        } else {
            val path = Path().apply {
                moveTo(stroke.first().x, stroke.first().y)
                stroke.drop(1).forEach { lineTo(it.x, it.y) }
            }
            canvas.drawPath(path, paint)
        }
    }
    return bitmap
}
