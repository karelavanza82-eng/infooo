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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** A taller island than this is an expanded card, not the resting pill. */
private const val MAX_REST_HEIGHT_DP = 64f

/**
 * The light of the flare, as in the reference: a thin streak that is mostly blue and cyan in the middle with a
 * white-hot core, then violet, and red / orange at the ends. It drifts sideways with time.
 */
private val Rainbow = listOf(
    Color(0xFFFF3B2F),
    Color(0xFFFF8A2B),
    Color(0xFFFFE9C8),
    Color(0xFF19E6FF),
    Color(0xFF2F6BFF),
    Color(0xFFB65CFF),
    Color(0xFFFF3B6E),
)

private fun rainbowAt(u: Float): Color {
    val x = ((u % 1f) + 1f) % 1f * Rainbow.size
    val i = x.toInt() % Rainbow.size
    return lerp(Rainbow[i], Rainbow[(i + 1) % Rainbow.size], x - x.toInt())
}

/**
 * Switch-on of Performance mode, first part. The island widens into a compact iPhone-style capsule:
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
        val w = right - left
        val h = bottom - top
        // Keep a true stadium/capsule contour at every frame. Never interpolate the corner radius
        // toward w/2: that turns the island into the oversized egg visible in the old build.
        val radius = h / 2f
        val shape = Path().apply {
            addRoundRect(RoundRect(left, top, right, bottom, CornerRadius(radius, radius)))
        }
        val pillFrac = (h0 / h).coerceIn(0f, 1f)
        val glow = PerformanceTimeline.glow(ms)
        val lens = PerformanceTimeline.lens(ms)
        val line = top + h * PerformanceTimeline.GLASS_LINE

        clipPath(shape) {
            // Black above the flare, fading out into the glass below it (the pill at rest is solid black).
            val clear = lens * lens * (3f - 2f * lens)
            val black = Color.Black
            // The glass may only start BELOW the pill: the pill is solid black, so it never shows through the glass.
            val fadeStart = max(PerformanceTimeline.GLASS_LINE - 0.07f, pillFrac + 0.02f).coerceAtMost(0.90f)
            val fadeEnd = max(PerformanceTimeline.GLASS_LINE + 0.06f, fadeStart + 0.08f).coerceAtMost(0.98f)
            drawRect(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to black,
                        fadeStart to black,
                        fadeEnd to black.copy(alpha = 1f - clear),
                        1f to black.copy(alpha = 1f - clear),
                    ),
                    startY = top,
                    endY = bottom,
                ),
                topLeft = Offset(left - 16f * density, top),
                size = androidx.compose.ui.geometry.Size(w + 32f * density, h),
            )
            if (glow > 0.001f) drawFlare(left, right, line, h, ms, glow)
            if (lens > 0.001f) {
                // Faint frosted tint inside the glass.
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.06f * lens)),
                        startY = max(line, top + h0),
                        endY = bottom,
                    ),
                    topLeft = Offset(left, max(line, top + h0)),
                    size = androidx.compose.ui.geometry.Size(w, bottom - max(line, top + h0)),
                )
            }
        }
        if (lens > 0.001f) {
            clipPath(shape) { drawGlassReflections(left, top, right, bottom, ms, lens) }
            drawRim(shape, (left + right) / 2f, (top + bottom) / 2f, lens)
        }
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
    // Full width: the streak runs from rim to rim. It starts a little OUTSIDE the island; the island clip cuts it
    // exactly at the edge, so the colours touch the rim on both sides (like the reference photo).
    val over = w * 0.06f
    val x0 = left - over
    val x1 = right + over
    val phase = ms / 3200f
    val breathe = 0.92f + 0.08f * sin(ms / 420f)
    val n = 32
    val stops = Array(n + 1) { i ->
        val pos = i / n.toFloat()
        // Opaque along the whole streak; it only fades in the overshoot outside the island.
        val edge = (over / (x1 - x0)).coerceAtLeast(0.001f)
        val inside = (minOf(pos, 1f - pos) / edge).coerceIn(0f, 1f)
        val env = 0.78f + 0.22f * sin(PI.toFloat() * pos)
        pos to rainbowAt(pos * 0.9f + phase).copy(alpha = (env * glow * inside).coerceIn(0f, 1f))
    }
    val colored = Brush.horizontalGradient(colorStops = stops, startX = x0, endX = x1)
    val thick = h * 0.034f * breathe
    // The streak is an arch: its middle is higher than its ends (like a lens seen from below).
    val rise = h * 0.115f
    val endY = y + h * 0.018f
    // 1) faint mirrored glow under the line: the light bouncing on the glass bowl
    run {
        val t = thick * 2.2f
        val refl = Path().apply {
            moveTo(x0, endY + h * 0.035f)
            quadraticTo(cx, endY + h * 0.035f + rise * 0.55f - t, x1, endY + h * 0.035f)
            quadraticTo(cx, endY + h * 0.035f + rise * 0.55f + t, x0, endY + h * 0.035f)
            close()
        }
        drawPath(refl, colored, alpha = 0.16f, blendMode = BlendMode.Plus)
    }
    // 2) soft bloom, tighter glow and the coloured body. Each is a lens (thick in the middle) PLUS a stroke of
    // constant width along the same arch, so the ends keep their thickness all the way to the rim.
    val arch = Path().apply {
        moveTo(x0, endY)
        quadraticTo(cx + w * 0.025f * sin(ms / 900f), endY - 2.15f * rise, x1, endY)
    }
    for ((scale, alpha) in listOf(3.4f to 0.18f, 1.9f to 0.40f, 1.0f to 1f)) {
        val t = thick * scale
        val lens = Path().apply {
            moveTo(x0, endY)
            quadraticTo(cx + w * 0.025f * sin(ms / 900f), endY - rise - t, x1, endY)
            quadraticTo(cx + w * 0.025f * sin(ms / 900f), endY - rise + t, x0, endY)
            close()
        }
        drawPath(lens, colored, alpha = alpha, blendMode = BlendMode.Plus)
        drawPath(arch, colored, alpha = alpha, style = Stroke(width = t * 1.1f), blendMode = BlendMode.Plus)
    }
    // 3) white-hot core, shorter than the body
    val core = Brush.horizontalGradient(
        listOf(Color.Transparent, Color.White.copy(alpha = 0.85f * glow), Color.Transparent),
        startX = cx - w * 0.16f,
        endX = cx + w * 0.16f,
    )
    val coreLens = Path().apply {
        moveTo(cx - w * 0.16f, endY - rise * 0.55f)
        quadraticTo(cx, endY - rise - thick * 0.45f, cx + w * 0.16f, endY - rise * 0.55f)
        quadraticTo(cx, endY - rise + thick * 0.45f, cx - w * 0.16f, endY - rise * 0.55f)
        close()
    }
    drawPath(coreLens, core, blendMode = BlendMode.Plus)
}

/**
 * Specular reflections inside the lower lens. The reference has a broad soft oval on the
 * lower-left and a narrow curved highlight following the right/bottom glass wall. They move
 * only a few pixels over time, giving the performance-only morph a live optical surface.
 */
private fun DrawScope.drawGlassReflections(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    ms: Long,
    lens: Float,
) {
    val w = right - left
    val h = bottom - top
    val drift = sin(ms / 1450f) * w * 0.012f
    val patchLeft = left + w * 0.12f + drift
    val patchTop = top + h * 0.67f
    val patchRight = left + w * 0.49f + drift
    val patchBottom = top + h * 0.91f
    drawOval(
        Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color.White.copy(alpha = 0.42f * lens),
                0.52f to Color.White.copy(alpha = 0.22f * lens),
                1f to Color.White.copy(alpha = 0.015f * lens),
            ),
            center = Offset((patchLeft + patchRight) / 2f, (patchTop + patchBottom) / 2f),
            radius = (patchRight - patchLeft) * 0.62f,
        ),
        topLeft = Offset(patchLeft, patchTop),
        size = androidx.compose.ui.geometry.Size(patchRight - patchLeft, patchBottom - patchTop),
    )
    val patchEdge = Path().apply {
        moveTo(patchLeft + w * 0.035f, patchTop + h * 0.105f)
        quadraticTo(
            (patchLeft + patchRight) / 2f, patchTop - h * 0.015f,
            patchRight - w * 0.025f, patchTop + h * 0.115f,
        )
        quadraticTo(
            (patchLeft + patchRight) / 2f, patchBottom + h * 0.035f,
            patchLeft + w * 0.035f, patchTop + h * 0.105f,
        )
    }
    drawPath(
        patchEdge,
        Brush.horizontalGradient(
            listOf(
                Color.White.copy(alpha = 0.10f * lens),
                Color.White.copy(alpha = 0.72f * lens),
                Color.White.copy(alpha = 0.18f * lens),
            ),
            startX = patchLeft,
            endX = patchRight,
        ),
        style = Stroke(width = 1.15f * density),
    )

    // A slim, curved specular line on the opposite wall of the glass bowl.
    val rightWall = Path().apply {
        moveTo(left + w * 0.79f, top + h * 0.69f)
        cubicTo(
            left + w * 0.93f, top + h * 0.70f,
            left + w * 0.97f, top + h * 0.82f,
            left + w * 0.91f, top + h * 0.94f,
        )
    }
    drawPath(
        rightWall,
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.06f * lens),
                Color.White.copy(alpha = 0.66f * lens),
                Color.White.copy(alpha = 0.12f * lens),
            ),
            startY = top + h * 0.68f,
            endY = bottom,
        ),
        style = Stroke(width = 1.35f * density),
    )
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
