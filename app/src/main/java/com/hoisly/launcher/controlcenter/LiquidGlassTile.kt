package com.hoisly.launcher.controlcenter

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * Compose port of GlassTileView (ControlCenterVerticalPager). The blurred backdrop behind the tile still comes from the
 * launcher's own glass source ([glass] draws it first); this layer adds exactly the glass of the source file on top:
 *
 *  - body : diagonal white 34 % -> 11 % -> 20 % (0x57 / 0x1C / 0x33)
 *  - specular top-left : radial white 42 % (0x6B) fading to 0, centre (0.18 w, -0.05 h), radius 0.75 x the long side
 *  - specular bottom-right : radial white 16 % (0x29), centre (w, 1.1 h), radius 0.6 x the long side
 *  - edge : 1.2 dp stroke, vertical white 55 % (0x8C) -> 15 % (0x26) at 60 % -> 22 % (0x38), bright at the top, dim below
 */
internal object LiquidGlassSpec {
    val body = longArrayOf(0x57FFFFFF, 0x1CFFFFFF, 0x33FFFFFF)
    val bodyStops = floatArrayOf(0f, 0.52f, 1f)
    const val SPEC_A = 0x6BFFFFFF
    const val SPEC_B = 0x29FFFFFF
    val edge = longArrayOf(0x8CFFFFFF, 0x26FFFFFF, 0x38FFFFFF)
    val edgeStops = floatArrayOf(0f, 0.6f, 1f)
    const val EDGE_DP = 1.2f
}

/** Body + the two speculars. Drawn UNDER the content, clipped to [shape]. [strength] scales every alpha (0..1). */
internal fun Modifier.liquidGlassBody(shape: Shape, strength: Float = 1f): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val long = max(w, h)
    val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    fun c(v: Long) = Color(v.toInt().toLong() and 0xFFFFFFFFL).let { it.copy(alpha = it.alpha * strength) }
    val body = Brush.linearGradient(
        LiquidGlassSpec.bodyStops[0] to c(LiquidGlassSpec.body[0]),
        LiquidGlassSpec.bodyStops[1] to c(LiquidGlassSpec.body[1]),
        LiquidGlassSpec.bodyStops[2] to c(LiquidGlassSpec.body[2]),
        start = Offset.Zero, end = Offset(w, h),
    )
    val specA = Brush.radialGradient(
        0f to c(LiquidGlassSpec.SPEC_A.toLong()), 1f to Color.Transparent,
        center = Offset(w * 0.18f, -h * 0.05f), radius = long * 0.75f,
    )
    val specB = Brush.radialGradient(
        0f to c(LiquidGlassSpec.SPEC_B.toLong()), 1f to Color.Transparent,
        center = Offset(w, h * 1.1f), radius = long * 0.6f,
    )
    onDrawBehind {
        clipPath(path) {
            drawRect(body)
            drawRect(specA)
            drawRect(specB)
        }
    }
}

/** The 1.2 dp edge of GlassTileView, drawn OVER the content (so it stays crisp on top of icons). */
internal fun Modifier.liquidGlassEdge(shape: Shape, strength: Float = 1f): Modifier = drawWithCache {
    val w = LiquidGlassSpec.EDGE_DP.dp.toPx()
    val inset = w / 2f
    val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    fun c(v: Long) = Color(v.toInt().toLong() and 0xFFFFFFFFL).let { it.copy(alpha = it.alpha * strength) }
    val brush = Brush.verticalGradient(
        LiquidGlassSpec.edgeStops[0] to c(LiquidGlassSpec.edge[0]),
        LiquidGlassSpec.edgeStops[1] to c(LiquidGlassSpec.edge[1]),
        LiquidGlassSpec.edgeStops[2] to c(LiquidGlassSpec.edge[2]),
        startY = 0f, endY = size.height,
    )
    val stroke = Stroke(w)
    onDrawWithContent {
        drawContent()
        // Stroke along the outline, half of it inside (same as GlassTileView's inset round rect).
        withTransform({
            val sx = ((size.width - 2f * inset) / size.width).coerceAtLeast(0.01f)
            val sy = ((size.height - 2f * inset) / size.height).coerceAtLeast(0.01f)
            scale(sx, sy, pivot = Offset(size.width / 2f, size.height / 2f))
        }) { drawPath(path, brush, style = stroke) }
    }
}
