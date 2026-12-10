package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.GlassStyle
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.glass
import kotlin.math.roundToInt

/*
 * The glass lip: the curved, glassy bottom edge of the Notification Center sheet while it is on its way (pulled down or
 * put away). Same idea as the glass plate of the lock screen swipe up (shared Liquid / Frosted renderer, maximum
 * refraction, edge highlight, drop shadow), but it is only a BAND along the bottom edge.
 *
 * A full-screen plate would be opaque (glass always paints its body) and hide Home, while the sheet has to stay
 * see-through until it has arrived at the bottom. So the band is faded out upwards: only the lens at the edge is
 * glass, everything above it is still Home.
 */

/** Bottom corner radius of the sheet while it is not fully open (the lock screen uses the same 48 dp). */
internal val NC_EDGE_RADIUS = 48.dp

/** Corner radius of the sheet's bottom edge: full while pulled, shrinking to 0 over the last ~17% of the way down. */
internal fun ncEdgeRadiusPx(fraction: Float, maxRadiusPx: Float): Float =
    ((1f - fraction) * 6f).coerceIn(0f, 1f) * maxRadiusPx

/** Height of the glass band. Taller than twice the corner radius, otherwise the lens shader cannot fit the corners. */
private val LIP_BAND = 132.dp
/** Distance above the edge where the glass starts to show... */
private val LIP_FADE_START = 46.dp
/** ...and where it is fully there (the lens bevel itself is ~18 dp wide). */
private val LIP_FADE_END = 20.dp
/** Room under the edge so the drop shadow of Liquid glass is not cut off. */
private val LIP_SHADOW_ROOM = 28.dp
/** The lip is gone once the sheet is within this share of the screen from fully open (its edge leaves the screen). */
private const val LIP_VANISH_SPAN = 0.06f

@Composable
internal fun NotificationCenterGlassLip(
    state: NotificationCenterState,
    glassSource: GlassSource,
    glassStyle: GlassStyle,
) {
    // Follows the glass settings (Frosted / Liquid, tint); only the edge is forced on and the lens to full strength.
    val style = remember(glassStyle) { glassStyle.copy(edge = true, refraction = 1f) }
    val density = LocalDensity.current
    val bandPx = with(density) { LIP_BAND.toPx() }
    val fadeStartPx = with(density) { LIP_FADE_START.toPx() }
    val fadeEndPx = with(density) { LIP_FADE_END.toPx() }
    val totalPx = bandPx + with(density) { LIP_SHADOW_ROOM.toPx() }
    val maxCornerPx = with(density) { NC_EDGE_RADIUS.toPx() }
    val frosted = style.mode == GlassMode.Frosted
    val rimPath = remember { Path() }

    // Quantised, so the shape is rebuilt every few pixels and not on every frame.
    val cornerStep by remember(state) {
        derivedStateOf { (ncEdgeRadiusPx(state.fraction, maxCornerPx) / 4f).roundToInt() * 4 }
    }
    // Top corners stay ~0 but never exactly 0 (the shader divides by the corner radius).
    val shape = remember(cornerStep) {
        val r = maxOf(cornerStep.toFloat(), 2f)
        RoundedCornerShape(2f, 2f, r, r)
    }
    // Transparent far above the edge, solid from the bevel down (and through the shadow room under the edge).
    val mask = remember(bandPx, fadeStartPx, fadeEndPx, totalPx) {
        Brush.verticalGradient(
            0f to Color.Transparent,
            ((bandPx - fadeStartPx) / totalPx) to Color.Transparent,
            ((bandPx - fadeEndPx) / totalPx) to Color.Black,
            1f to Color.Black,
        )
    }
    val rimBrush = remember(bandPx) {
        Brush.verticalGradient(
            0f to Color.Transparent,
            0.55f to Color.White.copy(alpha = 0.10f),
            1f to Color.White.copy(alpha = 0.85f),
            startY = 0f,
            endY = bandPx,
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heightPx = constraints.maxHeight.toFloat()
        CompositionLocalProvider(
            LocalGlassSource provides glassSource,
            LocalGlassStyle provides style,
        ) {
            Box(
                Modifier.fillMaxWidth().height(LIP_BAND + LIP_SHADOW_ROOM)
                    // offset (layout), not translationY, so the glass re-reads its window position every frame.
                    .offset { IntOffset(0, (state.fraction * heightPx - bandPx).roundToInt()) }
                    .graphicsLayer {
                        alpha = ((1f - state.fraction) / LIP_VANISH_SPAN).coerceIn(0f, 1f)
                        // Offscreen: the mask below must only act on the glass, not on what is behind it.
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        if (frosted) {
                            // Frosted glass has only a hairline edge: add a clear bright rim so the curve reads at once.
                            rimPath.reset()
                            rimPath.addOutline(shape.createOutline(Size(size.width, bandPx), layoutDirection, this))
                            drawPath(rimPath, rimBrush, style = Stroke(1.6.dp.toPx()))
                        }
                        drawRect(mask, blendMode = BlendMode.DstIn)
                    },
            ) {
                Box(Modifier.fillMaxWidth().height(LIP_BAND).glass(shape, profile = GlassProfile.Panel))
            }
        }
    }
}
