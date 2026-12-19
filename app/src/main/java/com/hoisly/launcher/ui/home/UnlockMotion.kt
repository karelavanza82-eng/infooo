package com.hoisly.launcher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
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
 *   do not take the same time: the further DOWN an element sits, the shorter its zoom. Lower rows land first,
 *   the top row lands last, so the cascade runs from the bottom up and the top icons are "behind".
 *   The shrink is an under-damped SPRING, not an ease: every element passes 1x, dips a few percent below it
 *   (it "bounces" like on iOS) and then settles, see [zoomAt] (measured keyframes).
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
    /** Opacity of the softened wallpaper copy laid over the sharp lock picture (1 = fully soft, same as Home's first frame). */
    val wallpaperSoftAlpha: Float = 0f,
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
    /** Opacity of the opaque sharp wallpaper copy under the soft one (it hands over to the real wallpaper at the very end). */
    val wallpaperSharpAlpha: Float = 1f,
)

object UnlockMotion {
    /** The default speed (30 %) plays the reference 1:1, 100 % plays it twice as fast. */
    fun speedFactor(percent: Int): Float = (1.3f - percent.coerceIn(0, 100) / 100f).coerceIn(0.5f, 1.5f)

    /**
     * Duration factor of the spring sliders (unlock after PIN, Notification Center). Their own scale, separate from
     * [speedFactor]: the default 20 % plays like 0 % of the app animation speed (1.3x as long), anything LOWER is
     * slower still (down to 2x as long at 0 %), anything higher is faster (0.5x at 100 %).
     */
    fun springFactor(percent: Int): Float {
        val p = percent.coerceIn(0, 100)
        val d = SPRING_DEFAULT_PERCENT
        return if (p <= d) SPRING_BASE_FACTOR + (d - p) / d.toFloat() * (SPRING_SLOWEST_FACTOR - SPRING_BASE_FACTOR)
        else SPRING_BASE_FACTOR - (p - d) / (100f - d) * (SPRING_BASE_FACTOR - SPRING_FASTEST_FACTOR)
    }

    private const val SPRING_DEFAULT_PERCENT = 20
    private const val SPRING_BASE_FACTOR = 1.3f
    private const val SPRING_SLOWEST_FACTOR = 2.0f
    private const val SPRING_FASTEST_FACTOR = 0.5f

    private const val LOCK_MS = 120

    /** Length of the Home half in seconds; the progress value runs 0..1 linearly over it. */
    const val HOME_TOTAL_S = 0.92f

    private const val LOCK_WALLPAPER_ZOOM = 0.12f
    private const val LOCK_CONTENT_SHRINK = 0.08f
    private const val HOME_BLUR_DP = 9f
    private const val WALLPAPER_SETTLE_S = 0.45f
    private const val WALLPAPER_BLUR_FADE_S = 0.22f
    private const val ALPHA_RAMP_S = 0.05f

    // Every element has its own start time (the reference shows no robotic "all at once"). Icons and widgets keep the
    // measured landing order (lower rows land first) but start in a ripple from the screen centre; widgets start a
    // little after the icons next to them; the dock starts slightly after the first icons, its glass fades in on its
    // own and its icons enter one after another.
    private const val WIDGET_DELAY_S = 0.012f
    private const val DOCK_START_S = 0.03f
    private const val DOCK_GLASS_FADE_S = 0.20f
    private const val DOCK_ICON_STAGGER_S = 0.03f
    private const val DOCK_ICON_S = 0.38f
    private const val DOCK_ICON_RISE_DP = 10f

    // Dock: damped spring fitted to the recording (first zero crossing 0.165 s, peak 0.25 s, overshoot 1.6 % of the
    // window height): damping ratio 0.485, 14.4 rad/s, starting 9.2 % of the window height below its rest position.
    private const val DOCK_TRAVEL = 0.092f
    private const val DOCK_ZETA = 0.42f
    private const val DOCK_OMEGA = 14.4f

    /** Blur of the lock picture at the end of the lock half and of the wallpaper copy at the start of Home's: equal, so there is no pop. */
    const val WALLPAPER_BLUR_DP = 12f

    private val LockEase = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

    private fun unit(x: Float): Float = x.coerceIn(0f, 1f)

    /** Smootherstep: zero speed AND zero acceleration at both ends, so nothing starts or stops with a visible kink. */
    private fun smoother(x: Float): Float { val t = unit(x); return t * t * t * (t * (t * 6f - 15f) + 10f) }

    // The blur used to be rebuilt (a new native RenderEffect) for every icon on every frame, which is a lot of
    // allocation and GPU re-setup while ~30 icons animate. The radius is now snapped to BLUR_STEP_PX and the
    // effects are shared, so each frame only picks an existing one. Runs on the UI thread only (layer blocks).
    private const val BLUR_STEP_PX = 1.5f
    private val blurCache = HashMap<Int, RenderEffect>()

    fun blurEffect(px: Float, decal: Boolean): RenderEffect {
        val step = (px / BLUR_STEP_PX).roundToInt().coerceAtLeast(1)
        val key = step * 2 + if (decal) 1 else 0
        return blurCache.getOrPut(key) {
            val r = step * BLUR_STEP_PX
            BlurEffect(r, r, if (decal) TileMode.Decal else TileMode.Clamp)
        }
    }

    /**
     * True when an element laid out at ([centerX], [centerY]) with the given size is completely outside the window
     * under [fx]. At the start everything is ~3x too big, so the outer icons are off-screen: they need no blur
     * layer at all (nothing of them can be seen), which removes most of the expensive blur work of the first frames.
     */
    fun isOffscreen(fx: UnlockElementFx, centerX: Float, centerY: Float, w: Float, h: Float, rootW: Float, rootH: Float, marginPx: Float): Boolean {
        val hw = w * fx.scale / 2f + marginPx
        val hh = h * fx.scale / 2f + marginPx
        val sx = centerX + fx.translationX
        val sy = centerY + fx.translationY
        return sx + hw < 0f || sx - hw > rootW || sy + hh < 0f || sy - hh > rootH
    }

    /** [progress] runs 0..1 over [LOCK_MS]. */
    fun lockFx(progress: Float): UnlockLockFx {
        val p = unit(progress)
        val e = LockEase.transform(p)
        return UnlockLockFx(
            wallpaperScale = 1f + LOCK_WALLPAPER_ZOOM * e,
            wallpaperBlurDp = WALLPAPER_BLUR_DP * e,
            contentScale = 1f - LOCK_CONTENT_SHRINK * e,
            contentAlpha = 1f - smoother(p / 0.8f),
            wallpaperSoftAlpha = e,
        )
    }

    // Zoom of an icon/widget, measured frame by frame (30 fps) on the reference video by matching every frame to the
    // settled Home screen (scale about the screen centre). It is NOT a symmetric textbook spring: the zoom falls
    // very fast (about 4x -> 1.6x in one frame, 1x after ~0.1 s), then DIPS well below 1x (~0.86x) and creeps
    // back slowly (a long soft tail), and the top row dips later and lands last. One curve per screen height:
    // top row (y ~ 0.16), middle (y ~ 0.39) and lower rows (y ~ 0.77); in between they are blended.
    private const val KEY_DT = 1f / 30f
    // The last keyframes decay slowly to 1 (0.99 -> 0.997 -> 1.0) instead of stopping at 1.0 in full motion: with the slowest
    // icons (top row, outer columns, stretched ~1.9x) the old ending made them stop dead ("tek"); now they ease in.
    private val ROW_MID = floatArrayOf(3.9f, 1.60f, 1.16f, 0.98f, 0.90f, 0.87f, 0.88f, 0.90f, 0.93f, 0.955f, 0.975f, 0.990f, 0.997f, 1.0f, 1f, 1f)

    // Every one of the 24 icons of the reference was tracked on its own (its scale in each frame, fitted to ROW_MID by a
    // start delay d and a time factor k: k > 1 plays the curve slower). The grid is symmetric left/right, but the rows
    // are NOT alike, and the outer columns (1 and 4) differ from the inner ones (2 and 3) differently in every row:
    //   row 1 (top)  inner d .012 k 1.82 | outer d .047 k 1.92  -> the very last to land (0.62 s / 0.75 s)
    //   row 2        inner d .020 k 1.04 | outer d .020 k 1.32
    //   row 3        inner d 0    k 1.00 | outer d .045 k 1.35  -> middle columns are the fastest; the outer ones are made CLEARLY visible (about 0.15 s later; the video itself only shows ~0.03 s)
    //   rows 4, 5, 6 (the low rows) all animate exactly like the bottom row: inner d .025 k 1.08 | outer d .035 k 1.30
    // So the outer top icons and the outer bottom icons do NOT move together: the top ones are far slower.
    private val ROW_Y = floatArrayOf(0.0872f, 0.2198f, 0.3537f, 0.4863f, 0.6181f, 0.7521f)
    private val D_IN = floatArrayOf(0.012f, 0.020f, 0.000f, 0.025f, 0.025f, 0.025f)
    private val D_OUT = floatArrayOf(0.047f, 0.020f, 0.045f, 0.035f, 0.035f, 0.035f)
    private val K_IN = floatArrayOf(1.82f, 1.04f, 1.00f, 1.08f, 1.08f, 1.08f)
    private val K_OUT = floatArrayOf(1.92f, 1.32f, 1.35f, 1.30f, 1.30f, 1.30f)

    private fun pick(inner: FloatArray, outer: FloatArray, yNorm: Float, dxNorm: Float): Float {
        // 0 = inner column (|dx| .25), 1 = outer column (|dx| .75)
        val o = ((kotlin.math.abs(dxNorm) - 0.25f) / 0.5f).coerceIn(0f, 1f)
        fun at(i: Int) = inner[i] + (outer[i] - inner[i]) * o
        if (yNorm <= ROW_Y[0]) return at(0)
        for (i in 1 until ROW_Y.size) {
            if (yNorm <= ROW_Y[i]) {
                val t = (yNorm - ROW_Y[i - 1]) / (ROW_Y[i] - ROW_Y[i - 1])
                return at(i - 1) + (at(i) - at(i - 1)) * t
            }
        }
        return at(ROW_Y.size - 1)
    }

    /** Start delay (s) of an icon at [yNorm] (0 = top .. 1 = bottom) in the column at [dxNorm] (-1..1 from the centre). */
    fun delayFor(yNorm: Float, dxNorm: Float): Float = pick(D_IN, D_OUT, yNorm, dxNorm)

    private fun stretchFor(yNorm: Float, dxNorm: Float): Float = pick(K_IN, K_OUT, yNorm, dxNorm)

    /** Catmull-Rom through the keyframes in log space (a zoom is multiplicative), so the fast first drop stays smooth. */
    private fun sampleRow(row: FloatArray, sec: Float): Float {
        val f = sec / KEY_DT
        if (f <= 0f) return row[0]
        val last = row.size - 1
        if (f >= last) return row[last]
        val i = f.toInt()
        val u = f - i
        fun lg(k: Int) = kotlin.math.ln(row[k.coerceIn(0, last)])
        val p0 = lg(i - 1); val p1 = lg(i); val p2 = lg(i + 1); val p3 = lg(i + 2)
        val u2 = u * u; val u3 = u2 * u
        val v = 0.5f * ((2f * p1) + (-p0 + p2) * u + (2f * p0 - 5f * p1 + 4f * p2 - p3) * u2 + (-p0 + 3f * p1 - 3f * p2 + p3) * u3)
        return exp(v)
    }

    /** Zoom of an element at [yNorm] (0 = top .. 1 = bottom) and [dxNorm] (-1..1 from the centre column) [sec] s after its own start. */
    fun zoomAt(sec: Float, yNorm: Float, dxNorm: Float): Float =
        sampleRow(ROW_MID, sec / stretchFor(yNorm, dxNorm))  // [sec] already has the element's own delay taken off

    /** Seconds into the Home half for a linear [progress] 0..1. */
    fun homeSeconds(progress: Float): Float = unit(progress) * HOME_TOTAL_S

    /**
     * One icon or widget. [centerX]/[centerY] is the element's centre in window pixels as laid out at rest,
     * [rootWidth]/[rootHeight] the window. The element is scaled about the screen centre: its own scale plus a
     * translation of (scale - 1) times its offset from that centre.
     */
    fun elementFx(
        progress: Float,
        centerX: Float,
        centerY: Float,
        rootWidth: Float,
        rootHeight: Float,
        isWidget: Boolean = false,
    ): UnlockElementFx {
        if (rootWidth <= 0f || rootHeight <= 0f) return UnlockElementFx()
        // Own start time: icons at the sides of the screen start a little later than the ones in the middle columns
        // (measured: about one frame at the outer columns), widgets a little later again.
        val dx = (centerX - rootWidth / 2f) / (rootWidth / 2f)
        val delay = delayFor(centerY / rootHeight, dx) + if (isWidget) WIDGET_DELAY_S else 0f
        val sec = (homeSeconds(progress) - delay).coerceAtLeast(0f)
        val scale = zoomAt(sec, centerY / rootHeight, dx)
        return UnlockElementFx(
            scale = scale,
            translationX = (scale - 1f) * (centerX - rootWidth / 2f),
            translationY = (scale - 1f) * (centerY - rootHeight / 2f),
            alpha = smoother(sec / ALPHA_RAMP_S),
            blurDp = HOME_BLUR_DP * smoother((scale - 1f) / 1.8f),
        )
    }

    /** The dock rises from below the screen: [DOCK_TRAVEL] of the window height at the start, a damped spring to 0. */
    fun dockOffsetPx(progress: Float, rootHeight: Float): Float {
        val tau = (homeSeconds(progress) - DOCK_START_S).coerceAtLeast(0f)
        val z = DOCK_ZETA
        val root = sqrt(1f - z * z)
        val wd = DOCK_OMEGA * root
        val decay = exp(-z * DOCK_OMEGA * tau)
        val x = decay * (cos(wd * tau) + (z / root) * sin(wd * tau))
        return DOCK_TRAVEL * rootHeight * x
    }

    /** The dock's glass fades in on its own (smoothly), separately from its icons. */
    fun dockGlassAlpha(progress: Float): Float {
        val t = unit((homeSeconds(progress) - DOCK_START_S) / DOCK_GLASS_FADE_S)
        return t * t * (3f - 2f * t)
    }

    /** Dock icon [index]: it enters after the icon before it, scaling up a little, fading in and rising slightly. */
    fun dockIconFx(progress: Float, index: Int, density: Float): UnlockElementFx {
        val sec = homeSeconds(progress) - DOCK_START_S - index * DOCK_ICON_STAGGER_S
        val t = unit(sec / DOCK_ICON_S)
        val inv = 1f - t
        val e = 1f - inv * inv * inv // cubic ease-out: natural deceleration
        return UnlockElementFx(
            scale = 0.82f + 0.18f * e,
            translationY = (1f - e) * DOCK_ICON_RISE_DP * density,
            alpha = unit(t / 0.5f),
        )
    }

    /**
     * Whole-screen values for the wallpaper copy and the settings preview. [t] is the linear Home progress 0..1.
     * [UnlockHomeFx.contentScale] is the zoom of an element in the middle of the screen.
     */
    fun homeFx(t: Float): UnlockHomeFx {
        val sec = homeSeconds(t)
        val w = unit(sec / WALLPAPER_SETTLE_S)
        val zoom = zoomAt(sec, 0.45f, 0f)
        return UnlockHomeFx(
            contentScale = zoom,
            contentBlurDp = HOME_BLUR_DP * smoother((zoom - 1f) / 1.8f),
            contentAlpha = smoother(sec / ALPHA_RAMP_S),
            contentTranslationYDp = 0f,
            wallpaperScale = 1f + LOCK_WALLPAPER_ZOOM * (1f - smoother(w)),
            wallpaperBlurAlpha = 1f - smoother(sec / WALLPAPER_BLUR_FADE_S),
            // Opaque sharp copy hands over to the real (system) wallpaper only once the scale has settled.
            wallpaperSharpAlpha = 1f - smoother((w - 0.75f) / 0.25f),
        )
    }

    /** Plays the lock half on [progress]; 0 -> 1. */
    suspend fun playLock(progress: Animatable<Float, AnimationVector1D>, springPercent: Int) {
        val ms = (LOCK_MS * springFactor(springPercent) / SPRING_BASE_FACTOR).roundToInt().coerceAtLeast(1)
        progress.snapTo(0f)
        progress.animateTo(1f, tween(ms, easing = LockEase))
    }

    /** Plays the Home half on [progress]: a LINEAR 0 -> 1 over [HOME_TOTAL_S]; each element shapes its own motion from it. */
    suspend fun playHome(progress: Animatable<Float, AnimationVector1D>, springPercent: Int) {
        val totalNs = HOME_TOTAL_S * 1_000_000_000f * springFactor(springPercent) / SPRING_BASE_FACTOR
        progress.snapTo(0f)
        // Own clock instead of tween(): a tween follows wall time, so when the first frames are slow (Home was
        // just resumed, layers and blur are created) the animation JUMPS ahead and the start looks stuck, then
        // sudden. Here each frame advances the animation by at most MAX_FRAME_NS, so a slow frame is a short
        // hold and the motion continues from where it was. The very first frame only draws the start state.
        var elapsed = 0f
        var last = -1L
        while (elapsed < totalNs) {
            val now = withFrameNanos { it }
            if (last >= 0L) elapsed += (now - last).coerceIn(0L, MAX_FRAME_NS).toFloat()
            last = now
            progress.snapTo((elapsed / totalNs).coerceIn(0f, 1f))
        }
        progress.snapTo(1f)
    }

    /** Longest time one frame may advance the Home half (about two 60 Hz frames). */
    private const val MAX_FRAME_NS = 34_000_000L
}
