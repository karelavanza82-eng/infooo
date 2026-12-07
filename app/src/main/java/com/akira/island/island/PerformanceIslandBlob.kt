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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.hoisly.launcher.ui.performance.PerformanceFx
import com.hoisly.launcher.ui.performance.PerformanceTimeline
import kotlin.math.PI
import kotlin.math.sin

/** A taller island than this is an expanded card, not the resting pill. */
private const val MAX_REST_HEIGHT_DP = 64f

/** How far the liquid-glass band reaches beyond the bottom edge of the big shape, dp (the home screen shader uses the same band). */
private const val GLASS_BAND_DP = 18f

/** The ribbon of the rainbow, cycled along the bottom edge: cyan, blue, violet, magenta, red, orange, yellow. */
private val Rainbow = listOf(
    Color(0xFF19E6FF),
    Color(0xFF2F6BFF),
    Color(0xFFB65CFF),
    Color(0xFFFF3DA5),
    Color(0xFFFF4D4D),
    Color(0xFFFFB347),
    Color(0xFFFFE45C),
)

private fun rainbowAt(u: Float): Color {
    val x = ((u % 1f) + 1f) % 1f * Rainbow.size
    val i = x.toInt() % Rainbow.size
    return lerp(Rainbow[i], Rainbow[(i + 1) % Rainbow.size], x - x.toInt())
}

/**
 * Switch-on of Performance mode, first part: the island swells into a big cylinder-like shape (flat on top,
 * very round underneath). A flowing rainbow runs along its bottom edge and a liquid-glass lens sits right under
 * the rainbow (its refraction of the icons is done by the home screen shader around the same box). After
 * the hold the shape shrinks back to the pill. Timing comes from [PerformanceTimeline]; outside the effect it draws nothing.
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
        val rb = box[4]
        val rt = h0 / 2f
        val shape = roundedPath(left, top, right, bottom, rt, rb)
        val glow = PerformanceTimeline.glow(ms)
        val lens = PerformanceTimeline.lens(ms)
        val band = GLASS_BAND_DP * density

        // Liquid glass under the rainbow: a frosted, lit band that follows the bottom edge (the refraction itself is in the shader).
        if (lens > 0.001f) drawGlass(left, top, right, bottom, rb, band, lens)
        // Light that spills out of the bottom edge (the outer half of the stroke stays visible, the shape covers the rest).
        if (glow > 0.001f) drawRainbow(shape, (left + right) / 2f, (top + bottom) / 2f, ms, glow, 9f * density, 0.55f)
        drawPath(shape, Color.Black)
        if (glow > 0.001f) {
            clipPath(shape) {
                drawRainbow(shape, (left + right) / 2f, (top + bottom) / 2f, ms, glow, 7f * density, 0.30f)
                drawRainbow(shape, (left + right) / 2f, (top + bottom) / 2f, ms, glow, 2.6f * density, 1f)
                drawInnerLight(left, top, right - left, bottom - top, glow)
            }
        }
    }
}

private fun roundedPath(left: Float, top: Float, right: Float, bottom: Float, rt: Float, rb: Float): Path =
    Path().apply {
        addRoundRect(
            RoundRect(
                left, top, right, bottom,
                topLeftCornerRadius = CornerRadius(rt, rt),
                topRightCornerRadius = CornerRadius(rt, rt),
                bottomRightCornerRadius = CornerRadius(rb, rb),
                bottomLeftCornerRadius = CornerRadius(rb, rb),
            ),
        )
    }

/** A stroke of the bottom half of [shape] coloured by a rainbow that flows sideways; it is transparent along the top half. */
private fun DrawScope.drawRainbow(shape: Path, cx: Float, cy: Float, ms: Long, glow: Float, width: Float, alpha: Float) {
    val steps = 36
    val phase = ms / 2200f
    val stops = Array(steps + 1) { i ->
        val pos = i / steps.toFloat()
        // 3 o'clock = 0, 6 o'clock = 0.25, 9 o'clock = 0.5: only the lower half is lit, brightest at the bottom.
        val env = if (pos < 0.5f) sin(2f * PI.toFloat() * pos).coerceAtLeast(0f) else 0f
        val a = (Math.pow(env.toDouble(), 0.6).toFloat() * glow * alpha).coerceIn(0f, 1f)
        // Colours run along the bottom edge from one side to the other and flow with time.
        pos to rainbowAt(1f - pos * 2f + phase).copy(alpha = a)
    }
    drawPath(shape, Brush.sweepGradient(colorStops = stops, center = Offset(cx, cy)), style = Stroke(width = width))
}

/** Soft coloured haze just inside the bottom edge, plus a thin bright core line, so the rim reads as light and not as paint. */
private fun DrawScope.drawInnerLight(left: Float, top: Float, w: Float, h: Float, glow: Float) {
    val base = top + h - h * 0.04f
    val centerX = left + w / 2f
    val r = w * 0.40f
    val center = Offset(centerX, base)
    withTransform({ scale(1f, 0.30f, center) }) {
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.34f * glow), Color.Transparent), center = center, radius = r),
            radius = r,
            center = center,
        )
    }
    val line = Brush.horizontalGradient(
        listOf(Color.Transparent, Color.White.copy(alpha = 0.55f * glow), Color.Transparent),
        startX = left + w * 0.22f,
        endX = left + w * 0.78f,
    )
    drawRect(line, topLeft = Offset(left + w * 0.22f, top + h - h * 0.045f), size = Size(w * 0.56f, h * 0.012f))
}

/** The frosted band and its bright, curved edge that sit under the rainbow. */
private fun DrawScope.drawGlass(left: Float, top: Float, right: Float, bottom: Float, rb: Float, band: Float, lens: Float) {
    val outer = roundedPath(left - band, top, right + band, bottom + band, rb * 0.5f, rb + band)
    drawPath(
        outer,
        Brush.verticalGradient(
            listOf(Color.Transparent, Color.White.copy(alpha = 0.10f * lens), Color.White.copy(alpha = 0.04f * lens)),
            startY = top + (bottom - top) * 0.5f,
            endY = bottom + band,
        ),
    )
    // Specular edge: bright at the lower corners and along the bottom, faint on the sides.
    val cx = (left + right) / 2f
    val cy = (top + bottom) / 2f
    val edge = Brush.sweepGradient(
        colorStops = arrayOf(
            0.00f to Color.White.copy(alpha = 0.00f),
            0.07f to Color.White.copy(alpha = 0.55f * lens),
            0.25f to Color.White.copy(alpha = 0.30f * lens),
            0.43f to Color.White.copy(alpha = 0.55f * lens),
            0.50f to Color.White.copy(alpha = 0.00f),
            1.00f to Color.White.copy(alpha = 0.00f),
        ),
        center = Offset(cx, cy),
    )
    drawPath(outer, edge, style = Stroke(width = 1.4f * density))
}
