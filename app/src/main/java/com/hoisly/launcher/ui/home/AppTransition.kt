package com.hoisly.launcher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.lerp as lerpRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.util.lerp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.LauncherViewModel
import com.hoisly.launcher.ui.theme.Motion
import kotlin.math.roundToInt


enum class AppTransitionPhase { Opening, Closing }

/** An app opening out of its icon, or closing back into it. [bounds] is in window pixels. */
@Immutable
data class AppTransition(
    val id: Long,
    val phase: AppTransitionPhase,
    val bounds: Rect,
    val icon: ImageBitmap?,
    val color: Color,
)

/** Average color of [icon], slightly darkened: the colour of the surface that grows from it. */
fun iconSurfaceColor(icon: ImageBitmap?): Color {
    val bitmap = icon?.asAndroidBitmap() ?: return Color.Black
    return runCatching {
        val pixel = android.graphics.Bitmap.createScaledBitmap(bitmap, 1, 1, true).getPixel(0, 0)
        androidx.compose.ui.graphics.lerp(Color(pixel).copy(alpha = 1f), Color.Black, 0.25f)
    }.getOrDefault(Color.Black)
}

@Composable
fun AppTransitionOverlay(vm: LauncherViewModel, progress: Animatable<Float, AnimationVector1D>) {
    val current by vm.appTransition.collectAsStateWithLifecycle()
    val settings by vm.settings.state.collectAsStateWithLifecycle()
    val transition = current
    val outgoing by vm.appTransitionOut.collectAsStateWithLifecycle()
    // Surface of an app cancelled by tapping another icon: shrinks away while the new one grows.
    val outProgress = remember { Animatable(0f) }
    // The shrink of a cancelled surface runs in its own scope. Inside the effect below it was
    // cancelled whenever the transition changed again (a new tap, or the app closing), so
    // endOutgoing never ran and a half-grown coloured surface stayed on screen.
    val outScope = rememberCoroutineScope()
    val outJob = remember { arrayOfNulls<Job>(1) }
    val style = settings.appAnimationStyle
    val speedFactor = (1.35f - settings.animationSpeedPercent.coerceIn(0, 100) / 100f * 0.7f).coerceIn(0.55f, 1.35f)

    LaunchedEffect(transition?.id, transition?.phase, style, speedFactor) {
        val t = transition ?: return@LaunchedEffect
        // All three Hoisly presets share the same launch lifecycle and speed control.
        // Only their drawing geometry differs; no style relies on a delayed blank surface.
        val base = when (style) {
            "HOISLY2" -> 440
            "HOISLY3" -> 460
            else -> Motion.APP_OPEN_MS
        }
        val duration = (base * speedFactor).roundToInt().coerceAtLeast(1)
        val closeBase = when (style) {
            "HOISLY2" -> 370
            "HOISLY3" -> 380
            else -> Motion.APP_CLOSE_MS
        }
        val closeDuration = (closeBase * speedFactor).roundToInt().coerceAtLeast(1)
        val easing = when (style) {
            "HOISLY2" -> androidx.compose.animation.core.CubicBezierEasing(0.18f, 0.72f, 0.22f, 1f)
            "HOISLY3" -> LaunchiiAppMotion.spring(duration.toLong())
            else -> Motion.IosEasing
        }
        when (t.phase) {
            AppTransitionPhase.Opening -> {
                val out = vm.appTransitionOut.value
                if (out != null) {
                    // Hand the half-grown surface of the cancelled app over to the outgoing layer.
                    outJob[0]?.cancel()
                    outProgress.snapTo(progress.value)
                    outJob[0] = outScope.launch {
                        outProgress.animateTo(0f, tween((170 * speedFactor).roundToInt().coerceAtLeast(1)))
                        vm.endOutgoing(out.id)
                    }
                }
                progress.snapTo(0f)
                progress.animateTo(1f, tween(duration, easing = easing))
            }
            AppTransitionPhase.Closing -> {
                progress.animateTo(0f, tween(closeDuration, easing = easing))
                vm.endAppTransition(t.id)
            }
        }
    }

    val out = outgoing
    if (transition == null && out == null) return
    Canvas(Modifier.fillMaxSize()) {
        if (out != null) drawAppTransitionVisual(style, out.bounds, out.icon, out.color, outProgress.value)
        if (transition != null) drawAppTransitionVisual(style, transition.bounds, transition.icon, transition.color, progress.value)
    }
}

/** Shared renderer for the three built-in Hoisly app open/close styles. */
fun DrawScope.drawAppTransitionVisual(style: String, bounds: Rect, icon: ImageBitmap?, color: Color, progress: Float) {
    when (style) {
        "HOISLY2" -> drawHoisly2(bounds, icon, color, progress)
        "HOISLY3" -> drawHoisly3(bounds, icon, color, progress)
        else -> drawHoislySurface(bounds, icon, color, progress)
    }
}

/** HIOSLY 1 — original default icon-to-screen surface morph. */
private fun DrawScope.drawHoislySurface(bounds: Rect, icon: ImageBitmap?, color: Color, progress: Float) {
    val p = progress.coerceIn(0f, 1f)
    val rect = lerpRect(bounds, Rect(Offset.Zero, size), p)
    val corner = lerp(bounds.width * 0.2237f, Motion.APP_WINDOW_CORNER_DP * density, p)
    drawRoundRect(color.copy(alpha = (p * 5f).coerceIn(0f, 1f)), rect.topLeft, rect.size, CornerRadius(corner))
    drawIconContinuously(icon, rect.center, lerp(bounds.width, bounds.width * 1.25f, p))
}

/** HIOSLY 2 — full-screen zoom card; smooth deceleration and a continuously visible app icon. */
private fun DrawScope.drawHoisly2(bounds: Rect, icon: ImageBitmap?, color: Color, progress: Float) {
    val p = progress.coerceIn(0f, 1f)
    val end = Rect(0f, 0f, size.width, size.height)
    val rect = lerpRect(bounds, end, p)
    val corner = lerp(bounds.width * 0.24f, 0f, p)
    drawRect(Color.Black.copy(alpha = 0.12f * p))
    drawRoundRect(color.copy(alpha = (p * 4.5f).coerceIn(0f, 1f)), rect.topLeft, rect.size, CornerRadius(corner))
    val iconSide = lerp(bounds.width, bounds.width * 1.08f, p)
    drawIconContinuously(icon, rect.center, iconSide)
    // A subtle edge highlight gives the growing card depth without introducing a blank frame.
    if (p < 0.96f) {
        drawRoundRect(Color.White.copy(alpha = 0.10f * (1f - p)), rect.topLeft, rect.size,
            CornerRadius(corner), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f * density))
    }
}

/** HIOSLY 3 — soft elastic expansion with a restrained halo around the original icon. */
private fun DrawScope.drawHoisly3(bounds: Rect, icon: ImageBitmap?, color: Color, progress: Float) {
    val p = progress.coerceIn(0f, 1f)
    val eased = (p * p * (3f - 2f * p)).coerceIn(0f, 1f)
    val scale = lerp(1f, 1.035f, kotlin.math.sin(p * Math.PI).toFloat())
    val target = Rect(
        (size.width * (1f - scale)) / 2f,
        (size.height * (1f - scale)) / 2f,
        size.width - (size.width * (1f - scale)) / 2f,
        size.height - (size.height * (1f - scale)) / 2f,
    )
    val rect = lerpRect(bounds, target, eased)
    val corner = lerp(bounds.width * 0.23f, 30f * density, eased)
    val haloRadius = lerp(bounds.width * 0.55f, size.width * 0.82f, eased)
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.18f * p), Color.Transparent), bounds.center, haloRadius), haloRadius, bounds.center)
    drawRect(Color.Black.copy(alpha = 0.08f * p))
    drawRoundRect(color.copy(alpha = (p * 5f).coerceIn(0f, 1f)), rect.topLeft, rect.size, CornerRadius(corner))
    drawIconContinuously(icon, rect.center, lerp(bounds.width, bounds.width * 1.18f, eased))
}

/** Keep the actual tapped app icon painted for every available launcher frame. */
private fun DrawScope.drawIconContinuously(icon: ImageBitmap?, center: Offset, side: Float) {
    if (icon == null || side <= 0f) return
    val left = center.x - side / 2f
    val top = center.y - side / 2f
    val rect = Rect(left, top, left + side, top + side)
    val clip = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(side * 0.22f))) }
    clipPath(clip) {
        drawImage(icon,
            dstOffset = androidx.compose.ui.unit.IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = androidx.compose.ui.unit.IntSize(side.roundToInt().coerceAtLeast(1), side.roundToInt().coerceAtLeast(1)),
            alpha = 1f)
    }
}
