package com.akira.island.island

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import com.hoisly.launcher.ui.performance.PerformanceFx
import com.hoisly.launcher.ui.performance.PerformanceTimeline
import kotlin.math.PI
import kotlin.math.sin

/** A taller island than this is an expanded card, not the resting pill. */
private const val MAX_REST_HEIGHT_DP = 64f

/** The light of the flare, cycled from one side to the other: cyan, blue, violet, magenta, red, orange, white-yellow. */
private val Rainbow = listOf(
    Color(0xFF19E6FF),
    Color(0xFF2F6BFF),
    Color(0xFFB65CFF),
    Color(0xFFFF3DA5),
    Color(0xFFFF4D2E),
    Color(0xFFFFB347),
    Color(0xFFFFF1B8),
)

private fun rainbowAt(u: Float): Color {
    val x = ((u % 1f) + 1f) % 1f * Rainbow.size
    val i = x.toInt() % Rainbow.size
    return lerp(Rainbow[i], Rainbow[(i + 1) % Rainbow.size], x - x.toInt())
}

/**
 * Switch-on of Performance mode, first part. The island swells into a fully rounded egg, like the reference:
 *  - the upper part stays pure black,
 *  - a rainbow flare (a horizontal lens of cyan / blue / violet / red / orange light) lies on [PerformanceTimeline.GLASS_LINE],
 *  - under the flare the island is glass: nothing is painted there except a faint tint and the bright rim, so the
 *    home screen shows through it, and the home screen shader magnifies and squeezes what is behind it.
 * After the hold the shape shrinks back to the pill. Timing comes from [PerformanceTimeline]; outside the effect it draws nothing.
 */
@Composable
internal fun PerformanceIslandBlob(body: () -> Rect) {
    val box = remember { FloatArray(5) }
    Canvas(Modifier.fillMaxSize()) {
        val ms = PerformanceFx.elapsedMs
        val k = PerformanceTimeline.blob(ms)
        if (k <= 0.001f) return@Canvas
        val rest = body()
        val w0 = rest.width
        val h0 = rest.height
        // An expanded card is already bigger than the effect's shape: leave it alone.
        if (w0 <= 1f || h0 <= 1f || h0 > MAX_REST_HEIGHT_DP * density) return@Canvas
        PerformanceFx.publishRest(rest.left, rest.top, rest.right, rest.bottom)
        PerformanceTimeline.blobBox(rest.left, rest.top, rest.right, rest.bottom, k, box)
        val left = box[0]
        val top = box[1]
        val right = box[2]
        val bottom = box[3]
        val r = box[4]
        val w = right - left
        val h = bottom - top
        val shape = Path().apply { addRoundRect(RoundRect(left, top, right, bottom, CornerRadius(r, r))) }
        val glow = PerformanceTimeline.glow(ms)
        val lens = PerformanceTimeline.lens(ms)
        val line = top + h * PerformanceTimeline.GLASS_LINE

        clipPath(shape) {
            // Black above the flare, fading out into the glass below it (the pill at rest is solid black).
            val clear = lens * lens * (3f - 2f * lens)
            val black = Color.Black
            drawRect(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to black,
                        (PerformanceTimeline.GLASS_LINE - 0.07f) to black,
                        (PerformanceTimeline.GLASS_LINE + 0.06f) to black.copy(alpha = 1f - clear),
                        1f to black.copy(alpha = 1f - clear),
                    ),
                    startY = top,
                    endY = bottom,
                ),
                topLeft = Offset(left, top),
                size = androidx.compose.ui.geometry.Size(w, h),
            )
            if (glow > 0.001f) drawFlare(left, right, line, h, ms, glow)
            if (lens > 0.001f) {
                // Faint frosted tint inside the glass.
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.06f * lens)),
                        startY = line,
                        endY = bottom,
                    ),
                    topLeft = Offset(left, line),
                    size = androidx.compose.ui.geometry.Size(w, bottom - line),
                )
            }
        }
        if (lens > 0.001f) drawRim(shape, (left + right) / 2f, (top + bottom) / 2f, lens)
    }
}

/**
 * The rainbow flare: a lens-shaped streak, thick in the middle and tapering to both ends, curved a little like a
 * smile turned upside down. Its colours flow sideways with time. Drawn with additive light: a wide soft glow, a
 * tighter glow, the coloured body and a white-hot core.
 */
private fun DrawScope.drawFlare(left: Float, right: Float, y: Float, h: Float, ms: Long, glow: Float) {
    val w = right - left
    val cx = (left + right) / 2f
    val x0 = cx - w * 0.40f
    val x1 = cx + w * 0.40f
    val phase = ms / 2400f
    val breathe = 0.88f + 0.12f * sin(ms / 380f)
    val n = 14
    val stops = Array(n + 1) { i ->
        val pos = i / n.toFloat()
        val env = Math.pow(sin(PI.toFloat() * pos).coerceAtLeast(0f).toDouble(), 0.7).toFloat()
        pos to rainbowAt(pos * 1.1f + phase).copy(alpha = (env * glow).coerceIn(0f, 1f))
    }
    val colored = Brush.horizontalGradient(colorStops = stops, startX = x0, endX = x1)
    val thick = h * 0.05f * breathe
    for ((scale, alpha) in listOf(3.0f to 0.22f, 1.8f to 0.45f, 1.0f to 1f)) {
        val t = thick * scale
        val lens = Path().apply {
            moveTo(x0, y + h * 0.045f)
            quadraticTo(cx, y - h * 0.025f - 2f * t, x1, y + h * 0.045f)
            quadraticTo(cx, y - h * 0.025f + 2f * t, x0, y + h * 0.045f)
            close()
        }
        drawPath(lens, colored, alpha = alpha, blendMode = BlendMode.Plus)
    }
    val core = Brush.horizontalGradient(
        listOf(Color.Transparent, Color.White.copy(alpha = 0.9f * glow), Color.Transparent),
        startX = cx - w * 0.22f,
        endX = cx + w * 0.22f,
    )
    val coreLens = Path().apply {
        moveTo(cx - w * 0.22f, y + h * 0.02f)
        quadraticTo(cx, y - h * 0.025f - thick * 0.5f, cx + w * 0.22f, y + h * 0.02f)
        quadraticTo(cx, y - h * 0.025f + thick * 0.5f, cx - w * 0.22f, y + h * 0.02f)
        close()
    }
    drawPath(coreLens, core, blendMode = BlendMode.Plus)
}

/** The thick glass edge of the island: a faint all-round line and a bright, wider one that gathers along the lower half. */
private fun DrawScope.drawRim(shape: Path, cx: Float, cy: Float, lens: Float) {
    val edge = Brush.sweepGradient(
        colorStops = arrayOf(
            0.00f to Color.White.copy(alpha = 0.50f * lens),
            0.12f to Color.White.copy(alpha = 0.85f * lens),
            0.25f to Color.White.copy(alpha = 0.60f * lens),
            0.38f to Color.White.copy(alpha = 0.85f * lens),
            0.50f to Color.White.copy(alpha = 0.50f * lens),
            0.75f to Color.White.copy(alpha = 0.18f * lens),
            1.00f to Color.White.copy(alpha = 0.50f * lens),
        ),
        center = Offset(cx, cy),
    )
    drawPath(shape, edge, style = Stroke(width = 1.6f * density))
    clipPath(shape) {
        drawPath(shape, edge, alpha = 0.30f, style = Stroke(width = 7f * density))
    }
}
