package com.akira.island.island

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import com.hoisly.launcher.ui.performance.PerformanceFx
import com.hoisly.launcher.ui.performance.PerformanceTimeline
import kotlin.math.sin

/** The island at its biggest: this much wider and taller than the resting pill. */
private const val BLOB_WIDTH_GAIN = 0.30f
private const val BLOB_HEIGHT_GAIN = 1.05f

/** Corner radius of the big shape as a share of its height (the reference is nearly an ellipse). */
private const val BLOB_CORNER = 0.47f

/** A taller island than this is an expanded card, not the resting pill. */
private const val MAX_REST_HEIGHT_DP = 64f

private val LightColors = listOf(
    Color(0xFF2F6BFF), // blue
    Color(0xFFB65CFF), // violet
    Color(0xFFFF4D6D), // red
    Color(0xFFFFB347), // amber
)

/**
 * Switch-on of Performance mode, first part: the island turns into a big rounded shape with a ribbon of
 * coloured light along its bottom edge, holds it for a moment and, once the screen has been pulled into
 * it, shrinks back to the pill. Timing comes from [PerformanceTimeline]; outside the effect it draws nothing.
 */
@Composable
internal fun PerformanceIslandBlob(body: () -> Rect) {
    Canvas(Modifier.fillMaxSize()) {
        val ms = PerformanceFx.elapsedMs
        val k = PerformanceTimeline.blob(ms)
        if (k <= 0.001f) return@Canvas
        val rest = body()
        val w0 = rest.width
        val h0 = rest.height
        // An expanded card is already bigger than the effect's shape: leave it alone.
        if (w0 <= 1f || h0 <= 1f || h0 > MAX_REST_HEIGHT_DP * density) return@Canvas
        val w = w0 * (1f + BLOB_WIDTH_GAIN * k)
        val h = h0 * (1f + BLOB_HEIGHT_GAIN * k)
        val left = rest.center.x - w / 2f
        val top = rest.top
        val radius = h0 / 2f + (h * BLOB_CORNER - h0 / 2f) * k
        val shape = Path().apply {
            addRoundRect(RoundRect(left, top, left + w, top + h, CornerRadius(radius, radius)))
        }
        drawPath(shape, Color.Black)
        val glow = PerformanceTimeline.glow(ms)
        if (glow > 0.001f) clipPath(shape) { drawLight(left, top, w, h, ms, glow) }
    }
}

/** Ribbon of light on the bottom edge: soft flat blobs of colour that drift sideways, with a bright core line. */
private fun DrawScope.drawLight(left: Float, top: Float, w: Float, h: Float, ms: Long, glow: Float) {
    val base = top + h - h * 0.05f
    val t = ms / 520f
    LightColors.forEachIndexed { i, color ->
        val cx = left + w * (0.5f + 0.30f * sin(t + i * 1.6f))
        val r = w * 0.34f
        val center = Offset(cx, base)
        withTransform({ scale(1f, 0.32f, center) }) {
            drawCircle(
                brush = Brush.radialGradient(listOf(color.copy(alpha = 0.95f * glow), Color.Transparent), center = center, radius = r),
                radius = r,
                center = center,
            )
        }
    }
    val lineY = top + h - h * 0.07f
    val line = Brush.horizontalGradient(
        listOf(Color.Transparent, Color.White.copy(alpha = 0.85f * glow), Color.Transparent),
        startX = left + w * 0.15f,
        endX = left + w * 0.85f,
    )
    drawRect(line, topLeft = Offset(left + w * 0.15f, lineY), size = Size(w * 0.70f, h * 0.025f))
}
