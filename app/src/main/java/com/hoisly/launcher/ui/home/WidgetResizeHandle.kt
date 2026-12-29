package com.hoisly.launcher.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.data.Span

/**
 * Thick curved grip on a widget's bottom-right corner (edit mode). Dragging picks the closest size the widget
 * supports; the size is applied when the finger lifts, so the grip never moves under the finger.
 *
 * @param bodySize current widget body in pixels, read when the drag starts.
 * @param onPreview target body size in pixels while dragging (null = nothing to show).
 */
@Composable
internal fun WidgetResizeHandle(
    span: Span,
    sizes: List<Span>,
    bodySize: () -> Size,
    onPreview: (Size?) -> Unit,
    onResize: (Span) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentSpan by rememberUpdatedState(span)
    val currentSizes by rememberUpdatedState(sizes)
    val currentResize by rememberUpdatedState(onResize)
    Canvas(
        modifier
            .size(44.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val start = bodySize()
                    val from = currentSpan
                    val unitW = start.width / from.columns
                    val unitH = start.height / from.rows
                    var drag = Offset.Zero
                    var target = from
                    var lifted = false
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            lifted = true
                            change.consume()
                            break
                        }
                        drag += change.positionChange()
                        change.consume()
                        val w = start.width + drag.x
                        val h = start.height + drag.y
                        target = currentSizes.minByOrNull {
                            val dx = it.columns * unitW - w
                            val dy = it.rows * unitH - h
                            dx * dx + dy * dy
                        } ?: from
                        onPreview(Size(target.columns * unitW, target.rows * unitH))
                    }
                    onPreview(null)
                    if (lifted && target != from) currentResize(target)
                }
            },
    ) {
        val stroke = 5.dp.toPx()
        val radius = 20.dp.toPx()
        val inset = stroke / 2
        drawArc(
            color = Color.White,
            startAngle = 8f,
            sweepAngle = 74f,
            useCenter = false,
            topLeft = Offset(size.width - radius * 2 - inset, size.height - radius * 2 - inset),
            size = Size(radius * 2, radius * 2),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}
