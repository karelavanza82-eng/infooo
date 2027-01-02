package com.hoisly.launcher.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Efek "gelembung cair" yang sama dengan tombol Add Shortcut di Control Center: {ms, lebar, tinggi}. */
private val KEYS = arrayOf(
    floatArrayOf(0f, 0f, 0f), floatArrayOf(33f, .07f, .12f), floatArrayOf(66f, .19f, .32f),
    floatArrayOf(100f, .36f, .54f), floatArrayOf(133f, .50f, .61f), floatArrayOf(200f, .71f, .78f),
    floatArrayOf(266f, .82f, .87f), floatArrayOf(333f, .97f, .99f), floatArrayOf(420f, 1.03f, 1.03f),
    floatArrayOf(500f, 1f, 1f),
)
internal const val MORPH_OPEN_MS = 500
internal const val MORPH_CLOSE_MS = 420

private fun keyAt(ms: Float, column: Int): Float {
    val next = KEYS.indexOfFirst { it[0] >= ms }
    if (next <= 0) return if (next == 0) KEYS[0][column] else 1f
    val a = KEYS[next - 1]
    val b = KEYS[next]
    return a[column] + (b[column] - a[column]) * ((ms - a[0]) / (b[0] - a[0]))
}

/** Teks muncul dari buram pada 200..330 ms; saat menutup hilang lebih dulu. */
private fun textAt(ms: Float, closing: Boolean) =
    if (closing) ((ms - 340f) / 80f).coerceIn(0f, 1f) else ((ms - 200f) / 130f).coerceIn(0f, 1f)

private fun Modifier.morphText(t: Float) = this
    .graphicsLayer { alpha = t; scaleX = .9f + .1f * t; scaleY = scaleX }
    .then(if (t < .99f) Modifier.blur((8f * (1f - t)).dp) else Modifier)

/**
 * Panel yang tumbuh dari gelembung bulat di sudut ([originX], [originY]: 0..1) menjadi tile penuh.
 * [surface] menggambar kacanya pada ukuran yang sedang berjalan; isi diukur penuh sejak awal.
 */
@Composable
internal fun LiquidMorphPanel(
    ms: Float,
    closing: Boolean,
    originX: Float,
    originY: Float,
    radius: Dp,
    surface: @Composable (Dp) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val grow = (ms / MORPH_OPEN_MS).coerceIn(0f, 1f)
    Layout(
        content = {
            Box(propagateMinConstraints = true) { surface(38.dp * (1f - grow) + radius * grow) }
            Column(Modifier.morphText(textAt(ms, closing)), content = content)
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val body = measurables[1].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val start = 31.dp.roundToPx()
        val w = (start + (body.width - start) * keyAt(ms, 1)).roundToInt().coerceAtLeast(1)
        val h = (start + (body.height - start) * keyAt(ms, 2)).roundToInt().coerceAtLeast(1)
        val glass = measurables[0].measure(Constraints.fixed(w, h))
        layout(body.width, body.height) {
            if (ms > 0f) glass.place(((body.width - w) * originX).roundToInt(), ((body.height - h) * originY).roundToInt())
            body.place(0, 0)
        }
    }
}

/** Versi untuk dialog yang menggambar kacanya sendiri: lebar dan tinggi mengikuti kurva yang sama. */
internal fun Modifier.liquidMorphIn(): Modifier = composed {
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) { clock.animateTo(MORPH_OPEN_MS.toFloat(), tween(MORPH_OPEN_MS, easing = LinearEasing)) }
    val t = (clock.value / 330f).coerceIn(0f, 1f)
    this
        .graphicsLayer {
            scaleX = (.12f + .88f * keyAt(clock.value, 1)).coerceAtMost(1f)
            scaleY = (.12f + .88f * keyAt(clock.value, 2)).coerceAtMost(1f)
            alpha = (clock.value / 100f).coerceIn(0f, 1f)
        }
        .then(if (t < .99f) Modifier.blur((8f * (1f - t)).dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded) else Modifier)
}
