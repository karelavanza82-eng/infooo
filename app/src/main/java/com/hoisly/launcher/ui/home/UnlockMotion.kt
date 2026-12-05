package com.hoisly.launcher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt
import kotlin.math.abs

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
    /**
     * [delay] replays the very same curve on a window that starts late and is squeezed to still land on
     * t = 1 together with the undelayed icons - so a delayed icon is visibly still mid-spring while an
     * undelayed one has already settled, instead of every icon moving as one block. 0 (the default) is the
     * original, single-block motion.
     */
    fun homeFx(t: Float, delay: Float = 0f): UnlockHomeFx {
        val local = if (delay <= 0f) t else {
            val span = (1f - delay).coerceAtLeast(HOME_MIN_STAGGER_SPAN)
            ((t - delay) / span).coerceAtLeast(0f)
        }
        return UnlockHomeFx(
            contentScale = HOME_START_SCALE + (1f - HOME_START_SCALE) * local,
            contentBlurDp = HOME_BLUR_DP * (1f - unit(local / 0.45f)),
            contentAlpha = unit(local / 0.12f),
            contentTranslationYDp = -30f * (1f - unit(local)),
            wallpaperScale = 1f + LOCK_WALLPAPER_ZOOM * (1f - unit(local)),
            wallpaperBlurAlpha = 1f - unit(local / 0.55f),
        )
    }

    private const val HOME_ROW_STAGGER = 0.16f
    private const val HOME_MAX_STAGGER = 0.6f
    private const val HOME_MIN_STAGGER_SPAN = 0.4f

    /**
     * How much later [row] (0 = top row; the dock passes the grid's row count to land last) starts its own
     * [homeFx], as a fraction of the spring's travel - this is what turns the single uniform zoom into a
     * cascade, row by row, down the screen.
     */
    fun rowDelay(row: Int): Float = (row.coerceAtLeast(0) * HOME_ROW_STAGGER).coerceAtMost(HOME_MAX_STAGGER)

    /**
     * Home icons enter from the centre outwards: central column/row first, then the
     * neighbouring ring, with the outermost icons last. The delay is normalized to the grid.
     */
    fun centerOutDelay(row: Int, column: Int, rows: Int, columns: Int): Float {
        val centerRow = (rows - 1) / 2f
        val centerColumn = (columns - 1) / 2f
        val distance = abs(row - centerRow) + abs(column - centerColumn)
        val maxDistance = abs(centerRow) + abs(centerColumn)
        return if (maxDistance <= 0f) 0f else (distance / maxDistance * HOME_MAX_STAGGER).coerceIn(0f, HOME_MAX_STAGGER)
    }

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
