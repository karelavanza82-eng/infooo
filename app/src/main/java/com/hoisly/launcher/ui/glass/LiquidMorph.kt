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
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/** Efek "gelembung cair" yang sama dengan tombol Add Shortcut di Control Center: {ms, lebar, tinggi}. */
private val KEYS = arrayOf(
    floatArrayOf(0f, 0f, 0f), floatArrayOf(33f, .07f, .12f), floatArrayOf(66f, .19f, .32f),
    floatArrayOf(100f, .36f, .54f), floatArrayOf(133f, .50f, .61f), floatArrayOf(200f, .71f, .78f),
    floatArrayOf(266f, .82f, .87f), floatArrayOf(333f, .97f, .99f), floatArrayOf(420f, 1.03f, 1.03f),
    floatArrayOf(500f, 1f, 1f),
)
internal const val MORPH_OPEN_MS = 340
internal const val MORPH_CLOSE_MS = 260

private fun keyAt(ms: Float, column: Int): Float {
    val next = KEYS.indexOfFirst { it[0] >= ms }
    if (next <= 0) return if (next == 0) KEYS[0][column] else 1f
    val a = KEYS[next - 1]
    val b = KEYS[next]
    return a[column] + (b[column] - a[column]) * ((ms - a[0]) / (b[0] - a[0]))
}

/** Waktu kurva dipadatkan: 500 ms kurva dimainkan dalam [MORPH_OPEN_MS]. */
private fun curve(ms: Float, column: Int) = keyAt(ms * 500f / MORPH_OPEN_MS, column)

/** Teks muncul di paruh kedua; saat menutup hilang lebih dulu. */
private fun textAt(ms: Float, closing: Boolean): Float {
    val t = ms / MORPH_OPEN_MS
    return if (closing) ((t - .65f) / .2f).coerceIn(0f, 1f) else ((t - .3f) / .3f).coerceIn(0f, 1f)
}

/**
 * Panel yang tumbuh dari gelembung di sudut ([originX], [originY]: 0..1) menjadi tile penuh.
 * RINGAN: kaca diukur dan digambar sekali pada ukuran penuh, animasinya hanya skala dan transparansi di GPU
 * ([ms] dibaca di fase gambar, jadi tidak ada susun ulang, ukur ulang, atau blur per frame).
 */
@Composable
internal fun LiquidMorphPanel(
    ms: () -> Float,
    closing: Boolean,
    originX: Float,
    originY: Float,
    surface: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Layout(
        content = {
            Box(
                Modifier.graphicsLayer {
                    val now = ms()
                    val start = 31.dp.toPx()
                    transformOrigin = TransformOrigin(originX, originY)
                    scaleX = (start + (size.width - start) * curve(now, 1)) / size.width.coerceAtLeast(1f)
                    scaleY = (start + (size.height - start) * curve(now, 2)) / size.height.coerceAtLeast(1f)
                    alpha = if (now > 0f) 1f else 0f
                },
                propagateMinConstraints = true,
            ) { surface() }
            Column(
                Modifier.graphicsLayer {
                    val t = textAt(ms(), closing)
                    alpha = t
                    scaleX = .92f + .08f * t
                    scaleY = scaleX
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                },
                content = content,
            )
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val body = measurables[1].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val glass = measurables[0].measure(Constraints.fixed(body.width, body.height))
        layout(body.width, body.height) {
            glass.place(0, 0)
            body.place(0, 0)
        }
    }
}

/** Versi untuk dialog yang menggambar kacanya sendiri: hanya skala dan transparansi. */
internal fun Modifier.liquidMorphIn(): Modifier = composed {
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) { clock.animateTo(MORPH_OPEN_MS.toFloat(), tween(MORPH_OPEN_MS, easing = LinearEasing)) }
    graphicsLayer {
        scaleX = (.12f + .88f * curve(clock.value, 1)).coerceAtMost(1f)
        scaleY = (.12f + .88f * curve(clock.value, 2)).coerceAtMost(1f)
        alpha = (clock.value / 80f).coerceIn(0f, 1f)
    }
}
