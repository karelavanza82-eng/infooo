package com.hoisly.launcher.lockscreen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The "hello" lock-screen widget: one continuous, connected handwriting stroke (tall looped h, e, two looped l,
 * o with a rising tail) that is written out from left to right each time the lock screen appears.
 *
 * The lettering is drawn here as plain Bézier curves (no font file), so it scales cleanly and can be animated.
 */
@Composable
fun LockHelloWidget(modifier: Modifier = Modifier, color: Color = Color.White, height: Dp = 54.dp) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(1100, delayMillis = 150, easing = LinearOutSlowInEasing)) }
    val width = height * (HELLO_W / HELLO_H)
    Canvas(modifier.width(width).height(height)) {
        val k = size.height / HELLO_H
        val full = Path().apply {
            val first = HELLO_SEGMENTS.first()
            moveTo(first[0] * k, first[1] * k)
            for (s in HELLO_SEGMENTS) cubicTo(s[2] * k, s[3] * k, s[4] * k, s[5] * k, s[6] * k, s[7] * k)
        }
        val measure = PathMeasure().apply { setPath(full, false) }
        val drawn = Path()
        measure.getSegment(0f, measure.length * progress.value, drawn, true)
        drawPath(
            drawn, color = color.copy(alpha = 0.96f),
            style = Stroke(width = 3.3f * k, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // keep Offset import used for the start dot while nothing is drawn yet
        if (progress.value <= 0f) drawCircle(color, radius = 1.6f * k, center = Offset(HELLO_SEGMENTS.first()[0] * k, HELLO_SEGMENTS.first()[1] * k))
    }
}

private const val HELLO_W = 244f
private const val HELLO_H = 92f

/** Cubic segments: x0, y0, c1x, c1y, c2x, c2y, x1, y1 (one connected path). */
private val HELLO_SEGMENTS: List<FloatArray> = listOf(
    floatArrayOf(10f, 84f, 12f, 58f, 20f, 22f, 28f, 10f),
    floatArrayOf(28f, 10f, 34f, 2f, 42f, 10f, 37f, 28f),
    floatArrayOf(37f, 28f, 32f, 46f, 23f, 72f, 19f, 86f),
    floatArrayOf(19f, 86f, 24f, 64f, 30f, 52f, 40f, 50f),
    floatArrayOf(40f, 50f, 52f, 48f, 54f, 60f, 51f, 70f),
    floatArrayOf(51f, 70f, 49f, 78f, 50f, 84f, 56f, 84f),
    floatArrayOf(56f, 84f, 62f, 84f, 66f, 70f, 72f, 64f),
    floatArrayOf(72f, 64f, 80f, 62f, 90f, 62f, 94f, 56f),
    floatArrayOf(94f, 56f, 98f, 46f, 88f, 46f, 80f, 48f),
    floatArrayOf(80f, 48f, 68f, 52f, 66f, 72f, 74f, 82f),
    floatArrayOf(74f, 82f, 82f, 90f, 94f, 84f, 100f, 76f),
    floatArrayOf(100f, 76f, 106f, 68f, 112f, 30f, 120f, 12f),
    floatArrayOf(120f, 12f, 124f, 4f, 132f, 8f, 130f, 22f),
    floatArrayOf(130f, 22f, 126f, 44f, 118f, 70f, 117f, 80f),
    floatArrayOf(117f, 80f, 116f, 88f, 124f, 88f, 132f, 78f),
    floatArrayOf(132f, 78f, 138f, 70f, 144f, 30f, 152f, 12f),
    floatArrayOf(152f, 12f, 156f, 4f, 164f, 8f, 162f, 22f),
    floatArrayOf(162f, 22f, 158f, 44f, 150f, 70f, 149f, 80f),
    floatArrayOf(149f, 80f, 148f, 88f, 156f, 88f, 164f, 76f),
    floatArrayOf(164f, 76f, 168f, 68f, 172f, 58f, 184f, 54f),
    floatArrayOf(184f, 54f, 198f, 50f, 204f, 66f, 196f, 78f),
    floatArrayOf(196f, 78f, 190f, 88f, 176f, 84f, 176f, 70f),
    floatArrayOf(176f, 70f, 176f, 58f, 188f, 50f, 202f, 52f),
    floatArrayOf(202f, 52f, 212f, 54f, 224f, 50f, 238f, 38f),
)
