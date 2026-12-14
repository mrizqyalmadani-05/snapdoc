package com.rizqy.docscanner.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.foundation.gestures.detectDragGestures
import com.rizqy.docscanner.domain.model.Point
import com.rizqy.docscanner.domain.model.Quad
import kotlin.math.min

private const val TOUCH_SLOP_DP = 48f

fun Quad.toOffsets(): List<Offset> = listOf(
    Offset(topLeft.x, topLeft.y),
    Offset(topRight.x, topRight.y),
    Offset(bottomRight.x, bottomRight.y),
    Offset(bottomLeft.x, bottomLeft.y),
)

fun List<Offset>.toQuad(): Quad = Quad(
    topLeft = Point(getOrElse(0) { Offset.Zero }.x, getOrElse(0) { Offset.Zero }.y),
    topRight = Point(getOrElse(1) { Offset(1f, 0f) }.x, getOrElse(1) { Offset(1f, 0f) }.y),
    bottomRight = Point(getOrElse(2) { Offset(1f, 1f) }.x, getOrElse(2) { Offset(1f, 1f) }.y),
    bottomLeft = Point(getOrElse(3) { Offset(0f, 1f) }.x, getOrElse(3) { Offset(0f, 1f) }.y),
)

/** Default quad: slightly inset so the user sees the handles on top of the paper. */
fun defaultQuad(): Quad = Quad(
    topLeft = Point(0.07f, 0.07f),
    topRight = Point(0.93f, 0.07f),
    bottomRight = Point(0.93f, 0.93f),
    bottomLeft = Point(0.07f, 0.93f),
)

/** Shows the photo with four draggable handles, normalised to the image. */
@Composable
fun PerspectiveEditor(
    bitmap: ImageBitmap,
    corners: List<Offset>,
    onCornersChange: (List<Offset>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val slopPx = with(density) { TOUCH_SLOP_DP.dp.toPx() }
    val currentCorners by rememberUpdatedState(corners)
    val currentOnChange by rememberUpdatedState(onCornersChange)
    var draggingIndex by remember { mutableIntStateOf(-1) }

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val maxWidthPx = constraints.maxWidth.toFloat()
        val maxHeightPx = constraints.maxHeight.toFloat()
        val aspect = bitmap.width.toFloat() / bitmap.height.toFloat()
        var width = maxWidthPx
        var height = width / aspect
        if (height > maxHeightPx) {
            height = maxHeightPx
            width = height * aspect
        }
        val canvasWidth = with(density) { width.toDp() }
        val canvasHeight = with(density) { height.toDp() }

        Canvas(
            modifier = Modifier
                .size(canvasWidth, canvasHeight)
                .pointerInput(bitmap) {
                    detectDragGestures(
                        onDragStart = { position ->
                            val canvasSize = size.toSize()
                            val points = currentCorners.map { Offset(it.x * canvasSize.width, it.y * canvasSize.height) }
                            val nearest = points.indices.minByOrNull { index ->
                                (points[index] - position).getDistanceSquared()
                            }
                            draggingIndex = if (nearest != null &&
                                (points[nearest] - position).getDistance() <= slopPx
                            ) {
                                nearest
                            } else {
                                -1
                            }
                        },
                        onDrag = { change, _ ->
                            val index = draggingIndex
                            if (index >= 0) {
                                change.consume()
                                val canvasSize = size.toSize()
                                val x = (change.position.x / canvasSize.width).coerceIn(0f, 1f)
                                val y = (change.position.y / canvasSize.height).coerceIn(0f, 1f)
                                val updated = currentCorners.toMutableList()
                                updated[index] = Offset(x, y)
                                currentOnChange(updated)
                            }
                        },
                        onDragEnd = { draggingIndex = -1 },
                        onDragCancel = { draggingIndex = -1 },
                    )
                },
        ) {
            drawImage(
                image = bitmap,
                dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
            )

            val points = corners.map { Offset(it.x * size.width, it.y * size.height) }
            if (points.size == 4) {
                val path = Path().apply {
                    moveTo(points[0].x, points[0].y)
                    lineTo(points[1].x, points[1].y)
                    lineTo(points[2].x, points[2].y)
                    lineTo(points[3].x, points[3].y)
                    close()
                }
                drawPath(path, color = Color.White, style = Stroke(width = 3f))
                drawPath(path, color = Color(0xFF1B5E9B), style = Stroke(width = 1.5f))

                val radius = min(size.width, size.height) * 0.035f
                points.forEach { point ->
                    drawCircle(color = Color.White, radius = radius + 4f, center = point)
                    drawCircle(color = Color(0xFF1B5E9B), radius = radius, center = point)
                    drawCircle(color = Color.White, radius = radius * 0.35f, center = point)
                }
            }
        }
    }
}
