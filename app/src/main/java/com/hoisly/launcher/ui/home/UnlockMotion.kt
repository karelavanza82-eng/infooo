package com.hoisly.launcher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

/**
 * Hoisly iOS Spring Unlock, the only unlock animation. Constants were measured frame by frame from the
 * reference recording (30 fps):
 *
 * - Lock half: the lock picture zooms in a little and softens while its clock and controls shrink and fade
 *   (about 180 ms).
 * - Home half: the icons start about 3x too big and slightly blurred, zoom in quickly, dip to about 0.85x
 *   (about 0.5 s in) and settle at 1.0x by about 0.9 s. That curve is a spring with a damping ratio of 0.63
 *   (an 8 % overshoot of the travel) and a stiffness of 65, so Home is driven by one spring progress value
 *   [UnlockHomeFx] reads, not by a tween with hand-made bounce.
 *
 * The animation has two halves because the lock screen and Home are two Activities: [lockFx] runs on the lock
 * screen, [homeFx] on Home right after (see UnlockHandoff). The settings preview plays the very same
 * functions, so preview and real unlock always match.
 */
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
    val wallpaperScale: Float = 1f,
    /** Opacity of the blurred wallpaper copy laid over the sharp one. */
    val wallpaperBlurAlpha: Float = 0f,
)

object UnlockMotion {
    /** The default speed (30 %) plays the reference 1:1, 100 % plays it twice as fast. */
    fun speedFactor(percent: Int): Float = (1.3f - percent.coerceIn(0, 100) / 100f).coerceIn(0.5f, 1.5f)

    private const val LOCK_MS = 180
    private const val HOME_DAMPING_RATIO = 0.63f
    private const val HOME_STIFFNESS = 65f
    /** The spring is done when it is this close to its target; it then lands exactly on 1. */
    private const val HOME_VISIBILITY_THRESHOLD = 0.001f

    private const val LOCK_WALLPAPER_ZOOM = 0.12f
    private const val LOCK_CONTENT_SHRINK = 0.08f
    private const val HOME_START_SCALE = 3f
    private const val HOME_BLUR_DP = 14f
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

    /**
     * [t] is the spring progress: 0 at the start, 1 at rest, and above 1 while it overshoots. Content scale
     * follows [t] unclamped (that is the dip below 1x); blur and wallpaper are clamped so they never overshoot.
     */
    fun homeFx(t: Float): UnlockHomeFx = UnlockHomeFx(
        contentScale = HOME_START_SCALE + (1f - HOME_START_SCALE) * t,
        contentBlurDp = HOME_BLUR_DP * (1f - unit(t / 0.45f)),
        wallpaperScale = 1f + LOCK_WALLPAPER_ZOOM * (1f - unit(t)),
        wallpaperBlurAlpha = 1f - unit(t / 0.55f),
    )

    /** Plays the lock half on [progress]; 0 -> 1. */
    suspend fun playLock(progress: Animatable<Float, AnimationVector1D>, speedPercent: Int) {
        val ms = (LOCK_MS * speedFactor(speedPercent)).roundToInt().coerceAtLeast(1)
        progress.snapTo(0f)
        progress.animateTo(1f, tween(ms, easing = LockEase))
    }

    /** Plays the Home half on [progress]: a spring from 0 to 1 that overshoots on the way. */
    suspend fun playHome(progress: Animatable<Float, AnimationVector1D>, speedPercent: Int) {
        val f = speedFactor(speedPercent)
        // Stiffness scales with 1 / time^2, so the same shape plays faster or slower.
        val spec: SpringSpec<Float> = spring(HOME_DAMPING_RATIO, HOME_STIFFNESS / (f * f), HOME_VISIBILITY_THRESHOLD)
        progress.snapTo(0f)
        progress.animateTo(1f, spec)
    }
}
