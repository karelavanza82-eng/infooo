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
import com.hoisly.launcher.ui.icon.UnlockBadgeGate
import com.hoisly.launcher.ui.theme.CurveEasing
import com.hoisly.launcher.ui.theme.MotionCurves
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
 *   v125: curve, start delays and stretch were re-fitted to the 60 fps reference (see ROW_MID); the first visible frame
 *   is opaque and shows the two/four icons next to the centre big and blurred, like the reference.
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

    private val LOCK_MS: Int get() = MotionCurves.prop("unlock_lock.exit").effDurMs

    /** Length of the Home half in seconds; the progress value runs 0..1 linearly over it. */
    val HOME_TOTAL_S: Float get() = MotionCurves.value("unlock_home.total")

    private val LOCK_CONTENT_SHRINK: Float get() = MotionCurves.value("unlock_lock.shrink")
    private val HOME_BLUR_DP: Float get() = MotionCurves.value("unlock_home.blur")

    // Every element has its own start time (the reference shows no robotic "all at once"). Icons and widgets keep the
    // measured landing order (lower rows land first) but start in a ripple from the screen centre; widgets start a
    // little after the icons next to them; the dock starts slightly after the first icons, its glass fades in on its
    // own and its icons enter one after another.
    private const val WIDGET_DELAY_S = 0.012f
    private val DOCK_START_S: Float get() = MotionCurves.value("unlock_dock.delay")
    private val DOCK_GLASS_FADE_S: Float get() = MotionCurves.value("unlock_dock.glass_fade")
    private val DOCK_ICON_STAGGER_S: Float get() = MotionCurves.value("unlock_dock_icons.stagger")
    private val DOCK_ICON_S: Float get() = MotionCurves.prop("unlock_dock_icons.enter").effDurMs / 1000f
    private val DOCK_ICON_RISE_DP: Float get() = MotionCurves.value("unlock_dock_icons.rise_dp")
    private val DOCK_ICON_SCALE_FROM: Float get() = MotionCurves.value("unlock_dock_icons.scale_from")

    // Dock: damped spring fitted to the recording (first zero crossing 0.165 s, peak 0.25 s, overshoot 1.6 % of the
    // window height): damping ratio 0.485, 14.4 rad/s, starting 9.2 % of the window height below its rest position.
    private val DOCK_TRAVEL: Float get() = MotionCurves.value("unlock_dock.travel")
    private const val DOCK_ZETA = 0.42f
    private const val DOCK_OMEGA = 14.4f

    private val LockEase = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

    private fun unit(x: Float): Float = x.coerceIn(0f, 1f)

    /** Smootherstep: zero speed AND zero acceleration at both ends, so nothing starts or stops with a visible kink. */
    private fun smoother(x: Float): Float { val t = unit(x); return t * t * t * (t * (t * 6f - 15f) + 10f) }

    // The blur used to be rebuilt (a new native RenderEffect) for every icon on every frame, which is a lot of
    // allocation and GPU re-setup while ~30 icons animate. The radius is now snapped to BLUR_STEP_PX and the
    // effects are shared, so each frame only picks an existing one. Runs on the UI thread only (layer blocks).
    // 1 px steps (was 1.5): a coarse step made the blur radius visibly "tick" while an icon shrinks.
    private const val BLUR_STEP_PX = 1f
    private const val BLUR_PREWARM_STEPS = 40
    private val blurCache = HashMap<Int, RenderEffect>()

    /**
     * Builds every blur effect the unlock can ask for BEFORE the animation starts, so the first frames (the heaviest ones)
     * only look effects up instead of creating them. Cheap (80 small objects); call it from the UI thread when Home starts.
     */
    fun prewarmBlur() {
        for (step in 1..BLUR_PREWARM_STEPS) {
            blurEffect(step * BLUR_STEP_PX, decal = true)
            blurEffect(step * BLUR_STEP_PX, decal = false)
        }
    }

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
        val lockPm = MotionCurves.prop("unlock_lock.exit")
        val e = if (MotionCurves.isCustom("unlock_lock.exit")) lockPm.curve.at(p) else LockEase.transform(p)
        return UnlockLockFx(
            contentScale = 1f - LOCK_CONTENT_SHRINK * e,
            contentAlpha = 1f - smoother(p / 0.8f),
        )
    }

    // Zoom of an icon/widget, re-measured on the 60 fps reference (v125): every icon was tracked frame by frame with
    // multi-scale template matching against the settled Home screen (all of them scale about the CENTRE of the screen,
    // measured centre = 0.50 / 0.505 of the window). One shared curve, then each icon plays it with its own start delay
    // and time stretch (see the tables below). Compared with the v124 table the measured curve:
    //  - starts from ~3.6x (the first visible frame shows only the two or four icons next to the centre, big and blurred),
    //  - falls faster at the start (1.55x one reference frame later, 1x after ~0.10 s for the middle icons),
    //  - dips a little deeper (0.83x instead of 0.87x), stays there for ~0.07 s and then creeps back slowly.
    // The keyframes are 1/30 s apart (the reference is a 30 fps recording). They are sampled with a Catmull-Rom spline in
    // log space (C1 continuous, no kinks). Two bounces, like a very soft body dropped from above: 1st it hits (dips to 0.83x),
    // 2nd it springs back a little PAST 1x (about +2 %, the reference shows +1..3 %) and then settles with a decaying slope.
    // Because every element plays the same curve with its own delay/stretch, BOTH bounces start in the middle and travel
    // outwards: the middle icons make their 2nd bounce first, the outer and top ones follow.
    // Fit error against the tracked icons: 0.026 (log scale) = about 2.6 %, the v124 table was at 9.8 %.
    private const val KEY_DT = 1f / 30f
    private val ROW_MID = floatArrayOf(3.6f, 2.0f, 1.285f, 0.994f, 0.881f, 0.830f, 0.826f, 0.842f, 0.877f, 0.912f, 0.947f, 0.976f, 0.997f, 1.012f, 1.020f, 1.016f, 1.009f, 1.003f, 1.0f, 1f, 1f)

    // Per-icon start delay d (s) and time factor k (k > 1 plays the curve slower), fitted per screen row to the tracked icons.
    // Every start delay includes a 0.025 s start hold: the first visible frame keeps the 3.6x start state for about two refreshes, like
    // the reference, so the "two icons in the middle" frame is really on screen (it used to be skipped or only faintly visible).
    // What the measurement shows (the grid is symmetric left/right):
    //   - the middle rows (3 and 4) start together, inner and outer columns alike (outer delay <= 0.01 s);
    //   - rows 2 and 5/6 follow about one reference frame later, the outer columns a little slower (k 1.24 / 1.37);
    //   - the TOP row is the last to land: ~0.07-0.115 s after the middle and 1.4x slower.
    // The old table made rows 4-6 jump (d .035 on the outer columns of row 4 only); the new one changes steadily from row to row.
    // v128 (re-measured on the slow-motion frames of the reference, template matching of every icon, 6 rows x 4 columns):
    //   - the three middle rows (rows 3, 4, 5 of the 6) of the middle columns 2 and 3 move TOGETHER (same scale on every frame:
    //     1.8x / 1.7x, then 1.3x / 1.2x, then 1.1x / 1.0x): delay 0 for all three;
    //   - the row above (2) and the row below (6) reach those same values exactly ONE reference frame later (1/30 s);
    //   - the very top row (the widgets) is the last, about three frames later;
    //   - the outer columns 1 and 4 trail the middle ones by about a third of a frame.
    private val ROW_Y = floatArrayOf(0.0872f, 0.2198f, 0.3537f, 0.4863f, 0.6181f, 0.7521f)
    private val D_IN = floatArrayOf(0.100f, 0.025f, 0.000f, 0.000f, 0.000f, 0.025f)
    private val D_OUT = floatArrayOf(0.125f, 0.040f, 0.010f, 0.010f, 0.010f, 0.040f)
    private val K_IN = floatArrayOf(1.40f, 1.04f, 0.93f, 0.90f, 1.11f, 1.11f)
    private val K_OUT = floatArrayOf(1.37f, 1.24f, 1.09f, 1.20f, 1.37f, 1.37f)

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

    /**
     * v127: how big the very first frame is. The measured curve starts at 3.6x (an icon is about a third of the screen
     * wide), but the effect people want is "the whole screen is ONE app, then it shrinks into the grid": the first frames
     * must be completely full-screen. START_SCALE is that first-frame zoom. Only the first keyframe interval is lifted
     * (see [sampleRow]): from the second keyframe (2.0x) on, the curve, the dips, the bounces and the timing are exactly
     * the measured ones, so the spring itself feels the same as before.
     */
    private val START_SCALE: Float get() = MotionCurves.value("unlock_home.start_scale")

    /**
     * v128: smooth start instead of a hold. The big first frame used to be held and then dropped, which felt like a stutter.
     * Now each element's own clock starts at speed 0 and speeds up linearly to normal speed over [START_EASE_S] (so the zoom
     * leaves its big start state gently, with no jump in speed), then runs at the measured speed. Everything starts
     * [START_EASE_S] / 2 later in total; the measured curve itself is unchanged.
     */
    private val START_EASE_S: Float get() = MotionCurves.value("unlock_home.start_ease")

    private fun easeStart(x: Float): Float = when {
        x <= 0f -> 0f
        x < START_EASE_S -> x * x / (2f * START_EASE_S)
        else -> x - START_EASE_S / 2f
    }

    /** Badges stay hidden while icons are big and fade in as they settle (0 -> 1). */
    private const val BADGE_FADE_START_S = 0.36f
    private const val BADGE_FADE_S = 0.30f
    fun badgeGate(progress: Float): Float = smoother((homeSeconds(progress) - BADGE_FADE_START_S) / BADGE_FADE_S)

    /**
     * v128: the reference icons are SHARP while they are big, and a blurred icon costs an offscreen GPU pass per icon in the
     * heaviest frames of the whole unlock (that was the hitch right after the PIN). So the icon blur is off: 0 = no
     * renderEffect layer at all (HomeIcon only creates one when blurDp > 0.5).
     */
    private fun startBlurFactor(@Suppress("UNUSED_PARAMETER") scale: Float): Float = 0f
    private const val START_FALL_POWER = 1.5f  // > 1: the extra zoom has zero slope where it joins the measured curve

    /** Catmull-Rom through the keyframes in log space (a zoom is multiplicative), so the fast first drop stays smooth. */
    private fun sampleRow(row: FloatArray, sec: Float): Float {
        val f = sec / KEY_DT
        if (f <= 0f) return maxOf(row[0], START_SCALE)
        val last = row.size - 1
        if (f >= last) return row[last]
        if (f < 1f) {
            // First interval: the measured value, multiplied by an extra zoom that is START_SCALE / row[0] at f = 0 and
            // eases to exactly 1 (with zero slope) at f = 1, so the join with the untouched rest of the curve is C1.
            val boost = kotlin.math.ln(maxOf(row[0], START_SCALE) / row[0]) * Math.pow((1f - f).toDouble(), START_FALL_POWER.toDouble()).toFloat()
            return sampleRowMeasured(row, sec) * exp(boost)
        }
        return sampleRowMeasured(row, sec)
    }

    private fun sampleRowMeasured(row: FloatArray, sec: Float): Float {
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
        val sec = easeStart(homeSeconds(progress) - delay)
        val scale = zoomAt(sec, centerY / rootHeight, dx)
        return UnlockElementFx(
            scale = scale,
            translationX = (scale - 1f) * (centerX - rootWidth / 2f),
            translationY = (scale - 1f) * (centerY - rootHeight / 2f),
            // Opaque from the first visible frame (progress > 0). The reference shows the two or four big blurred icons in
            // the middle at full opacity; the old 50 ms fade made that frame faint or let it be skipped. Progress 0 itself
            // stays invisible: that is the hand-off state while the translucent lock screen is still on top.
            alpha = if (progress > 0f) 1f else 0f,
            blurDp = HOME_BLUR_DP * smoother((scale - 1f) / 1.8f) * startBlurFactor(scale),
        )
    }

    /** The dock rises from below the screen: [DOCK_TRAVEL] of the window height at the start, a damped spring to 0. */
    fun dockOffsetPx(progress: Float, rootHeight: Float): Float {
        val tau = (homeSeconds(progress) - DOCK_START_S).coerceAtLeast(0f)
        if (MotionCurves.isCustom("unlock_dock.rise")) {
            val k = MotionCurves.prop("unlock_dock.rise").valueAtMs(tau * 1000f * MotionCurves.speed("unlock_dock"))
            return DOCK_TRAVEL * rootHeight * (1f - k)
        }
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
        val e = if (MotionCurves.isCustom("unlock_dock_icons.enter")) MotionCurves.prop("unlock_dock_icons.enter").curve.at(t)
        else 1f - inv * inv * inv // cubic ease-out: natural deceleration
        return UnlockElementFx(
            scale = DOCK_ICON_SCALE_FROM + (1f - DOCK_ICON_SCALE_FROM) * e,
            translationY = (1f - e) * DOCK_ICON_RISE_DP * density,
            alpha = unit(t / 0.5f),
        )
    }

    /**
     * Whole-screen values for the settings preview. [t] is the linear Home progress 0..1.
     * [UnlockHomeFx.contentScale] is the zoom of an element in the middle of the screen.
     */
    fun homeFx(t: Float): UnlockHomeFx {
        val sec = homeSeconds(t)
        val zoom = zoomAt(easeStart(sec), 0.45f, 0f)
        return UnlockHomeFx(
            contentScale = zoom,
            contentBlurDp = HOME_BLUR_DP * smoother((zoom - 1f) / 1.8f) * startBlurFactor(zoom),
            contentAlpha = if (t > 0f) 1f else 0f,
            contentTranslationYDp = 0f,
        )
    }

    /** Plays the lock half on [progress]; 0 -> 1. */
    suspend fun playLock(progress: Animatable<Float, AnimationVector1D>, springPercent: Int) {
        val ms = (LOCK_MS * springFactor(springPercent) / SPRING_BASE_FACTOR / MotionCurves.speed("unlock_lock")).roundToInt().coerceAtLeast(1)
        val ease: androidx.compose.animation.core.Easing =
            if (MotionCurves.isCustom("unlock_lock.exit")) CurveEasing(MotionCurves.prop("unlock_lock.exit").curve) else LockEase
        progress.snapTo(0f)
        progress.animateTo(1f, tween(ms, easing = ease))
    }

    /** Plays the Home half on [progress]: a LINEAR 0 -> 1 over [HOME_TOTAL_S]; each element shapes its own motion from it. */
    suspend fun playHome(progress: Animatable<Float, AnimationVector1D>, springPercent: Int) {
        val totalNs = HOME_TOTAL_S * 1_000_000_000f * springFactor(springPercent) / SPRING_BASE_FACTOR / MotionCurves.speed("unlock_home")
        progress.snapTo(0f)
        // Own clock instead of tween(): a tween follows wall time, so when the first frames are slow (Home was
        // just resumed, layers and blur are created) the animation JUMPS ahead and the start looks stuck, then
        // sudden. Here each frame advances the animation by at most MAX_FRAME_NS, so a slow frame is a short
        // hold and the motion continues from where it was.
        // The first frame already advances by FIRST_FRAME_NS: progress 0 is the invisible hand-off state, so drawing it
        // as the first frame wasted one whole refresh (16 ms) with only the wallpaper on screen. Now the first frame
        // already shows the big blurred icons in the middle.
        var elapsed = FIRST_FRAME_NS
        var last = -1L
        UnlockBadgeGate.visible = 0f
        try {
            while (elapsed < totalNs) {
                val now = withFrameNanos { it }
                if (last >= 0L) elapsed += (now - last).coerceIn(0L, MAX_FRAME_NS).toFloat()
                last = now
                val p = (elapsed / totalNs).coerceIn(0f, 1f)
                progress.snapTo(p)
                UnlockBadgeGate.visible = badgeGate(p)
            }
            progress.snapTo(1f)
        } finally {
            UnlockBadgeGate.visible = 1f
        }
    }

    /** Longest time one frame may advance the Home half (about four 60 Hz frames). */
    private const val MAX_FRAME_NS = 34_000_000L

    /** Head start of the first frame (1 ms): just enough for progress > 0, so the start state is visible at once. */
    private const val FIRST_FRAME_NS = 1_000_000f
}
