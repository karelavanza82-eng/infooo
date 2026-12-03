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
 * Hoisly iOS Spring Unlock — bounce edition.
 *
 * Animation measured against the reference video:
 *  - Lock half  : wallpaper zooms in & softens, content shrinks & fades (~180 ms).
 *  - Home half  : icons + widgets start large & blurred, spring-zoom in and OVERSHOOT
 *    visibly (dip to ~0.82x at ~0.55 s, settle at 1.0 by ~1.1 s).
 *    Overshoot = damping 0.52 (≈18 % bounce), stiffness 55 — heavier spring for a bigger
 *    visible bounce matching the reference video.
 *
 * Row-stagger cascade: each row starts its own spring a bit later so the animation
 * ripples down the screen. Widgets in the same row share the same delay as icons.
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

    // ── Home spring: bigger bounce to match the reference video ─────────────────
    // damping 0.52 → ~18 % overshoot (visible dip below 1x, then settle)
    // stiffness 55  → slower, heavier spring so the bounce is easy to see
    private const val HOME_DAMPING_RATIO = 0.52f
    private const val HOME_STIFFNESS = 55f
    private const val HOME_VISIBILITY_THRESHOLD = 0.001f

    private const val LOCK_WALLPAPER_ZOOM = 0.12f
    private const val LOCK_CONTENT_SHRINK = 0.08f
    private const val HOME_START_SCALE = 3f
    private const val HOME_BLUR_DP = 14f
    /** Blur of the lock picture at the end of the lock half and the wallpaper copy at Home start. */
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
     * [t] is the spring progress: 0 at start, 1 at rest, >1 while overshooting.
     * Content scale follows [t] unclamped — that IS the dip below 1x (the bounce).
     * Blur and wallpaper are clamped so they never overshoot visually.
     *
     * [delay] staggers rows: a delayed item is still mid-spring while the top row
     * has already settled, giving a ripple-down cascade.
     */
    fun homeFx(t: Float, delay: Float = 0f): UnlockHomeFx {
        val local = if (delay <= 0f) t else {
            val span = (1f - delay).coerceAtLeast(HOME_MIN_STAGGER_SPAN)
            ((t - delay) / span).coerceAtLeast(0f)
        }
        return UnlockHomeFx(
            // unclamped → will go below 1 during overshoot → visible bounce
            contentScale = HOME_START_SCALE + (1f - HOME_START_SCALE) * local,
            contentBlurDp = HOME_BLUR_DP * (1f - unit(local / 0.45f)),
            wallpaperScale = 1f + LOCK_WALLPAPER_ZOOM * (1f - unit(local)),
            wallpaperBlurAlpha = 1f - unit(local / 0.55f),
        )
    }

    // ── Stagger constants ───────────────────────────────────────────────────────
    private const val HOME_ROW_STAGGER = 0.16f
    private const val HOME_MAX_STAGGER = 0.6f
    private const val HOME_MIN_STAGGER_SPAN = 0.4f

    /**
     * How many spring-progress units [row] (0 = top, dock = last) starts late.
     * Icons AND widgets in the same row share the same delay.
     */
    fun rowDelay(row: Int): Float = (row.coerceAtLeast(0) * HOME_ROW_STAGGER).coerceAtMost(HOME_MAX_STAGGER)

    /** Plays the lock half on [progress]; 0 → 1. */
    suspend fun playLock(progress: Animatable<Float, AnimationVector1D>, speedPercent: Int) {
        val ms = (LOCK_MS * speedFactor(speedPercent)).roundToInt().coerceAtLeast(1)
        progress.snapTo(0f)
        progress.animateTo(1f, tween(ms, easing = LockEase))
    }

    /**
     * Plays the Home half: a spring from 0 to 1 that overshoots visibly.
     * Stiffness is divided by f² so the same shape plays at the right pace
     * regardless of the user's chosen speed.
     */
    suspend fun playHome(progress: Animatable<Float, AnimationVector1D>, speedPercent: Int) {
        val f = speedFactor(speedPercent)
        val spec: SpringSpec<Float> = spring(HOME_DAMPING_RATIO, HOME_STIFFNESS / (f * f), HOME_VISIBILITY_THRESHOLD)
        progress.snapTo(0f)
        progress.animateTo(1f, spec)
    }
}
