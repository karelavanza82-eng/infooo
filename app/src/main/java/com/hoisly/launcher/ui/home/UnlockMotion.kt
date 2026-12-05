package com.hoisly.launcher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Hoisly iOS Unlock, the only unlock animation. Every constant below was measured frame by frame (30 fps) from the
 * reference recording by tracking real icons (Libros, Casa, Traducir, YouTube, the dock's Phone) across the frames:
 *
 * - Lock half: the lock picture zooms in a little and softens while its clock and controls shrink and fade
 *   (about 180 ms).
 * - Home half, icons and widgets: everything starts about 3x too big and shrinks to 1x around the CENTRE OF THE
 *   SCREEN (so the grid is spread apart and the outer icons start off-screen). All elements start together but
 *   do not take the same time: the further DOWN an element sits, the shorter its zoom. Lower rows land first
 *   (about 0.3 s), the top row lands last (about 0.9 s), so the cascade runs from the bottom up and the top
 *   icons are "behind", exactly as in the recording.
 * - Home half, dock: the dock does not zoom at all. It rises from below the screen on a damped spring that
 *   overshoots upwards by about 17 % of its travel and then settles.
 *
 * The animation has two halves because the lock screen and Home are two Activities: [lockFx] runs on the lock
 * screen, the Home half right after (see UnlockHandoff). Home is driven by one LINEAR progress value (0..1 over
 * [HOME_TOTAL_S]); every element turns that into its own time, so nothing depends on a shared spring.
 * The settings preview plays the very same functions, so preview and real unlock always match.
 */
@Immutable
data class UnlockElementFx(
    val scale: Float = 1f,
    /** Added on top of the scale-about-own-centre so the element is effectively scaled about the screen centre (px). */
    val translationX: Float = 0f,
    val translationY: Float = 0f,
    val alpha: Float = 1f,
    val blurDp: Float = 0f,
)

@Immutable
data class UnlockLockFx(
    val wallpaperScale: Float = 1f,
    val wallpaperBlurDp: Float = 0f,
    val contentScale: Float = 1f,
    val contentAlpha: Float = 1f,
)

@Immutable
data class UnlockHomeFx(
    val contentScale: Float = 1f,
    val contentBlurDp: Float = 0f,
    /** Each real Home element fades in as it travels into its final slot. */
    val contentAlpha: Float = 1f,
    /** Small upward offset at the start, settling to zero (dp). */
    val contentTranslationYDp: Float = 0f,
    val wallpaperScale: Float = 1f,
    /** Opacity of the blurred wallpaper copy laid over the sharp one. */
    val wallpaperBlurAlpha: Float = 0f,
)

object UnlockMotion {
    /** The default speed (30 %) plays the reference 1:1, 100 % plays it twice as fast. */
    fun speedFactor(percent: Int): Float = (1.3f - percent.coerceIn(0, 100) / 100f).coerceIn(0.5f, 1.5f)

    private const val LOCK_MS = 180

    /** Length of the Home half in seconds; the progress value runs 0..1 linearly over it. */
    const val HOME_TOTAL_S = 1.05f

    private const val LOCK_WALLPAPER_ZOOM = 0.12f
    private const val LOCK_CONTENT_SHRINK = 0.08f
    private const val HOME_START_SCALE = 3f
    private const val HOME_BLUR_DP = 14f
    private const val WALLPAPER_SETTLE_S = 0.45f
    private const val WALLPAPER_BLUR_FADE_S = 0.30f
    private const val ALPHA_RAMP_S = 0.06f

    // Zoom duration of an element = ELEMENT_MIN_S below the row at ELEMENT_FULL_Y, growing with the square of how
    // far above that row it sits (fits the measured landings: 0.30 s lowest rows ... 0.90 s top row).
    private const val ELEMENT_MIN_S = 0.15f
    private const val ELEMENT_MAX_S = 0.90f
    private const val ELEMENT_K = 6.5f
    private const val ELEMENT_FULL_Y = 0.43f

    // Dock: damped spring fitted to the recording (first zero crossing 0.165 s, peak 0.25 s, overshoot 1.6 % of the
    // window height): damping ratio 0.485, 14.4 rad/s, starting 9.2 % of the window height below its rest position.
    private const val DOCK_TRAVEL = 0.092f
    private const val DOCK_ZETA = 0.485f
    private const val DOCK_OMEGA = 14.4f

    /** Blur of the lock picture at the end of the lock half and of the wallpaper copy at the start of Home's: equal, so there is no pop. */
    const val WALLPAPER_BLUR_DP = 12f

    private val LockEase = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

    private fun unit(x: Float): Float = x.coerceIn(0f, 1f)

    /** [progress] runs 0..1 over [LOCK_MS]. */
    fun lockFx(progress: Float): UnlockLockFx {
        val p = unit(progress)
        val e = LockEase.transform(p)
        return UnlockLockFx(
            wallpaperScale = 1f + LOCK_WALLPAPER_ZOOM * e,
            wallpaperBlurDp = WALLPAPER_BLUR_DP * e,
            contentScale = 1f - LOCK_CONTENT_SHRINK * e,
            contentAlpha = 1f - unit(p / 0.8f),
        )
    }

    private fun cube(x: Float): Float = x * x * x

    /** Seconds into the Home half for a linear [progress] 0..1. */
    fun homeSeconds(progress: Float): Float = unit(progress) * HOME_TOTAL_S

    /** How long an element whose centre sits at [yNorm] (0 = top of the screen, 1 = bottom) takes to zoom to 1x. */
    fun elementDuration(yNorm: Float): Float {
        val d = (ELEMENT_FULL_Y - yNorm).coerceAtLeast(0f)
        return (ELEMENT_MIN_S + ELEMENT_K * d * d).coerceAtMost(ELEMENT_MAX_S)
    }

    /**
     * One icon or widget. [centerX]/[centerY] is the element's centre in window pixels as laid out at rest,
     * [rootWidth]/[rootHeight] the window. The element is scaled about the screen centre: its own scale plus a
     * translation of (scale - 1) times its offset from that centre.
     */
    fun elementFx(progress: Float, centerX: Float, centerY: Float, rootWidth: Float, rootHeight: Float): UnlockElementFx {
        if (rootWidth <= 0f || rootHeight <= 0f) return UnlockElementFx()
        val sec = homeSeconds(progress)
        val x = unit(sec / elementDuration(centerY / rootHeight))
        val scale = 1f + (HOME_START_SCALE - 1f) * cube(1f - x)
        return UnlockElementFx(
            scale = scale,
            translationX = (scale - 1f) * (centerX - rootWidth / 2f),
            translationY = (scale - 1f) * (centerY - rootHeight / 2f),
            alpha = unit(sec / ALPHA_RAMP_S),
            blurDp = HOME_BLUR_DP * (1f - unit(x / 0.45f)),
        )
    }

    /** The dock rises from below the screen: [DOCK_TRAVEL] of the window height at the start, a damped spring to 0. */
    fun dockOffsetPx(progress: Float, rootHeight: Float): Float {
        val tau = homeSeconds(progress)
        val z = DOCK_ZETA
        val root = sqrt(1f - z * z)
        val wd = DOCK_OMEGA * root
        val decay = exp(-z * DOCK_OMEGA * tau)
        val x = decay * (cos(wd * tau) + (z / root) * sin(wd * tau))
        return DOCK_TRAVEL * rootHeight * x
    }

    /**
     * Whole-screen values for the wallpaper copy and the settings preview. [t] is the linear Home progress 0..1.
     * [UnlockHomeFx.contentScale] is the zoom of an element in the middle of the screen.
     */
    fun homeFx(t: Float): UnlockHomeFx {
        val sec = homeSeconds(t)
        val x = unit(sec / elementDuration(0.5f))
        val w = unit(sec / WALLPAPER_SETTLE_S)
        return UnlockHomeFx(
            contentScale = 1f + (HOME_START_SCALE - 1f) * cube(1f - x),
            contentBlurDp = HOME_BLUR_DP * (1f - unit(x / 0.45f)),
            contentAlpha = unit(sec / ALPHA_RAMP_S),
            contentTranslationYDp = 0f,
            wallpaperScale = 1f + LOCK_WALLPAPER_ZOOM * (1f - w) * (1f - w),
            wallpaperBlurAlpha = 1f - unit(sec / WALLPAPER_BLUR_FADE_S),
        )
    }

    /** Plays the lock half on [progress]; 0 -> 1. */
    suspend fun playLock(progress: Animatable<Float, AnimationVector1D>, speedPercent: Int) {
        val ms = (LOCK_MS * speedFactor(speedPercent)).roundToInt().coerceAtLeast(1)
        progress.snapTo(0f)
        progress.animateTo(1f, tween(ms, easing = LockEase))
    }

    /** Plays the Home half on [progress]: a LINEAR 0 -> 1 over [HOME_TOTAL_S]; each element shapes its own motion from it. */
    suspend fun playHome(progress: Animatable<Float, AnimationVector1D>, speedPercent: Int) {
        val ms = (HOME_TOTAL_S * 1000f * speedFactor(speedPercent)).roundToInt().coerceAtLeast(1)
        progress.snapTo(0f)
        progress.animateTo(1f, tween(ms, easing = LinearEasing))
    }
}
