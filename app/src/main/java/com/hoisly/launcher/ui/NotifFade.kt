package com.hoisly.launcher.ui

import org.iosclone.keyboard.theme.ccEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.PI

/** Latar semua island & notifikasi: hitam di atas, makin tembus pandang ke bawah. Tanpa blur. */
internal val NotifFadeBrush = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.96f),
    0.30f to Color.Black.copy(alpha = 0.82f),
    0.60f to Color.Black.copy(alpha = 0.54f),
    1f to Color.Black.copy(alpha = 0.22f),
)

/** Cahaya meliuk di seluruh bibir bawah, dari ujung ke ujung. */
internal fun Modifier.notifLight(animate: Boolean = true): Modifier = composed {
    val phase = if (animate && !com.hoisly.launcher.ui.theme.Motion.isPerformance) rememberInfiniteTransition(label = "light").animateFloat(
        0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart), label = "phase")
    else null
    drawBehind { waveLight(phase?.value ?: 0f, minOf(size.height * 0.20f, 22.dp.toPx())) }
}

internal fun Modifier.notifFade(shape: Shape): Modifier =
    clip(shape).background(NotifFadeBrush).notifLight().ccEdge(shape)

private val waveColors = listOf(Color(0xFF35A8E8), Color(0xFFD8F6FF), Color(0xFFF6E8C8), Color(0xFFF0BE94), Color(0xFF9A9AC0))

private fun waveColor(position: Float): Color {
    val p = (position - floor(position)) * waveColors.size
    val i = p.toInt() % waveColors.size
    return lerp(waveColors[i], waveColors[(i + 1) % waveColors.size], p - p.toInt())
}

/** [t] berputar 0..2π, [band] tinggi maksimum cahaya. */
private fun DrawScope.waveLight(t: Float, band: Float) {
    val w = size.width
    if (w <= 0f || band <= 0f) return
    val turn = t / (2f * PI.toFloat())
    val corner = minOf(size.height / 2f, 44.dp.toPx())
    // Mengikuti lengkung sudut bawah, supaya cahayanya sampai ke ujung.
    fun floorAt(x: Float): Float {
        val inside = minOf(x, w - x).coerceAtLeast(0f)
        if (inside >= corner) return size.height
        val d = corner - inside
        return size.height - (corner - sqrt(corner * corner - d * d))
    }
    fun glow(x: Float, rx: Float, ry: Float, color: Color, alpha: Float) {
        val center = Offset(x, floorAt(x))
        scale(1f, ry / rx, center) {
            drawCircle(Brush.radialGradient(
                0f to color.copy(alpha = alpha), 0.5f to color.copy(alpha = alpha * 0.45f), 1f to Color.Transparent,
                center = center, radius = rx), rx, center, blendMode = BlendMode.Screen)
        }
    }
    for (i in 0..24) {
        val u = i / 24f
        val lift = 0.60f + 0.40f * sin(u * 3f * PI.toFloat() - t)
        glow(u * w, w * 0.09f, band * lift, waveColor(u + turn), 0.55f)
    }
    // Bola cahaya yang berkeliling kiri-kanan.
    glow(w * (0.5f + 0.42f * sin(t)), w * 0.18f, band * 0.8f, Color.White, 0.70f)
}
