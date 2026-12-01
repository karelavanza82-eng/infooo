package com.hoisly.launcher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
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

/**
 * Window-pixel bounds of the icon whose app is currently opening/closing through the surface, or `null`.
 * The tapped [HomeIcon] hides itself while its own icon is painted by the surface, so only one copy of the
 * icon exists at any frame (no double icon, no ghost left at the origin).
 */
val LocalLaunchSourceBounds = compositionLocalOf<State<Rect?>> { NoLaunchSource }
private val NoLaunchSource: State<Rect?> = mutableStateOf(null)

/**
 * HOISLY SIGNATURE — the single app open/close animation.
 *
 * Mirrors the reference recording: the tapped icon leaves its own spot on a curved path (quadratic Bezier,
 * vertical first, horizontal later), dips slightly, then swells into a softly tilted rounded card that
 * settles into the full screen. Position, size, corner radius and tilt are all driven by the one progress
 * value, so it is a single continuous motion that can be played backwards for closing.
 */
object SignatureMotion {
    const val OPEN_MS = 680
    const val CLOSE_MS = 430
    /** Largest tilt of the card, in degrees, reached around the middle of the motion. */
    const val MAX_TILT_DEG = 5.5f
    /** How much the icon shrinks right after the tap before it swells (fraction of its size). */
    const val DIP = 0.14f
    /** Size lags position (exponent > 1), so the icon travels a little before the card swells. */
    const val SIZE_LAG = 1.3f

    private const val SPRING_STIFFNESS = 110f
    private const val SPRING_DAMPING = 0.88f

    /** Created once: nothing here is allocated per frame. */
    val closeEasing: Easing = CubicBezierEasing(0.30f, 0f, 0.12f, 1f)

    /** Damped spring (under 0.5% overshoot) as a time-based easing for opening. */
    fun openEasing(durationMs: Long): Easing {
        val w = kotlin.math.sqrt(SPRING_STIFFNESS)
        val wd = w * kotlin.math.sqrt(1f - SPRING_DAMPING * SPRING_DAMPING)
        val k = SPRING_DAMPING * w
        return Easing { fraction ->
            if (fraction >= 1f) 1f
            else {
                val t = fraction * durationMs / 1000f
                (1f - kotlin.math.exp(-k * t) * (kotlin.math.cos(wd * t) + (k / wd) * kotlin.math.sin(wd * t)))
            }
        }
    }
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
    val speedFactor = (1.35f - settings.animationSpeedPercent.coerceIn(0, 100) / 100f * 0.7f).coerceIn(0.55f, 1.35f)
    // The canvas is not necessarily at window (0,0); icon bounds are window pixels.
    var canvasOrigin by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(transition?.id, transition?.phase, speedFactor) {
        val t = transition ?: return@LaunchedEffect
        val duration = (SignatureMotion.OPEN_MS * speedFactor).roundToInt().coerceAtLeast(1)
        val closeDuration = (SignatureMotion.CLOSE_MS * speedFactor).roundToInt().coerceAtLeast(1)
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
                progress.animateTo(1f, tween(duration, easing = SignatureMotion.openEasing(duration.toLong())))
            }
            AppTransitionPhase.Closing -> {
                progress.animateTo(0f, tween(closeDuration, easing = SignatureMotion.closeEasing))
                vm.endAppTransition(t.id)
            }
        }
    }

    val out = outgoing
    if (transition == null && out == null) return
    // Draw-only canvas without pointer handlers: touches reach the launcher underneath at all times.
    Canvas(Modifier.fillMaxSize().onGloballyPositioned { canvasOrigin = it.positionInWindow() }) {
        if (out != null) drawHoislySignature(out.bounds, out.icon, out.color, outProgress.value, canvasOrigin)
        if (transition != null) drawHoislySignature(transition.bounds, transition.icon, transition.color, progress.value, canvasOrigin)
    }
}

private fun smooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Draws HOISLY SIGNATURE at [progress] (0 = exactly on the icon, 1 = full screen).
 * [bounds] is in window pixels, [origin] is the window position of this draw area.
 */
fun DrawScope.drawHoislySignature(
    bounds: Rect,
    icon: ImageBitmap?,
    color: Color,
    progress: Float,
    origin: Offset = Offset.Zero,
) {
    val pr = progress.coerceIn(0f, 1.03f)   // keeps the spring's tiny overshoot
    val pc = pr.coerceIn(0f, 1f)
    val screenW = size.width
    val screenH = size.height
    val w0 = bounds.width
    val h0 = bounds.height
    if (w0 <= 0f || h0 <= 0f) return
    val c0x = bounds.center.x - origin.x
    val c0y = bounds.center.y - origin.y
    val c1x = screenW / 2f
    val c1y = screenH / 2f

    // Curved path: quadratic Bezier whose control point keeps x at the icon and pulls y 80% of the way,
    // so the card rises (or falls) first and slides sideways later.
    val dx = c1x - c0x
    val dy = c1y - c0y
    val inv = 1f - pc
    val cx = c0x + dx * pc * pc
    val cy = c0y + dy * (2f * inv * pc * 0.8f + pc * pc)

    // Size: slow start (icon dwells, dips), then swells; height leads width a little.
    val sizeT = Math.pow(pr.toDouble(), SignatureMotion.SIZE_LAG.toDouble()).toFloat()
    val heightT = if (sizeT <= 1f) Math.pow(sizeT.toDouble(), 0.88).toFloat() else sizeT
    val dip = 1f - SignatureMotion.DIP * kotlin.math.sin(Math.PI * (pc / 0.32f).coerceIn(0f, 1f)).toFloat()
    var w = lerp(w0 * dip, screenW, sizeT)
    var h = lerp(h0 * dip, screenH, heightT)

    // Tilt: leans into the direction of travel, strongest for icons far from the centre, zero at both ends.
    val side = if (dx >= 0f) 1f else -1f
    val reach = (kotlin.math.abs(dx) / (screenW / 2f)).coerceIn(0f, 1f)
    val angle = side * SignatureMotion.MAX_TILT_DEG * (0.35f + 0.65f * reach) *
        kotlin.math.sin(Math.PI * pc).toFloat()
    // Grow a hair so a tilted card never exposes the home screen at the screen corners.
    val cover = 0.5f * (screenW + screenH) * kotlin.math.sin(Math.toRadians(kotlin.math.abs(angle).toDouble())).toFloat() * smooth(sizeT)
    w += cover * 2f
    h += cover * 2f

    val corner = lerp(w0 * 0.2237f * dip, Motion.APP_WINDOW_CORNER_DP * density, smooth(sizeT))
        .coerceAtMost(minOf(w, h) / 2f)
    val left = cx - w / 2f
    val top = cy - h / 2f

    rotate(angle, Offset(cx, cy)) {
        // Card colour fades in over the first moments; at progress 0 only the real icon is visible.
        val cardAlpha = smooth(pc / 0.18f)
        if (cardAlpha > 0f) drawRoundRect(color.copy(alpha = cardAlpha), Offset(left, top), Size(w, h), CornerRadius(corner))
        // The real tapped icon rides on the card and dissolves as the card takes over.
        val iconAlpha = 1f - smooth((pc - 0.14f) / 0.42f)
        if (icon != null && iconAlpha > 0f) {
            val iconSide = minOf(minOf(w, h), w0 * dip * lerp(1f, 1.5f, smooth(sizeT)))
            val il = cx - iconSide / 2f
            val ti = cy - iconSide / 2f
            val clip = Path().apply { addRoundRect(RoundRect(Rect(il, ti, il + iconSide, ti + iconSide), CornerRadius(iconSide * 0.2237f))) }
            clipPath(clip) {
                drawImage(
                    icon,
                    dstOffset = androidx.compose.ui.unit.IntOffset(il.roundToInt(), ti.roundToInt()),
                    dstSize = androidx.compose.ui.unit.IntSize(iconSide.roundToInt().coerceAtLeast(1), iconSide.roundToInt().coerceAtLeast(1)),
                    alpha = iconAlpha,
                )
            }
        }
    }
}
