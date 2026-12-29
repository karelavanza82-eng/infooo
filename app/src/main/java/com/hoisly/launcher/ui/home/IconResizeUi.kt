package com.hoisly.launcher.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.data.Span

/** Which app is being resized (null = none) and how to save the result. */
object IconResize {
    var key by mutableStateOf<String?>(null)
    var apply: (String, Span) -> Unit = { _, _ -> }
    val sizes = listOf(Span(1, 1), Span(1, 2), Span(2, 1), Span(2, 2))
}

/** Four thick corner grips. The item grows from its top-left cell. */
@Composable
internal fun BoxScope.CornerHandles(span: Span, bodySize: () -> Size, onPreview: (Span?) -> Unit, onResize: (Span) -> Unit) {
    val current by rememberUpdatedState(span)
    val resize by rememberUpdatedState(onResize)
    listOf(Alignment.TopStart, Alignment.TopEnd, Alignment.BottomStart, Alignment.BottomEnd).forEachIndexed { i, corner ->
        val sx = if (i % 2 == 0) -1f else 1f
        val sy = if (i < 2) -1f else 1f
        Canvas(
            Modifier.align(corner).offset((10 * sx).dp, (10 * sy).dp).size(36.dp).pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val start = bodySize()
                    val from = current
                    var drag = Offset.Zero
                    var target = from
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        drag += change.positionChange()
                        change.consume()
                        if (!change.pressed) {
                            if (target != from) resize(target)
                            break
                        }
                        val w = start.width + drag.x * sx
                        val h = start.height + drag.y * sy
                        target = IconResize.sizes.minByOrNull {
                            val dx = start.width / from.columns * it.columns - w
                            val dy = start.height / from.rows * it.rows - h
                            dx * dx + dy * dy
                        } ?: from
                        onPreview(target)
                    }
                    onPreview(null)
                }
            },
        ) {
            val s = 6.dp.toPx()
            val x = if (sx < 0) s else size.width - s
            val y = if (sy < 0) s else size.height - s
            val path = Path().apply {
                moveTo(x - sx * 18.dp.toPx(), y)
                quadraticTo(x, y, x, y - sy * 18.dp.toPx())
            }
            drawPath(path, Color.White, style = Stroke(s, cap = StrokeCap.Round))
        }
    }
}
