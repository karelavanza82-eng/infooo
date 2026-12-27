package com.hoisly.launcher.statusbar

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.View
import android.animation.TimeInterpolator
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.PathParser
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.performance.PerformanceFx
import com.hoisly.launcher.ui.performance.PerformanceTimeline
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Bar leaving for an island notification: quick start, long soft landing, no overshoot. */
private val SLIDE_OUT = PathInterpolator(0.32f, 0.72f, 0f, 1f)

/** Bar coming back: starts gently once the island has shrunk and glides in. */
private val SLIDE_IN = PathInterpolator(0.25f, 0.8f, 0.25f, 1f)

/**
 * Custom status bar with one consistent compact icon family, live system indicators,
 * a borderless battery glyph, and optional activity marker.
 */
class StatusBarView(context: Context) : View(context) {

    var state: StatusBarState = StatusBarState()
        set(value) {
            if (field == value) return
            val old = field
            field = value
            trackState(old, value)
            invalidate()
        }

    /** When true, a small orange dot appears next to the island glyph (right side, before battery). */
    var showActivityDot: Boolean = false
        set(value) { field = value; invalidate() }

    private var prefs = StatusBarPreferences()

    /**
     * Dynamic Island HOISLY on: it shows the live services itself, the clock stays plain.
     * Off: the clock is boxed in a capsule in the service colour.
     */
    var islandOn: Boolean = true
        set(value) { if (field != value) { field = value; invalidate() } }

    /** True while the Hoisly lock screen is showing: the clock is hidden and a thin silver strip sits under the right icons. */
    var lockMode: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }
    private var lockLiftPx = 0f
    private var lockExit = 0f
    private var rightClusterLeft = 0f
    private var rightClusterRight = 0f
    private val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Lock screen sheet lift (px) and unlock progress (0..1): the strip rides up and fades with the clock. */
    fun setLockLift(lift: Float, exit: Float) {
        if (lift == lockLiftPx && exit == lockExit) return
        lockLiftPx = lift
        lockExit = exit
        if (lockMode) invalidate()
    }

    /** Screen recording reported outside [state] (system / HOISLY recorder). */
    var recordingActive: Boolean = false
        set(value) { if (field != value) { field = value; invalidate() } }

    /** A navigation app is giving directions. */
    var navigationActive: Boolean = false
        set(value) { if (field != value) { field = value; invalidate() } }

    /** Screen x range covered by the island; icons inside it fade out (clock and battery stay). */
    var capsuleSpan: Pair<Int, Int>? = null
        set(value) { if (field != value) { field = value; invalidate() } }

    private val iconShown = HashMap<String, Float>()
    private val screenOrigin = IntArray(2)
    private var fadeStep = 0f
    private var fadeAt = 0L
    private val coveredAt = HashMap<String, Long>()
    private var islandPushL = 0f
    private var islandPushR = 0f

    private inline fun unlessCovered(canvas: Canvas, key: String, left: Float, right: Float, cy: Float, draw: () -> Unit) {
        val span = capsuleSpan
        val x = screenOrigin[0]
        val now = android.os.SystemClock.uptimeMillis()
        // Jarak awal 10dp: ikon sudah hilang sebelum island yang sedang melar menyentuhnya.
        val lead = if (key == "wifi") 0f else 10f * resources.displayMetrics.density
        val hit = span != null && x + right > span.first - lead && x + left < span.second + lead
        if (hit) coveredAt[key] = now
        // Muncul lagi hanya setelah island benar-benar tenang, supaya tidak kedip saat pindah halaman.
        val recent = now - (coveredAt[key] ?: -1000L) < 220L
        if (recent && !hit) postInvalidateOnAnimation()
        val target = if (hit || recent) 0f else 1f
        var shown = iconShown[key] ?: target
        // Hilang seketika (tanpa pudar); hanya muncul kembali yang dibuat halus.
        shown = if (target == 0f) 0f else shown + (target - shown) * fadeStep
        if (abs(target - shown) < 0.02f) shown = target else postInvalidateOnAnimation()
        iconShown[key] = shown
        if (shown <= 0f) return
        if (shown >= 1f) { draw(); return }
        val count = canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), (255 * shown).toInt())
        val scale = 0.6f + 0.4f * shown
        canvas.scale(scale, scale, (left + right) / 2f, cy)
        draw()
        canvas.restoreToCount(count)
    }

    /** 0 = bar visible, 1 = content slid off both sides (a notification pill is showing in the island). */
    private var hideT = 0f
    private var hideAnimator: ValueAnimator? = null

    /** Slides the whole content out to both edges (island notification) and back, fading as it goes. */
    fun setSlidAway(away: Boolean) {
        val target = if (away) 1f else 0f
        if (abs(target - hideT) < 0.001f && hideAnimator == null) return
        hideAnimator?.cancel()
        if (!isAttachedToWindow) { hideT = target; applyBarTransform(); invalidate(); return }
        hideAnimator = ValueAnimator.ofFloat(hideT, target).apply {
            // Long, critically damped glide (no overshoot): it leaves with the island's widening and
            // returns a little slower so the bar settles in calmly after the island has shrunk.
            duration = if (away) 520L else 640L
            interpolator = if (away) SLIDE_OUT else SLIDE_IN
            addUpdateListener { hideT = it.animatedValue as Float; applyBarTransform(); invalidate() }
            start()
        }
    }

    /**
     * The bar fades while it slides and, in Performance mode, is pulled up off the screen and comes back
     * with the rest of the screen. View-level alpha and scale keep [onDraw] untouched and cost one layer.
     */
    private fun applyBarTransform() {
        val slideFade = 1f - ease(((hideT - 0.05f) / 0.75f).coerceIn(0f, 1f))
        val pull = PerformanceTimeline.statusBarPull(PerformanceFx.elapsedMs)
        // Performance mode: the bar is sucked straight up and off the top of the screen (not into the island).
        scaleX = 1f
        scaleY = 1f
        translationY = -pull * (height + 28f * density)
        alpha = slideFade * (1f - 0.85f * pull)
    }

    // Left group in Duo: where it starts and how far the island pushes it. Filled in onDraw before drawRight.
    private var leftStartPx = 0f
    private var pushLeftPx = 0f
    private var bellGroupW = 0f
    private var shiftL = 0f
    private var shiftR = 0f

    private val glyphStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val glyphWork = Path()
    private val glyphRect = RectF()

    // iOS "Duo" morph: 0 = normal row (signal, Wi-Fi, battery), 1 = Wi-Fi ringed by the battery arc with signal dots beneath.
    private var duoT = 0f
    private var duoTarget = false
    private var duoAnimator: ValueAnimator? = null
    private var drawnOnce = false
    private val arcPath = Path()
    private val arcRect = RectF()
    private val density = resources.displayMetrics.density

    // Must be declared BEFORE the init block below: init -> applyPrefs() -> font() reads fontCache. Declared further
    // down it was still null at that point and the Status Bar settings screen (which builds a preview view) crashed.
    private val fontCache = HashMap<Int, Typeface>(4)
    private val mediumBold: Typeface = com.hoisly.launcher.ui.theme.HoislyTypefaces.sfUi(context)

    // Three independent layout sets (see StatusBarPreferences): the clock has its own, and the right-hand icons
    // use the normal set or the duo set. While the duo morph runs the two icon sets are blended with [duoBlend],
    // so toggling the mode glides between them instead of jumping.
    private var rightScale = 1f
    /** Clock size in use right now: the normal clock set, the Duo clock set, or the blend of both while the morph runs. */
    private var clockScaleNow = 1f
    /** dp for the clock side (clock, silent bell, DND moon). Follows ONLY the clock set. */
    private fun cdp(v: Float) = v * density * clockScaleNow
    /** dp for the right-hand icons. Follows the normal set, the duo set, or the blend of both. */
    private fun rdp(v: Float) = v * density * rightScale
    private fun duoBlend(t: Float) = ease((t - Metrics.DUO_STAGE1_END) / (1f - Metrics.DUO_STAGE1_END))
    private fun syncRightScale() {
        rightScale = lerp(prefs.scale, prefs.duoScale, duoBlend(duoT))
    }

    // Duo ring effects. Every one is a small time based tween read in onDraw, so nothing needs its own animator
    // or listener and a state change in the middle of an animation simply continues from where it is.
    private val chargeT = Tween(0f)      // 0 = on battery (number on top), 1 = charging (bolt on top, green arc)
    private val fullT = Tween(0f)        // 0 = bolt, 1 = plug (charging and full)
    private val headT = Tween(0f)        // 0 = Wi-Fi in the middle, 1 = earbuds in the middle
    private val headArcT = Tween(0f)     // 0 = signal dots on the bottom, 1 = earbud battery arc on the bottom
    private val percentT = Tween(100f)   // battery percentage as drawn (counts up/down instead of jumping)
    private val headFillT = Tween(0f)    // earbud battery as drawn
    private var sweepOrigin = 0L         // when the charging shine started
    private var frameNow = 0L
    private val argb = ArgbEvaluator()
    private val ringPoint = FloatArray(2)
    private val capPoints = FloatArray(8)
    private val chargeIn = OvershootInterpolator(2.4f)
    private val chargeOut = DecelerateInterpolator(1.6f)
    private val ringTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    private var color = Color.BLACK
    private var colorTarget = Color.BLACK
    private var hasColor = false
    private var colorAnimator: ValueAnimator? = null

    private val bell: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_status_bell)?.mutate()
    private val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val netPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Metrics.ORANGE }
    private val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val moonCutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    }
    // DST_OUT makes the percentage a real cut-out: wallpaper/status-bar content shows through it.
    private val batteryCutoutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
        typeface = com.hoisly.launcher.ui.theme.HoislyTypefaces.sfUi(context)
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    }
    private val figmaTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
        typeface = com.hoisly.launcher.ui.theme.HoislyTypefaces.sfUi(context)
    }
    private val slashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val gapXfer = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    private val bounds = Rect()
    private val body = RectF()
    private val clip = Path()
    private val wifiRect = RectF()
    private val planeMatrix = Matrix()
    private val planeWork = Path()
    private val boltWork = Path()
    private val wifiPath = Path()

    // Compact horizontal airplane glyph, transformed from a 24×24 vector path.
    private val planePath: Path = PathParser.createPathFromPathData(
        "M21,16v-2l-8,-5V3.5c0,-0.83 -0.67,-1.5 -1.5,-1.5S10,2.67 10,3.5V9l-8,5v2l8,-2.5V19l-2,1.5V22l3.5,-1 3.5,1v-1.5L13,19v-5.5l8,2.5z",
    ) ?: Path()

    // Hiosly 2: iOS status-bar plane (slim fuselage, swept wings, small tail), drawn on a 24x24 grid already pointing right.
    private val planeIosPath: Path = PathParser.createPathFromPathData(
        "M23.2,12C23.2,11.2 21.8,10.4 20.2,10.3L15.6,10.3L10.4,3.6C10.2,3.3 9.9,3.2 9.6,3.2L8.2,3.2C7.9,3.2 7.8,3.5 7.9,3.7L10.7,10.3L5.6,10.3L3.9,7.6C3.8,7.4 3.6,7.3 3.4,7.3L2.3,7.3C2,7.3 1.9,7.5 2,7.8L3.3,12L2,16.2C1.9,16.5 2,16.7 2.3,16.7L3.4,16.7C3.6,16.7 3.8,16.6 3.9,16.4L5.6,13.7L10.7,13.7L7.9,20.3C7.8,20.5 7.9,20.8 8.2,20.8L9.6,20.8C9.9,20.8 10.2,20.7 10.4,20.4L15.6,13.7L20.2,13.7C21.8,13.6 23.2,12.8 23.2,12Z",
    ) ?: Path()
    // Hiosly 3: same plane, thicker fuselage and wings.
    private val planeIosFatPath: Path = PathParser.createPathFromPathData(
        "M23.4,12C23.4,10.9 21.9,9.7 20,9.6L15.8,9.6L10.8,3.2C10.5,2.8 10.1,2.6 9.6,2.6L7.6,2.6C7.2,2.6 7,3 7.1,3.3L9.8,9.6L5.4,9.6L3.8,7.2C3.6,6.9 3.3,6.8 3,6.8L1.7,6.8C1.3,6.8 1.1,7.1 1.2,7.5L2.6,12L1.2,16.5C1.1,16.9 1.3,17.2 1.7,17.2L3,17.2C3.3,17.2 3.6,17.1 3.8,16.8L5.4,14.4L9.8,14.4L7.1,20.7C7,21 7.2,21.4 7.6,21.4L9.6,21.4C10.1,21.4 10.5,21.2 10.8,20.8L15.8,14.4L20,14.4C21.9,14.3 23.4,13.1 23.4,12Z",
    ) ?: Path()

    init {
        background = null
        setWillNotDraw(false)
        applyPrefs(prefs)
        bell?.setTint(color)
    }

    fun applyPrefs(value: StatusBarPreferences) {
        prefs = value
        if (value.duoMode != duoTarget) {
            duoTarget = value.duoMode
            animateDuo(duoTarget)
        }
        syncRightScale()
        clockScaleNow = if (duoT > 0.5f) value.clockDuoScale else value.clockScale
        clockPaint.textSize = cdp(Metrics.CLOCK_TEXT)
        // v139: one Hoisly font for every clock weight (SF UI Text Bold), never the phone's system font.
        clockPaint.typeface = com.hoisly.launcher.ui.theme.HoislyTypefaces.sfUi(context)
        clockPaint.letterSpacing = -0.015f
        netPaint.textSize = u(Metrics.NET_TEXT)
        netPaint.typeface = font(600)
        invalidate()
    }

    fun setBlackIcons(black: Boolean, animate: Boolean = true) {
        val target = if (black) Color.BLACK else Color.WHITE
        if (hasColor && target == colorTarget) return
        colorTarget = target
        colorAnimator?.cancel()
        if (!animate || !hasColor || !isAttachedToWindow) {
            hasColor = true
            applyColor(target)
            return
        }
        colorAnimator = ValueAnimator.ofObject(ArgbEvaluator(), color, target).apply {
            duration = Metrics.COLOR_ANIM_MS
            addUpdateListener { applyColor(it.animatedValue as Int) }
            start()
        }
    }

    private fun applyColor(c: Int) {
        color = c
        bell?.setTint(c)
        invalidate()
    }

    /** Redraws the bar while the Dynamic Island widens (an app was swallowed): the content steps aside with it. */
    private val swallowRedraw = Runnable { postInvalidateOnAnimation() }

    /** Performance mode switch-on: the bar is pulled into the island and comes back with the wave. */
    private val performanceRedraw = Runnable { applyBarTransform() }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        com.akira.island.core.SwallowFx.listeners.add(swallowRedraw)
        PerformanceFx.listeners.add(performanceRedraw)
    }

    override fun onDetachedFromWindow() {
        com.akira.island.core.SwallowFx.listeners.remove(swallowRedraw)
        PerformanceFx.listeners.remove(performanceRedraw)
        colorAnimator?.cancel()
        duoAnimator?.cancel()
        hideAnimator?.cancel()
        hideAnimator = null
        super.onDetachedFromWindow()
    }

    /** Plays the morph (normal row <-> duo ring). Before the first draw there is nothing to animate, so it just snaps. */
    private fun animateDuo(on: Boolean) {
        val target = if (on) 1f else 0f
        duoAnimator?.cancel()
        if (!drawnOnce || !isAttachedToWindow) {
            duoT = target
            syncRightScale()
            invalidate()
            return
        }
        val remaining = abs(target - duoT)
        if (remaining < 0.001f) return
        duoAnimator = ValueAnimator.ofFloat(duoT, target).apply {
            duration = (Metrics.DUO_ANIM_MS * remaining).toLong().coerceAtLeast(250L)
            interpolator = LinearInterpolator()
            addUpdateListener { duoT = it.animatedValue as Float; syncRightScale(); invalidate() }
            start()
        }
    }

    /** Starts the plug / unplug / earbuds animations whenever the relevant part of the state changes. */
    private fun trackState(old: StatusBarState, new: StatusBarState) {
        val animate = drawnOnce && isAttachedToWindow
        val now = SystemClock.uptimeMillis()
        val charging = new.charging
        if (charging && !old.charging) sweepOrigin = now + 380L
        chargeT.go(if (charging) 1f else 0f, if (charging) 620L else 420L, animate, 0L, if (charging) chargeIn else chargeOut)
        val full = charging && new.batteryPercent >= 100
        fullT.go(if (full) 1f else 0f, 460L, animate, if (full && old.charging) 250L else 0L)
        headT.go(if (new.headphones) 1f else 0f, 950L, animate)
        val hasArc = new.headphones && new.headsetBattery >= 0
        headArcT.go(if (hasArc) 1f else 0f, 800L, animate, if (hasArc && !old.headphones) 420L else 0L)
        percentT.go(new.batteryPercent.toFloat(), 700L, animate)
        if (new.headsetBattery >= 0) headFillT.go(new.headsetBattery.toFloat(), 700L, animate && old.headsetBattery >= 0)
    }

    /** Keeps frames coming while a tween runs, and for the charging shine (only while it is actually travelling). */
    private fun scheduleFrames(now: Long) {
        if (chargeT.running(now) || fullT.running(now) || headT.running(now) || headArcT.running(now) ||
            percentT.running(now) || headFillT.running(now)
        ) { postInvalidateOnAnimation(); return }
        val st = state
        if (!(st.charging && st.batteryPercent < 100 && prefs.showBattery && duoT >= 0.999f)) return
        val t = now - sweepOrigin
        if (t < 0L) { postInvalidateDelayed(-t + 16L); return }
        val phase = (t % Metrics.SWEEP_CYCLE_MS).toFloat() / Metrics.SWEEP_CYCLE_MS
        if (phase < Metrics.SWEEP_ACTIVE) postInvalidateOnAnimation()
        else postInvalidateDelayed(((1f - phase) * Metrics.SWEEP_CYCLE_MS).toLong() + 16L)
    }

    private fun ease(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) {
            MeasureSpec.getSize(heightMeasureSpec)
        } else (Metrics.FALLBACK_HEIGHT * density * max(prefs.clockScale, prefs.clockDuoScale)).toInt()
        setMeasuredDimension(getDefaultSize(0, widthMeasureSpec), h)
    }

    override fun onDraw(canvas: Canvas) {
        drawnOnce = true
        val frame = SystemClock.uptimeMillis()
        frameNow = frame
        fadeStep = ((frame - fadeAt).coerceIn(8L, 32L) / 80f)
        fadeAt = frame
        getLocationOnScreen(screenOrigin)
        val m = duoBlend(duoT)
        rightScale = lerp(prefs.scale, prefs.duoScale, m)
        clockScaleNow = lerp(prefs.clockScale, prefs.clockDuoScale, m)
        val clockCy = height / 2f + lerp(prefs.clockVerticalOffset, prefs.clockDuoVerticalOffset, m) * density
        val clockPad = prefs.clockPadding * density
        val rightCy = height / 2f + lerp(prefs.verticalOffset, prefs.duoVerticalOffset, m) * density
        val rightPad = lerp(prefs.sidePadding, prefs.duoPadding, m) * density
        // The island is widening (an app is being swallowed, or a notification pill): the left side slides left and the
        // right side slides right, never off the screen. In Duo the clock belongs to the RIGHT side, so it goes with the ring.
        val push = com.akira.island.core.SwallowFx.stretch.floatValue.coerceIn(0f, 1.2f) *
            com.akira.island.core.SwallowFx.STATUS_PUSH_DP * density
        // Jam dan baterai menjauh mengikuti lebar island tiap frame, dengan jarak 8dp.
        val span = capsuleSpan
        val gap = 8f * density
        val wantL = if (span == null) 0f else (clockPad + clockTextWidth() + gap - (span.first - screenOrigin[0])).coerceAtLeast(0f)
        val wantR = if (span == null) 0f else ((span.second - screenOrigin[0]) + gap - (width - rightPad - 30f * density * rightScale)).coerceAtLeast(0f)
        // Menjauh langsung (tidak pernah ketindihan), kembali pelan.
        islandPushL = max(wantL, islandPushL + (wantL - islandPushL) * fadeStep.coerceAtMost(1f) * 0.35f)
        islandPushR = max(wantR, islandPushR + (wantR - islandPushR) * fadeStep.coerceAtMost(1f) * 0.35f)
        if (kotlin.math.abs(islandPushL - wantL) > 0.5f || kotlin.math.abs(islandPushR - wantR) > 0.5f) postInvalidateOnAnimation()
        val pushRight = minOf(push + islandPushR, (rightPad - 2f * density).coerceAtLeast(0f))
        pushLeftPx = minOf(push + islandPushL, (clockPad - 2f * density).coerceAtLeast(0f))
        leftStartPx = clockPad
        // Slide-away while an island notification is shown (hideT 0..1), each side to its own edge.
        val hv = hideT
        val slide = width * 0.5f + 24f * density
        shiftL = -hv * slide
        shiftR = hv * slide
        if (prefs.iosOld) { drawIosOld(canvas); scheduleFrames(frame); return }
        bellGroupW = bellBlockWidth()
        // Normal mode: the small indicators (location, Bluetooth, alarm, headphones, VPN) sit on the LEFT, after the clock and bell.
        val normalClockX = clockPad - pushLeftPx
        normalLeftPx = cdp(4f) + if (servicePill() != PILL_NONE)
            pillLeft(normalClockX) + clockPaint.measureText(state.time) + pillPad() * 2f
        else normalClockX + clockTextWidth()

        canvas.save()
        canvas.translate(shiftR, 0f)
        drawRight(canvas, width - rightPad + pushRight, rightCy)
        if (lockMode) drawLockStrip(canvas)
        canvas.restore()

        // Clock: leading edge in the normal mode; in Duo it sits right beside the ring (everything else is on the left).
        val clockTextW = clockTextWidth()
        val duoGap = (cdp(Metrics.CLOCK_DUO_GAP) + (prefs.clockDuoPadding - StatusBarPreferences.DEFAULT_SIDE_PADDING) * 0.5f * density)
            .coerceAtLeast(0f)
        // duoGroupLeft already contains the right-hand push, so the Duo clock follows the ring when the island widens.
        val clockXDuo = duoGroupLeft - duoGap - clockTextW
        val clockXNormal = clockPad - pushLeftPx
        val clockX = lerp(clockXNormal, max(clockPad, clockXDuo), m)
        val clockShift = lerp(shiftL, shiftR, m)
        canvas.save()
        canvas.translate(clockShift, 0f)
        drawLeft(canvas, clockX, clockCy, m)
        canvas.restore()
        scheduleFrames(frame)
    }

    /** Left edge of the right-hand group in Duo (the ring). Set by [drawRight]; the clock sits next to it. */
    private var duoGroupLeft = 0f
    /** Right edge of the clock in the normal row (+ a small gap): where the left-hand indicator group starts. Set by [onDraw]. */
    private var normalLeftPx = 0f

    private fun clockTextWidth(): Float {
        clockPaint.textSize = cdp(Metrics.CLOCK_TEXT)
        val tw = clockPaint.measureText(state.time)
        return if (servicePill() != PILL_NONE) tw + pillPad() else tw
    }

    /** Visible width of the muted bell / DND moon (0 when neither is shown), at its own size. */
    private fun bellBlockWidth(): Float {
        val scale = lerp(prefs.elementScale("bell", false), prefs.elementScale("bell", true), duoBlend(duoT))
        if (state.doNotDisturb) return cdp(12.5f) * scale
        if (!prefs.showSilent || !state.silent) return 0f
        return cdp(Metrics.BELL_BOX) * 0.72f * scale
    }

    private fun drawLeft(canvas: Canvas, x: Float, cy: Float, m: Float) {
        clockPaint.color = color
        clockPaint.textSize = cdp(Metrics.CLOCK_TEXT)
        clockPaint.getTextBounds("0", 0, 1, bounds)
        val pill = servicePill()
        // On the lock screen the clock is hidden (the big lock clock is there); it comes back as soon as Home shows.
        if (lockMode) { /* no clock */ }
        else if (pill != PILL_NONE) drawServicePill(canvas, x, cy, pill)
        else unlessCovered(canvas, "clock", x, x + clockPaint.measureText(state.time), cy) {
            canvas.drawText(state.time, x, cy + bounds.height() / 2f, clockPaint)
        }

        val bellScale = lerp(prefs.elementScale("bell", false), prefs.elementScale("bell", true), m)
        // Normal: right after the clock. Duo: the first thing of the left group, far left. Blended by the morph.
        val clockRight = if (pill != PILL_NONE) pillLeft(x) + clockPaint.measureText(state.time) + pillPad() * 2f
            else x + clockPaint.measureText(state.time)
        val afterClock = clockRight + cdp(4f)
        val duoLeft = leftStartPx - pushLeftPx
        // The canvas carries the clock's slide (left in normal, right in Duo); the bell always slides LEFT, so undo the difference.
        val slideFix = -m * (shiftR - shiftL)
        if (state.doNotDisturb) {
            val moonSize = cdp(12.5f) * bellScale
            val mx = lerp(afterClock, duoLeft, m) + slideFix + eox("bell", m)
            unlessCovered(canvas, "bell", mx, mx + moonSize, cy) { drawDoNotDisturbMoon(canvas, mx, cy - moonSize / 2f + eoy("bell", m), moonSize) }
            return
        }
        if (!prefs.showSilent || !state.silent) return
        val box = cdp(Metrics.BELL_BOX) * bellScale
        val leftN = afterClock + cdp(Metrics.BELL_GAP) - box * (4f / 24f)
        val leftD = duoLeft - box * (4f / 24f)
        val bx = lerp(leftN, leftD, m) + slideFix + eox("bell", m)
        unlessCovered(canvas, "bell", bx, bx + box, cy) { drawMutedBell(canvas, bx, cy - box / 2f + eoy("bell", m), box) }
    }


    private fun drawDoNotDisturbMoon(canvas: Canvas, left: Float, top: Float, size: Float) {
        if (prefs.moonStyle == 1) {
            // Hiosly 2: iOS crescent (full disc minus an offset disc).
            moonA.reset(); moonA.addCircle(left + size * 0.5f, top + size * 0.5f, size * 0.46f, Path.Direction.CW)
            moonB.reset(); moonB.addCircle(left + size * 0.74f, top + size * 0.32f, size * 0.40f, Path.Direction.CW)
            moonA.op(moonB, Path.Op.DIFFERENCE)
            moonPaint.color = color
            canvas.drawPath(moonA, moonPaint)
            return
        }
        val layer = canvas.saveLayer(left, top, left + size, top + size, null)
        moonPaint.color = color
        val radius = size * 0.43f
        val cx = left + size * 0.47f
        val cy = top + size * 0.52f
        canvas.drawCircle(cx, cy, radius, moonPaint)
        // Knock out the upper-right portion to form a clean crescent.
        canvas.drawCircle(cx + radius * 0.58f, cy - radius * 0.62f, radius * 0.88f, moonCutPaint)
        canvas.restoreToCount(layer)
    }

    private fun drawMutedBell(canvas: Canvas, left: Float, top: Float, box: Float) {
        val d = bell ?: return
        val layer = canvas.saveLayer(left, top, left + box, top + box, null)
        d.setBounds(left.toInt(), top.toInt(), (left + box).toInt(), (top + box).toInt())
        d.draw(canvas)
        val u = box / 24f
        val x1 = left + 3.4f * u
        val y1 = top + 3.0f * u
        val x2 = left + 20.6f * u
        val y2 = top + 21.0f * u
        slashPaint.xfermode = gapXfer
        slashPaint.color = Color.BLACK
        slashPaint.strokeWidth = 4.6f * u
        canvas.drawLine(x1, y1, x2, y2, slashPaint)
        slashPaint.xfermode = null
        slashPaint.color = color
        slashPaint.strokeWidth = 2.2f * u
        canvas.drawLine(x1, y1, x2, y2, slashPaint)
        canvas.restoreToCount(layer)
    }

    /**
     * One reference unit. Every right-hand icon is specified in units where the battery is 36 tall
     * (measured from the iOS reference), so signal, Wi-Fi and battery always keep the same balance.
     */
    private fun u(v: Float) = rdp(Metrics.ICON_H) * v / 36f

    /** One small status glyph (iOS style) with its own size set. */
    private class Ind(val kind: Int, val key: String, val w: Float)

    private fun es(key: String, m: Float) = lerp(prefs.elementScale(key, false), prefs.elementScale(key, true), m)
    /** Sideways / vertical nudge of one element in px (each element has its own, normal row and Duo are blended by [m]). */
    private fun eox(key: String, m: Float) = lerp(prefs.elementOffsetX(key, false), prefs.elementOffsetX(key, true), m) * density
    private fun eoy(key: String, m: Float) = lerp(prefs.elementOffsetY(key, false), prefs.elementOffsetY(key, true), m) * density

    private fun glyphWidth(kind: Int, size: Float): Float = when (kind) {
        IND_BT -> size * 0.62f
        IND_ALARM -> size * 0.96f
        IND_LOC -> if (prefs.locationStyle == 2) size * 1.0f else size * 0.82f
        IND_ROT -> size * 1.0f
        IND_CAM, IND_MIC -> size * 0.34f
        IND_HP -> size * 1.0f
        IND_VPN -> size * 1.62f
        else -> size
    }

    /** Thin silver strip under the right icons (lock screen only). Rides up with the sheet and fades with the clock. */
    private fun drawLockStrip(canvas: Canvas) {
        val l = rightClusterLeft
        val r = rightClusterRight
        if (r - l < 8f * density) return
        val h = height.coerceAtLeast(1).toFloat()
        val fade = (1f - lockLiftPx / (h * 2.5f)).coerceIn(0f, 1f) * (1f - lockExit).coerceIn(0f, 1f)
        if (fade <= 0.01f) return
        val stripW = (r - l) * 0.93f
        val cx = (l + r) / 2f
        val th = 2.4f * density
        val y = h - 3f * density - lockLiftPx
        stripPaint.color = STRIP_SILVER
        stripPaint.alpha = (235f * fade).toInt().coerceIn(0, 255)
        canvas.drawRoundRect(cx - stripW / 2f, y - th / 2f, cx + stripW / 2f, y + th / 2f, th / 2f, th / 2f, stripPaint)
    }

    private fun drawRight(canvas: Canvas, right: Float, cy: Float) {
        val st = state
        val t = duoT
        // Stage 1 (a): battery narrows, signal bars become dots. Stage 2 (m): battery bends into the ring and the dots
        // travel to it. The stages do not overlap, so the signal is always fully a dot row before it starts to move.
        val a = ease(t / Metrics.DUO_STAGE1_END)
        val m = duoBlend(t)
        val gap = u(Metrics.ICON_GAP)
        val stroke = u(Metrics.DUO_STROKE)
        val ringR = u(Metrics.DUO_R)
        val ringW = ringR * 2f + stroke
        val glyph = u(Metrics.GLYPH)

        // ---- element sizes (each one independent; normal row and Duo have their own sets, blended while the morph runs)
        val sBatt = lerp(prefs.elementScale("battery", false), prefs.elementScale("battery", true), m)
        val sWifiN = prefs.elementScale("wifi", false)
        val sWifiD = prefs.elementScale("wifi", true)
        val sSig = lerp(prefs.elementScale("signal", false), prefs.elementScale("signal", true), m)

        // ---- widths of every element
        // Hiosly 5: Figma proportions (516 x 269), longer than the others.
        val bw = u(when (prefs.batteryStyle) { 4 -> Metrics.BATT5_W; 5 -> Metrics.BATT6_W; else -> Metrics.BATT_W })
        val bh = u(Metrics.BATT_H)
        val nubW = u(when (prefs.batteryStyle) { 4 -> Metrics.NUB5_W; 5 -> Metrics.NUB6_W; else -> Metrics.NUB_W })
        val nubH = u(Metrics.NUB_H)
        val nubGap = u(when (prefs.batteryStyle) { 4 -> Metrics.NUB5_GAP; 5 -> Metrics.NUB6_GAP; else -> Metrics.NUB_GAP })
        val boltW = if (st.charging && prefs.batteryStyle < 2) u(Metrics.BOLT_W) else 0f
        val boltGap = if (st.charging && prefs.batteryStyle < 2) u(Metrics.BOLT_GAP) else 0f
        val extras = nubGap + nubW + boltW + boltGap
        val bodyW = lerp(bw, stroke, a)
        val wBattRaw = if (prefs.showBattery) bodyW + extras * (1f - a) else 0f
        val battLeft = right - wBattRaw                 // where the (unscaled) glyph is drawn
        val battLayoutLeft = right - wBattRaw * sBatt    // where its neighbours start

        // ---- small indicators: each one is a glyph with its own size. Order right-to-left in the normal row.
        val inds = ArrayList<Ind>(5)
        fun add(kind: Int, key: String) { inds.add(Ind(kind, key, glyphWidth(kind, glyph * es(key, m)))) }
        // Left-to-right order on the LEFT side (both modes): location, Bluetooth, alarm, headphones, VPN.
        if (prefs.showLocation && st.location) add(IND_LOC, "location")
        if (prefs.showBluetooth && st.bluetooth) add(IND_BT, "bluetooth")
        if (prefs.showAlarm && st.alarm) add(IND_ALARM, "alarm")
        // In Duo the earbuds sit inside the ring, so the headphone glyph would only duplicate them.
        if (prefs.showHeadphones && st.headphones && !prefs.duoMode) add(IND_HP, "headphones")
        if (prefs.showVpn && st.vpn) add(IND_VPN, "vpn")
        if (prefs.showRotationLock && st.rotationLock) add(IND_ROT, "rotation")
        if (prefs.showService && islandOn && st.cameraActive) add(IND_CAM, "service")
        if (prefs.showService && islandOn && st.micActive) add(IND_MIC, "service")
        val dotR = rdp(Metrics.DOT_R)

        val showWifi = prefs.showWifi && st.wifiConnected
        val wifiW = u(Metrics.WIFI_W)
        val wifiWl = wifiW * sWifiN
        val showLabel = prefs.showNetworkLabel && !st.airplane && st.networkLabel.isNotEmpty()
        val labelScale = es("label", m)
        netPaint.textSize = u(Metrics.NET_TEXT) * labelScale
        netPaint.typeface = font(600)
        val labelTw = if (showLabel) netPaint.measureText(st.networkLabel) else 0f
        val labelW = if (showLabel) labelTw + gap else 0f

        val planeSize = u(Metrics.PLANE) * es("plane", m)
        val showSignal = prefs.showSignal && !st.airplane
        val headsetOn = prefs.showHeadphones && st.headphones
        val hasRing = prefs.showBattery || showWifi || showSignal || headsetOn

        // ---- NORMAL row, right side, right to left: battery, Wi-Fi, label, signal / airplane. Nothing else lives here:
        // location, Bluetooth, alarm, headphones, VPN and the activity dot are on the left (see below).
        val indRightN = battLayoutLeft - if (prefs.showBattery) gap else 0f
        val afterIndN = indRightN
        val wifiCxN = afterIndN - wifiWl / 2f
        val labelRightN = afterIndN - if (showWifi) wifiWl + gap else 0f
        val sigRightN = labelRightN - labelW
        // Extents of the right-hand icon group, used by the lock-screen strip.
        val sigWUnits = (3f * (Metrics.BAR_W + Metrics.BAR_GAP) + Metrics.BAR_W)
        val clusterLeftN = when {
            showSignal -> sigRightN - u(sigWUnits) * sSig
            showWifi -> wifiCxN - wifiWl / 2f
            prefs.showBattery -> battLayoutLeft
            else -> right
        }
        rightClusterRight = right
        rightClusterLeft = lerp(clusterLeftN, right - (if (hasRing) ringW else 0f), m)

        // ---- DUO: only the ring is on the right (the clock sits beside it, see onDraw). Everything else is drawn on
        // the LEFT edge: label, airplane, then the glyphs, then the activity dot.
        val ringSlot = if (hasRing) ringW else 0f
        val wifiCxD = right - ringW / 2f
        duoGroupLeft = right - ringSlot
        val slideDelta = m * (shiftL - shiftR)   // left-group items slide to the LEFT edge, not to the right one
        var leftCursor = leftStartPx - pushLeftPx + bellGroupW + (if (bellGroupW > 0f) gap else 0f)
        val labelLeftD = leftCursor
        if (showLabel) leftCursor += labelW
        val planeLeftD = leftCursor
        if (st.airplane) leftCursor += planeSize + gap
        val indLeftD = FloatArray(inds.size)
        for ((i, ind) in inds.withIndex()) { indLeftD[i] = leftCursor; leftCursor += ind.w + gap }
        val dotLeftD = leftCursor
        // Same group in the normal row: right after the clock and the bell.
        var normalCursor = normalLeftPx + (if (bellGroupW > 0f) cdp(Metrics.BELL_GAP) + bellGroupW + gap else gap)
        val indLeftN = FloatArray(inds.size)
        for ((i, ind) in inds.withIndex()) { indLeftN[i] = normalCursor; normalCursor += ind.w + gap }
        val dotLeftN = normalCursor
        // Normal row: these items follow the clock's vertical position; Duo: the right-hand set's.
        val cyIndN = height / 2f + prefs.clockVerticalOffset * density
        val cyInd = lerp(cyIndN, cy, m)
        val leftSlide = shiftL - shiftR   // the whole left group always slides to the LEFT edge

        val wifiCx = lerp(wifiCxN, wifiCxD, m)

        // ---- battery: pill -> thin bar -> arc around the Wi-Fi
        if (prefs.showBattery) {
            val bodyLeft = battLeft
            val bOx = eox("battery", m)
            val bOy = eoy("battery", m)
            if (m <= 0f) {
                canvas.save()
                canvas.translate(bOx, bOy)
                canvas.scale(sBatt, sBatt, right, cy)
                body.set(bodyLeft, cy - bh / 2f, bodyLeft + bodyW, cy + bh / 2f)
                val nubLeft = body.right + nubGap * (1f - a)
                val nubAlpha = (Metrics.NUB_ALPHA * (1f - a)).toInt()
                if (prefs.batteryStyle == 4) {
                    drawNub5(canvas, nubLeft, cy, nubW, st.batteryPercent, st.charging, 1f - a)
                } else if (prefs.batteryStyle == 5) {
                    drawNub6(canvas, nubLeft, cy, nubW, st.batteryPercent, st.charging, 1f - a)
                } else if (nubAlpha > 0) {
                    shapePaint.style = Paint.Style.FILL
                    shapePaint.color = ColorUtils.setAlphaComponent(color, nubAlpha)
                    canvas.drawRoundRect(nubLeft, cy - nubH / 2f, nubLeft + nubW, cy + nubH / 2f, nubW / 2f, nubW / 2f, shapePaint)
                }
                drawBatteryGlyph(canvas, body, st.batteryPercent, st.charging, a)
                if (st.charging && prefs.batteryStyle < 2 && a < 0.6f) drawBolt(canvas, right - boltW, cy, 1f - a / 0.6f)
                canvas.restore()
            } else {
                canvas.save()
                canvas.translate(bOx, bOy)
                val ringPivot = lerp(right, wifiCx, m)
                canvas.scale(sBatt, sBatt, ringPivot, cy)
                drawBatteryRing(canvas, wifiCx, cy, bodyLeft + bodyW / 2f, bodyW, bh, m, ringR, stroke)
                canvas.restore()
            }
        }

        // ---- indicators + activity dot: always on the LEFT (after the clock in the normal row, at the far left in Duo).
        // The crossFade only applies to the label / airplane, which really do travel from the right to the left.
        val crossFade = if (m > 0f && m < 1f) abs(1f - 2f * m) else 1f
        val crossColor = ColorUtils.setAlphaComponent(color, (Color.alpha(color) * crossFade).toInt())
        val islandBusy = capsuleSpan?.let { s ->
            inds.indices.any { indLeftN[it] + inds[it].w + 8f * density > s.first - screenOrigin[0] } ||
                s.second - screenOrigin[0] > width - 100f * density
        } == true
        for ((i, ind) in inds.withIndex()) {
            val x = lerp(indLeftN[i], indLeftD[i], m) + leftSlide
            val ix = x + eox(ind.key, m)
            unlessCovered(canvas, "ind${ind.kind}", if (islandBusy) 0f else ix, if (islandBusy) width.toFloat() else ix + ind.w, cyInd) {
                drawIndicator(canvas, ind.kind, ix, cyInd + eoy(ind.key, m), glyph * es(ind.key, m), color)
            }
        }
        if (showActivityDot) {
            dotPaint.color = Metrics.ORANGE
            val dx = lerp(dotLeftN, dotLeftD, m) + leftSlide
            unlessCovered(canvas, "dot", dx, dx + dotR * 2f, cyInd) { canvas.drawCircle(dx + dotR, cyInd, dotR, dotPaint) }
        }

        // ---- middle of the ring: Wi-Fi (shrunk to fit), taken over by the earbuds while a headset is connected.
        val hv = (if (prefs.showHeadphones) headT.value(frameNow) else 0f).coerceIn(0f, 1f) * m
        if (showWifi) {
            val sc = lerp(1f, Metrics.DUO_WIFI_SCALE, m) * lerp(sWifiN, sWifiD, m) * (1f - 0.3f * ease(hv))
            val keep = 1f - ease(hv * 1.8f)
            if (keep > 0.01f) {
                val layer = if (keep < 0.99f) {
                    canvas.saveLayerAlpha(wifiCx - wifiW, cy - wifiW, wifiCx + wifiW, cy + wifiW, (255 * keep).toInt())
                } else -1
                canvas.save()
                canvas.translate(eox("wifi", m), eoy("wifi", m))
                canvas.scale(sc, sc, wifiCx, cy)
                // In Duo the Wi-Fi sits inside the battery ring, so it stays with the battery.
                if (m >= 0.5f) drawWifi(canvas, wifiCx - wifiW / 2f, cy, st.wifiLevel)
                else unlessCovered(canvas, "wifi", wifiCx - wifiWl / 2f, wifiCx + wifiWl / 2f, cy) {
                    drawWifi(canvas, wifiCx - wifiW / 2f, cy, st.wifiLevel)
                }
                canvas.restore()
                if (layer >= 0) canvas.restoreToCount(layer)
            }
        }
        if (hv > 0.01f) {
            val e = ease(hv)
            drawBuds(canvas, lerp(wifiCx + ringW * 0.95f, wifiCx, e), cy, u(Metrics.BUDS_H) * lerp(0.6f, 1f, e), ease(hv * 2.4f))
        }
        if (prefs.showBattery) drawRingTop(canvas, wifiCx, cy, ringR, m)
        drawHeadsetArc(canvas, wifiCx, cy, ringR, stroke, m)

        // ---- 4G/5G label (normal: left of Wi-Fi; Duo: on the left edge)
        if (showLabel) {
            netPaint.color = if (m > 0f && m < 1f) crossColor else color
            netPaint.textSize = u(Metrics.NET_TEXT) * labelScale
            netPaint.typeface = font(600)
            netPaint.getTextBounds("5", 0, 1, bounds)
            val labelLeftN = labelRightN - labelTw
            val lx = lerp(labelLeftN, labelLeftD, m) + slideDelta + eox("label", m)
            unlessCovered(canvas, "label", lx, lx + labelTw, cy) {
                canvas.drawText(st.networkLabel, lx, cy + bounds.height() / 2f + eoy("label", m), netPaint)
            }
        }

        // ---- airplane (Duo: left edge), or cellular bars -> dots -> dots under Wi-Fi
        if (st.airplane) {
            val planeLeftN = sigRightN - planeSize
            val px = lerp(planeLeftN, planeLeftD, m) + slideDelta + eox("plane", m)
            unlessCovered(canvas, "plane", px, px + planeSize, cy) { drawAirplaneGlyph(canvas, px, cy + eoy("plane", m), planeSize) }
        } else if (showSignal) {
            canvas.save()
            canvas.translate(eox("signal", m), eoy("signal", m))
            canvas.scale(sSig, sSig, lerp(sigRightN, wifiCx, m), cy)
            if (m >= 0.5f) drawSignal(canvas, sigRightN, cy, a, m, wifiCx, ringR, st.signalLevel)
            else unlessCovered(canvas, "signal", sigRightN - u(sigWUnits) * sSig, sigRightN, cy) {
                drawSignal(canvas, sigRightN, cy, a, m, wifiCx, ringR, st.signalLevel)
            }
            canvas.restore()
        }
    }

    // ---------------------------------------------------------------- iOS style indicator glyphs

    /** Draws one indicator whose box is [size] tall with its left edge at [x], vertically centred on [cy]. */
    private fun drawIndicator(canvas: Canvas, kind: Int, x: Float, cy: Float, size: Float, ink: Int) {
        if (Color.alpha(ink) == 0 || size <= 0f) return
        val top = cy - size / 2f
        val k = size / 24f        // glyphs are designed on a 24-unit grid
        glyphStroke.color = ink
        shapePaint.color = ink
        shapePaint.style = Paint.Style.FILL
        when (kind) {
            IND_BT -> {
                // Bluetooth rune: one vertical spine, two arrow heads on the right.
                glyphStroke.strokeWidth = 2.5f * k
                glyphWork.reset()
                glyphWork.moveTo(x + 1.6f * k, top + 7.2f * k)
                glyphWork.lineTo(x + 14.2f * k, top + 16.8f * k)
                glyphWork.lineTo(x + 7.9f * k, top + 22.4f * k)
                glyphWork.lineTo(x + 7.9f * k, top + 1.6f * k)
                glyphWork.lineTo(x + 14.2f * k, top + 7.2f * k)
                glyphWork.lineTo(x + 1.6f * k, top + 16.8f * k)
                canvas.drawPath(glyphWork, glyphStroke)
            }
            IND_ALARM -> {
                if (prefs.alarmStyle == 1) { drawIosAlarm(canvas, x, top, k); return }
                // Alarm clock: two bells, round face, hands.
                canvas.drawCircle(x + 3.6f * k, top + 5.0f * k, 3.0f * k, shapePaint)
                canvas.drawCircle(x + 19.4f * k, top + 5.0f * k, 3.0f * k, shapePaint)
                glyphStroke.strokeWidth = 2.5f * k
                canvas.drawCircle(x + 11.5f * k, top + 13.4f * k, 8.2f * k, glyphStroke)
                glyphWork.reset()
                glyphWork.moveTo(x + 11.5f * k, top + 8.6f * k)
                glyphWork.lineTo(x + 11.5f * k, top + 13.6f * k)
                glyphWork.lineTo(x + 14.6f * k, top + 15.6f * k)
                canvas.drawPath(glyphWork, glyphStroke)
                // feet
                glyphStroke.strokeWidth = 2.0f * k
                canvas.drawLine(x + 5.2f * k, top + 22.0f * k, x + 7.2f * k, top + 20.0f * k, glyphStroke)
                canvas.drawLine(x + 17.8f * k, top + 22.0f * k, x + 15.8f * k, top + 20.0f * k, glyphStroke)
            }
            IND_LOC -> {
                if (prefs.locationStyle == 2) { drawBlueLocation(canvas, x, top, k); return }
                // Location arrow: filled, with softly rounded corners.
                glyphWork.reset()
                glyphWork.moveTo(x + 18.6f * k, top + 3.2f * k)
                glyphWork.lineTo(x + 2.4f * k, top + 10.4f * k)
                glyphWork.lineTo(x + 9.6f * k, top + 13.6f * k)
                glyphWork.lineTo(x + 12.8f * k, top + 20.8f * k)
                glyphWork.close()
                shapePaint.style = Paint.Style.FILL_AND_STROKE
                shapePaint.strokeJoin = Paint.Join.ROUND
                shapePaint.strokeWidth = 2.2f * k
                if (prefs.locationStyle == 1) {
                    // Hiosly 2: outline arrow.
                    glyphStroke.strokeWidth = 2.1f * k
                    glyphStroke.strokeJoin = Paint.Join.ROUND
                    canvas.drawPath(glyphWork, glyphStroke)
                    glyphStroke.strokeJoin = Paint.Join.MITER
                } else canvas.drawPath(glyphWork, shapePaint)
                shapePaint.style = Paint.Style.FILL
                shapePaint.strokeJoin = Paint.Join.MITER
                shapePaint.strokeWidth = 0f
            }
            IND_HP -> {
                if (prefs.headphoneStyle == 1) { drawIosHeadphones(canvas, x, top, k); return }
                glyphStroke.strokeWidth = 2.4f * k
                glyphWork.reset()
                glyphWork.moveTo(x + 2.6f * k, top + 15.0f * k)
                glyphWork.lineTo(x + 2.6f * k, top + 12.0f * k)
                glyphWork.arcTo(glyphRect.apply { set(x + 2.6f * k, top + 3.0f * k, x + 21.4f * k, top + 21.0f * k) }, 180f, 180f, false)
                glyphWork.lineTo(x + 21.4f * k, top + 15.0f * k)
                canvas.drawPath(glyphWork, glyphStroke)
                canvas.drawRoundRect(x + 0.8f * k, top + 13.2f * k, x + 6.4f * k, top + 22.0f * k, 2.4f * k, 2.4f * k, shapePaint)
                canvas.drawRoundRect(x + 17.6f * k, top + 13.2f * k, x + 23.2f * k, top + 22.0f * k, 2.4f * k, 2.4f * k, shapePaint)
            }
            IND_ROT -> drawRotationLock(canvas, x, top, k)
            IND_CAM -> { dotPaint.color = Metrics.GREEN; canvas.drawCircle(x + size * 0.17f, cy, size * 0.17f, dotPaint) }
            IND_MIC -> { dotPaint.color = Metrics.ORANGE; canvas.drawCircle(x + size * 0.17f, cy, size * 0.17f, dotPaint) }
            IND_VPN -> {
                // Same as iOS: a solid rounded tag with the word cut out of it.
                val w = glyphWidth(IND_VPN, size)
                val h = size * 0.66f
                val l = x
                val t = cy - h / 2f
                val layer = canvas.saveLayer(l - 1f, t - 1f, l + w + 1f, t + h + 1f, null)
                canvas.drawRoundRect(l, t, l + w, t + h, h * 0.3f, h * 0.3f, shapePaint)
                batteryCutoutPaint.typeface = com.hoisly.launcher.ui.theme.HoislyTypefaces.sfUi(context)
                batteryCutoutPaint.textSize = h * 0.66f
                batteryCutoutPaint.alpha = 255
                batteryCutoutPaint.getTextBounds("VPN", 0, 3, bounds)
                canvas.drawText("VPN", l + w / 2f, t + h / 2f + bounds.height() / 2f, batteryCutoutPaint)
                canvas.restoreToCount(layer)
            }
        }
    }


    // ---------------------------------------------------------------- iOS reference glyphs (Hiosly 2 / 3)

    private val handsetPath: Path = PathParser.createPathFromPathData(
        "M6.62,10.79c1.44,2.83 3.76,5.14 6.59,6.59l2.2,-2.2c0.27,-0.27 0.67,-0.36 1.02,-0.24 1.12,0.37 2.33,0.57 3.57,0.57 0.55,0 1,0.45 1,1V20c0,0.55 -0.45,1 -1,1 -9.39,0 -17,-7.61 -17,-17 0,-0.55 0.45,-1 1,-1h3.5c0.55,0 1,0.45 1,1 0,1.25 0.2,2.45 0.57,3.57 0.11,0.35 0.03,0.74 -0.25,1.02l-2.2,2.2z",
    ) ?: Path()
    private val moonA = Path()
    private val moonB = Path()
    private val pillMatrix = Matrix()
    private val pillPath = Path()

    /** Hiosly 3 location: blue round badge with a white arrow. */
    private fun drawBlueLocation(canvas: Canvas, x: Float, top: Float, k: Float) {
        shapePaint.color = Metrics.BLUE
        canvas.drawCircle(x + 12f * k, top + 12f * k, 11.4f * k, shapePaint)
        glyphWork.reset()
        glyphWork.moveTo(x + 17.6f * k, top + 6.4f * k)
        glyphWork.lineTo(x + 6.6f * k, top + 11.4f * k)
        glyphWork.lineTo(x + 11.3f * k, top + 12.9f * k)
        glyphWork.lineTo(x + 12.9f * k, top + 17.6f * k)
        glyphWork.close()
        shapePaint.color = Color.WHITE
        shapePaint.style = Paint.Style.FILL_AND_STROKE
        shapePaint.strokeJoin = Paint.Join.ROUND
        shapePaint.strokeWidth = 1.4f * k
        canvas.drawPath(glyphWork, shapePaint)
        shapePaint.style = Paint.Style.FILL
        shapePaint.strokeJoin = Paint.Join.MITER
        shapePaint.strokeWidth = 0f
    }

    /** Hiosly 2 alarm: solid clock face with the hands cut out, filled bells. */
    private fun drawIosAlarm(canvas: Canvas, x: Float, top: Float, k: Float) {
        val layer = canvas.saveLayer(x - k, top - k, x + 25f * k, top + 25f * k, null)
        canvas.drawCircle(x + 3.8f * k, top + 5.4f * k, 3.4f * k, shapePaint)
        canvas.drawCircle(x + 20.2f * k, top + 5.4f * k, 3.4f * k, shapePaint)
        canvas.drawCircle(x + 12f * k, top + 13.4f * k, 9f * k, shapePaint)
        glyphStroke.strokeWidth = 2.1f * k
        canvas.drawLine(x + 5.4f * k, top + 22.4f * k, x + 7.4f * k, top + 20.2f * k, glyphStroke)
        canvas.drawLine(x + 18.6f * k, top + 22.4f * k, x + 16.6f * k, top + 20.2f * k, glyphStroke)
        slashPaint.xfermode = gapXfer
        slashPaint.color = Color.BLACK
        slashPaint.style = Paint.Style.STROKE
        slashPaint.strokeCap = Paint.Cap.ROUND
        slashPaint.strokeJoin = Paint.Join.ROUND
        slashPaint.strokeWidth = 2.0f * k
        glyphWork.reset()
        glyphWork.moveTo(x + 12f * k, top + 8.2f * k)
        glyphWork.lineTo(x + 12f * k, top + 13.8f * k)
        glyphWork.lineTo(x + 15.4f * k, top + 15.8f * k)
        canvas.drawPath(glyphWork, slashPaint)
        slashPaint.xfermode = null
        canvas.restoreToCount(layer)
    }

    /** Hiosly 2 headphones: thick band, tall pill ear cups. */
    private fun drawIosHeadphones(canvas: Canvas, x: Float, top: Float, k: Float) {
        glyphStroke.strokeWidth = 2.9f * k
        glyphWork.reset()
        glyphWork.moveTo(x + 3.6f * k, top + 15.5f * k)
        glyphWork.lineTo(x + 3.6f * k, top + 12.0f * k)
        glyphWork.arcTo(glyphRect.apply { set(x + 3.6f * k, top + 2.6f * k, x + 20.4f * k, top + 19.0f * k) }, 180f, 180f, false)
        glyphWork.lineTo(x + 20.4f * k, top + 15.5f * k)
        canvas.drawPath(glyphWork, glyphStroke)
        canvas.drawRoundRect(x + 0.6f * k, top + 12.6f * k, x + 7.0f * k, top + 22.4f * k, 3.2f * k, 3.2f * k, shapePaint)
        canvas.drawRoundRect(x + 17.0f * k, top + 12.6f * k, x + 23.4f * k, top + 22.4f * k, 3.2f * k, 3.2f * k, shapePaint)
    }

    /** Rotation lock: ring with an arrow head, padlock inside. */
    private fun drawRotationLock(canvas: Canvas, x: Float, top: Float, k: Float) {
        glyphStroke.strokeWidth = 2.1f * k
        glyphWork.reset()
        glyphWork.arcTo(glyphRect.apply { set(x + 2.6f * k, top + 2.6f * k, x + 21.4f * k, top + 21.4f * k) }, -60f, 310f, true)
        canvas.drawPath(glyphWork, glyphStroke)
        // arrow head at the start of the gap (upper right)
        glyphWork.reset()
        glyphWork.moveTo(x + 17.2f * k, top + 0.8f * k)
        glyphWork.lineTo(x + 21.8f * k, top + 3.0f * k)
        glyphWork.lineTo(x + 17.0f * k, top + 6.2f * k)
        glyphWork.close()
        canvas.drawPath(glyphWork, shapePaint)
        // padlock
        canvas.drawRoundRect(x + 8.0f * k, top + 11.0f * k, x + 16.0f * k, top + 17.2f * k, 1.5f * k, 1.5f * k, shapePaint)
        glyphStroke.strokeWidth = 1.7f * k
        glyphWork.reset()
        glyphWork.moveTo(x + 9.6f * k, top + 11.0f * k)
        glyphWork.lineTo(x + 9.6f * k, top + 9.6f * k)
        glyphWork.arcTo(glyphRect.apply { set(x + 9.6f * k, top + 6.8f * k, x + 14.4f * k, top + 12.4f * k) }, 180f, 180f, false)
        glyphWork.lineTo(x + 14.4f * k, top + 11.0f * k)
        canvas.drawPath(glyphWork, glyphStroke)
    }

    // ---------------------------------------------------------------- service status pills (replace the clock)

    private fun servicePill(): Int {
        if (islandOn) return PILL_NONE
        return serviceKind()
    }

    private fun serviceKind(): Int {
        val st = state
        if (!prefs.showService) return PILL_NONE
        return when {
            st.screenRecording || recordingActive -> PILL_RECORD
            st.callActive -> PILL_CALL
            st.faceTime -> PILL_FACETIME
            st.sharePlay -> PILL_SHAREPLAY
            st.cameraActive -> PILL_CAMERA
            st.micActive -> PILL_MIC
            st.navigation || navigationActive -> PILL_NAV
            else -> PILL_NONE
        }
    }

    private val carrierName: String by lazy {
        (context.getSystemService(Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager)
            ?.networkOperatorName?.takeIf { it.isNotBlank() } ?: "Carrier"
    }

    /** Classic no-notch iOS bar: signal, carrier, Wi-Fi | clock | percentage, battery. Services tint the whole bar. */
    private fun drawIosOld(canvas: Canvas) {
        val st = state
        val service = serviceKind()
        val normalInk = color
        if (service != PILL_NONE) {
            canvas.drawColor(when (service) {
                PILL_RECORD, PILL_MIC -> Color.rgb(255, 59, 48)
                PILL_NAV -> Color.rgb(0, 122, 255)
                PILL_SHAREPLAY -> Color.rgb(88, 86, 214)
                else -> Color.rgb(52, 199, 89)
            })
            color = Color.WHITE
        }
        val d = density * prefs.scale
        val cy = height / 2f + prefs.verticalOffset * density
        val pad = prefs.sidePadding * density
        netPaint.color = color
        netPaint.textSize = 12f * d
        netPaint.typeface = font(500)
        netPaint.getTextBounds("0", 0, 1, bounds)
        val baseline = cy + bounds.height() / 2f
        shapePaint.style = Paint.Style.FILL

        // Left group
        var x = pad + shiftL
        if (st.airplane) {
            drawAirplaneGlyph(canvas, x, cy, 13f * d)
            x += 17f * d
        } else {
            if (prefs.showSignal) {
                for (i in 0..3) {
                    shapePaint.color = if (i < st.signalLevel) color else ColorUtils.setAlphaComponent(color, Metrics.INACTIVE_ALPHA)
                    val h = (4f + 2f * i) * d
                    val l = x + i * 4.7f * d
                    canvas.drawRoundRect(l, cy + 5f * d - h, l + 3f * d, cy + 5f * d, d * 0.7f, d * 0.7f, shapePaint)
                }
                x += 21f * d
            }
            canvas.drawText(carrierName, x, baseline, netPaint)
            x += netPaint.measureText(carrierName) + 5f * d
        }
        if (prefs.showWifi && st.wifiConnected) {
            rightScale = prefs.scale
            drawWifi(canvas, x, cy, st.wifiLevel)
        }

        // Centre clock
        val time = if (android.text.format.DateFormat.is24HourFormat(context)) st.time else {
            val suffix = if (java.util.Calendar.getInstance().get(java.util.Calendar.AM_PM) == java.util.Calendar.AM) "AM" else "PM"
            st.time + " " + suffix
        }
        netPaint.typeface = font(600)
        canvas.drawText(time, (width - netPaint.measureText(time)) / 2f, baseline, netPaint)

        // Right group: outline, inset fill, nub, then the percentage outside
        var right = width - pad + shiftR
        if (prefs.showBattery) {
            val p = st.batteryPercent.coerceIn(0, 100)
            val l = right - 25f * d
            val bodyRight = right - 2.5f * d
            glyphStroke.color = ColorUtils.setAlphaComponent(color, 110)
            glyphStroke.strokeWidth = d
            canvas.drawRoundRect(l, cy - 5.5f * d, bodyRight, cy + 5.5f * d, 2.6f * d, 2.6f * d, glyphStroke)
            shapePaint.color = ColorUtils.setAlphaComponent(color, 110)
            canvas.drawRoundRect(bodyRight + d, cy - 2f * d, right, cy + 2f * d, d, d, shapePaint)
            shapePaint.color = when {
                service != PILL_NONE -> color
                st.charging -> Color.rgb(52, 199, 89)
                p <= 20 -> Color.rgb(255, 59, 48)
                st.powerSave -> Color.rgb(255, 204, 0)
                else -> color
            }
            val fillLeft = l + 2f * d
            canvas.drawRoundRect(fillLeft, cy - 3.5f * d, fillLeft + (bodyRight - 2f * d - fillLeft) * p / 100f, cy + 3.5f * d, 1.3f * d, 1.3f * d, shapePaint)
            netPaint.typeface = font(500)
            val text = "$p%"
            right = l - 4f * d
            canvas.drawText(text, right - netPaint.measureText(text), baseline, netPaint)
        }
        color = normalInk
    }

    /** Space between the clock digits and each end of the capsule. */
    private fun pillPad(): Float = cdp(Metrics.CLOCK_TEXT * 0.5f)

    /** Capsule around a clock starting at [x]; never closer than 2dp to the screen edge. */
    private fun pillLeft(x: Float): Float = max(2f * density, x - pillPad())

    private fun drawServicePill(canvas: Canvas, x: Float, cy: Float, kind: Int) {
        val textW = clockPaint.measureText(state.time)
        val left = pillLeft(x)
        val h = cdp(Metrics.CLOCK_TEXT) * 1.4f
        val top = cy - h / 2f
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = when (kind) {
            PILL_RECORD -> Metrics.RED
            PILL_MIC -> Metrics.ORANGE
            PILL_NAV -> Metrics.BLUE
            else -> Metrics.GREEN
        }
        canvas.drawRoundRect(left, top, left + textW + pillPad() * 2f, top + h, h / 2f, h / 2f, shapePaint)
        // Same clock font and size, white on the coloured capsule.
        clockPaint.color = Color.WHITE
        canvas.drawText(state.time, left + pillPad(), cy + bounds.height() / 2f, clockPaint)
        clockPaint.color = color
        shapePaint.color = color
    }

    /**
     * Cellular signal for every stage of the morph: bars (or iOS dotted columns) -> a row of dots -> dots on the ring's gap.
     *
     * Precision rules:
     *  - at rest the columns are snapped to whole pixels, so all four have the same width and the same step, and
     *    share one dead-straight baseline (no column looks blurrier or lower than its neighbour);
     *  - iOS columns grow in EQUAL steps (see [Metrics.SIG_COL_H]), so the tops form a straight diagonal;
     *  - in Duo the dots sit on the ring at equal angles, mirrored around the bottom of the ring.
     */
    private fun drawSignal(canvas: Canvas, sigRight: Float, cy: Float, a: Float, m: Float, wifiCx: Float, ringR: Float, level: Int) {
        val barW = u(Metrics.BAR_W)
        val barGap = u(Metrics.BAR_GAP)
        val dotD = u(Metrics.SIG_DOT)
        val dotGap = u(Metrics.SIG_DOT_GAP)
        val ringDot = u(Metrics.DUO_DOT)
        val snap = a <= 0f && m <= 0f
        // 0..1: how much the dots have given way to the earbud battery arc (Duo only).
        val arcV = ease(headArcT.value(frameNow)) * m
        fun sx(v: Float) = if (snap) Math.round(v).toFloat() else v

        val w = sx(lerp(barW, dotD, a))
        val step = sx(lerp(barW + barGap, dotD + dotGap, a))
        val left = sx(sigRight - (3f * step + w))
        val bottom = sx(lerp(cy + u(Metrics.SIG_COL_H.last()) / 2f, cy + u(7f) + dotD / 2f, a))
        val dim = ColorUtils.setAlphaComponent(color, Metrics.INACTIVE_ALPHA)
        val ios = prefs.signalStyle == 1
        shapePaint.style = Paint.Style.FILL
        for (i in 0 until 4) {
            shapePaint.color = if (i < level) color else dim
            val x = left + i * step
            if (m > 0f) {
                if (arcV >= 0.99f) continue
                shapePaint.color = ColorUtils.setAlphaComponent(shapePaint.color, (Color.alpha(shapePaint.color) * (1f - arcV)).toInt())
                // one dot per bar travelling to its place on the ring (leftmost bar = lower-left dot)
                val h = if (ios) w else lerp(Metrics.BAR_HEIGHTS[i] * u(1f), dotD, a)
                val cxN = x + w / 2f
                val cyN = bottom - h / 2f
                // while the arc forms, the dots slide toward the bottom of the ring and melt into it
                val ang = Math.toRadians(lerp(Metrics.DUO_DOT_ANGLES[i], DuoRingGeometry.BOTTOM, arcV).toDouble())
                val cxD = wifiCx + (ringR * cos(ang)).toFloat()
                val cyD = cy + (ringR * sin(ang)).toFloat()
                val ww = lerp(w, ringDot, m)
                val hh = lerp(h, ringDot, m)
                val px = lerp(cxN, cxD, m)
                val py = lerp(cyN, cyD, m)
                val r = min(ww, hh) / 2f
                canvas.drawRoundRect(px - ww / 2f, py - hh / 2f, px + ww / 2f, py + hh / 2f, r, r, shapePaint)
            } else if (ios) {
                // iOS reference: every column is a dot with a segment above it; the segment grows with the column.
                canvas.drawRoundRect(x, bottom - w, x + w, bottom, w / 2f, w / 2f, shapePaint)
                val segGap = sx(u(Metrics.SIG_SEG_GAP))
                val topH = (sx(u(Metrics.SIG_COL_H[i])) - sx(barW) - segGap) * (1f - a)
                if (topH > 0.5f) {
                    val topBottom = bottom - w - segGap * (1f - a)
                    val r = min(w / 2f, topH / 2f)
                    canvas.drawRoundRect(x, topBottom - topH, x + w, topBottom, r, r, shapePaint)
                }
            } else {
                val h = lerp(u(Metrics.BAR_HEIGHTS[i]), dotD, a)
                val r = lerp(min(u(Metrics.BAR_RADIUS), barW / 2f), w / 2f, a)
                canvas.drawRoundRect(x, bottom - sx(h), x + w, bottom, r, r, shapePaint)
            }
        }
    }

    /**
     * The battery as a stroked polyline, morphed in polar space around the Wi-Fi centre from a vertical bar into the arc.
     *
     * Once the ring has formed it behaves like the iOS Duo reference:
     *  - an opening at the top holds the bolt / plug / percentage (see [drawRingTop]);
     *  - the arc is green while charging, red under 20%, otherwise the status bar ink;
     *  - the part that is not charged stays as a faint track;
     *  - while charging a light shine travels around the filled part.
     */
    private fun drawBatteryRing(
        canvas: Canvas, wx: Float, cy: Float, lineCx: Float, lineW: Float, bh: Float,
        m: Float, ringR: Float, ringStroke: Float,
    ) {
        val now = frameNow
        val chg = chargeT.value(now).coerceIn(0f, 1f)
        val pct = percentT.value(now).coerceIn(0f, 100f)
        val gap = Metrics.DUO_TOP_GAP * ease((m - 0.7f) / 0.3f)
        val total = DuoRingGeometry.total(gap)
        val leftLen = DuoRingGeometry.leftLength(gap)
        val fillLen = DuoRingGeometry.fillLength(pct, gap, Metrics.DUO_MIN_SWEEP)
        val startA = DuoRingGeometry.START
        val w = lerp(lineW, ringStroke, m)
        val half = max(0f, (bh - w) / 2f)

        // ink -> red below 20% (smoothly, because pct itself is animated) -> green while charging
        val low = ((21f - pct) / 2f).coerceIn(0f, 1f)
        val idle = argb.evaluate(low, color, Metrics.LOW_RED) as Int
        val col = argb.evaluate(chg, idle, Metrics.CHARGING_GREEN) as Int

        // Faint track for the part of the ring that is not charged, so a lower percentage visibly shortens the arc.
        arcRect.set(wx - ringR, cy - ringR, wx + ringR, cy + ringR)
        if (total - fillLen > 2f && m > 0.05f) {
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeCap = Paint.Cap.ROUND
            shapePaint.strokeWidth = ringStroke
            shapePaint.color = ColorUtils.setAlphaComponent(color, (70 * m).toInt())
            if (fillLen < leftLen) canvas.drawArc(arcRect, startA + fillLen, leftLen - fillLen, false, shapePaint)
            val s0 = max(fillLen, leftLen)
            if (total > s0) canvas.drawArc(arcRect, startA + s0 + gap, total - s0, false, shapePaint)
        }

        // The filled part: a polyline that morphs from the vertical bar into the arc. When it crosses the top opening
        // it is cut exactly at both edges of the opening, so it lines up with the track.
        arcPath.reset()
        var caps = 0
        fun cap(x: Float, y: Float) { capPoints[caps * 2] = x; capPoints[caps * 2 + 1] = y; caps++ }
        val dx = lineCx - wx
        fun pointAt(s: Float, after: Boolean) {
            val bx = dx
            val by = (cy - half + s * 2f * half) - cy
            val rl = hypot(bx, by)
            val thl = Math.toDegrees(atan2(by, bx).toDouble()).toFloat() + 360f
            val u = s * fillLen
            val ang = startA + u + if (after) gap else 0f
            val r = lerp(rl, ringR, m)
            val th = lerp(thl, ang, m)
            val rad = Math.toRadians(th.toDouble())
            ringPoint[0] = wx + (r * cos(rad)).toFloat()
            ringPoint[1] = cy + (r * sin(rad)).toFloat()
        }
        val sCross = if (gap > 0f && fillLen > leftLen) leftLen / fillLen else 2f
        var crossed = false
        val n = 64
        for (k in 0..n) {
            val s = k / n.toFloat()
            if (!crossed && s >= sCross) {
                pointAt(sCross, false); arcPath.lineTo(ringPoint[0], ringPoint[1]); cap(ringPoint[0], ringPoint[1])
                pointAt(sCross, true); arcPath.moveTo(ringPoint[0], ringPoint[1]); cap(ringPoint[0], ringPoint[1])
                crossed = true
            }
            pointAt(s, crossed)
            if (k == 0) { arcPath.moveTo(ringPoint[0], ringPoint[1]); cap(ringPoint[0], ringPoint[1]) }
            else arcPath.lineTo(ringPoint[0], ringPoint[1])
            if (k == n) cap(ringPoint[0], ringPoint[1])
        }
        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeCap = Paint.Cap.ROUND
        shapePaint.strokeJoin = Paint.Join.ROUND
        shapePaint.strokeWidth = w
        shapePaint.color = col
        canvas.drawPath(arcPath, shapePaint)
        // Blunt, fully round ends: a filled circle of half the stroke width on every end, so the tips can never
        // look pointed or cut off (a polyline's own cap is only as round as its first and last segment).
        shapePaint.style = Paint.Style.FILL
        for (i in 0 until caps) canvas.drawCircle(capPoints[i * 2], capPoints[i * 2 + 1], w / 2f, shapePaint)

        // Charging shine: a short light trail that travels along the filled arc, then rests until the next round.
        if (m >= 0.999f && chg > 0.7f && pct < 100f) {
            val t = now - sweepOrigin
            val phase = if (t < 0L) 1f else (t % Metrics.SWEEP_CYCLE_MS).toFloat() / Metrics.SWEEP_CYCLE_MS
            if (phase < Metrics.SWEEP_ACTIVE) {
                val sp = ease(phase / Metrics.SWEEP_ACTIVE)
                val trail = Metrics.SWEEP_TRAIL
                val head = sp * (fillLen + trail)
                val slices = 10
                val sl = trail / slices
                shapePaint.style = Paint.Style.STROKE
                shapePaint.strokeCap = Paint.Cap.BUTT
                shapePaint.strokeWidth = ringStroke * 0.98f
                for (i in 0 until slices) {
                    var u0 = head - (i + 1) * sl
                    var u1 = head - i * sl
                    if (u0 < leftLen && u1 > leftLen) u1 = leftLen   // never paint into the opening
                    u0 = max(u0, 0f); u1 = min(u1, fillLen)
                    if (u1 - u0 < 0.05f) continue
                    val alpha = (200 * (1f - i / slices.toFloat()) * chg).toInt()
                    shapePaint.color = Color.argb(alpha, 215, 255, 225)
                    canvas.drawArc(arcRect, DuoRingGeometry.angleAt(u0, gap), u1 - u0 + 0.4f, false, shapePaint)
                }
            }
        }

        shapePaint.style = Paint.Style.FILL
        shapePaint.strokeCap = Paint.Cap.BUTT
        shapePaint.strokeJoin = Paint.Join.MITER
        shapePaint.strokeWidth = 0f
    }

    /**
     * The opening at the top of the ring. Charging: a bolt that pops in (and turns into a plug once the battery is full).
     * On battery: the percentage, counting smoothly as it changes.
     */
    private fun drawRingTop(canvas: Canvas, wx: Float, cy: Float, ringR: Float, m: Float) {
        val vis = ease((m - 0.85f) / 0.15f)
        if (vis <= 0f) return
        val now = frameNow
        val chgRaw = chargeT.value(now)            // may overshoot above 1: that is the "pop" of the bolt
        val chg = chgRaw.coerceIn(0f, 1f)
        val full = fullT.value(now).coerceIn(0f, 1f)
        val topCy = cy - ringR
        val h = u(Metrics.TOP_ICON_H)

        if (chg > 0.02f) {
            val a = vis * chg
            val pop = 0.55f + 0.45f * chgRaw
            if (full < 0.99f) drawBoltCentered(canvas, wx, topCy, h * pop * (1f - 0.3f * full), a * (1f - full))
            if (full > 0.01f) drawPlug(canvas, wx, topCy, h * pop * (0.7f + 0.3f * full), a * full)
        }

        val numA = (1f - chg) * vis
        if (numA > 0.02f) {
            val text = percentT.value(now).roundToInt().coerceIn(0, 100).toString()
            ringTextPaint.typeface = font(700)
            ringTextPaint.textSize = u(if (text.length >= 3) 9.8f else 12.5f)
            ringTextPaint.color = ColorUtils.setAlphaComponent(color, (Color.alpha(color) * numA).toInt())
            ringTextPaint.getTextBounds("0", 0, 1, bounds)
            val sc = 0.75f + 0.25f * (1f - chg)
            canvas.save()
            canvas.scale(sc, sc, wx, topCy)
            canvas.drawText(text, wx, topCy + bounds.height() / 2f, ringTextPaint)
            canvas.restore()
        }
    }

    /** Earbud battery along the bottom of the ring: it grows out of the signal dots and fills from the left. */
    private fun drawHeadsetArc(canvas: Canvas, wx: Float, cy: Float, ringR: Float, stroke: Float, m: Float) {
        val now = frameNow
        val open = ease(headArcT.value(now)) * ease((m - 0.6f) / 0.4f)
        if (open <= 0.01f) return
        val (fillStart, fillSweep) = DuoRingGeometry.headsetFill(headFillT.value(now), open)
        val trackSweep = DuoRingGeometry.HEADSET_SWEEP * open
        arcRect.set(wx - ringR, cy - ringR, wx + ringR, cy + ringR)
        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeCap = Paint.Cap.ROUND
        shapePaint.strokeWidth = stroke
        shapePaint.color = ColorUtils.setAlphaComponent(color, (70 * open).toInt())
        canvas.drawArc(arcRect, DuoRingGeometry.BOTTOM - trackSweep / 2f, trackSweep, false, shapePaint)
        shapePaint.color = ColorUtils.setAlphaComponent(Metrics.HEADSET_BLUE, (255 * open).toInt())
        canvas.drawArc(arcRect, fillStart, max(fillSweep, 0.1f), false, shapePaint)
        shapePaint.style = Paint.Style.FILL
        shapePaint.strokeCap = Paint.Cap.BUTT
        shapePaint.strokeWidth = 0f
    }

    /** Simple earbuds glyph (two round heads with stems), [size] is its height. */
    private fun drawBuds(canvas: Canvas, cx: Float, cy: Float, size: Float, alpha: Float) {
        if (alpha <= 0.01f) return
        val k = size / 22f
        val a = alpha.coerceIn(0f, 1f)
        shapePaint.style = Paint.Style.FILL
        for (sign in intArrayOf(-1, 1)) {
            val hx = cx + sign * 5.4f * k
            val hy = cy - 4.2f * k
            val sx = cx + sign * 3.7f * k
            shapePaint.color = ColorUtils.setAlphaComponent(Metrics.HEADSET_BLUE, (255 * a).toInt())
            canvas.drawCircle(hx, hy, 5.0f * k, shapePaint)
            canvas.drawRoundRect(sx - 1.6f * k, hy, sx + 1.6f * k, cy + 10f * k, 1.6f * k, 1.6f * k, shapePaint)
            shapePaint.color = ColorUtils.setAlphaComponent(Color.WHITE, (115 * a).toInt())
            canvas.drawCircle(hx + sign * 0.9f * k, hy - 0.4f * k, 2.1f * k, shapePaint)
        }
    }

    /** Bolt centred on ([cx], [cy]) with height [h]. */
    private fun drawBoltCentered(canvas: Canvas, cx: Float, cy: Float, h: Float, alpha: Float) {
        if (alpha <= 0.01f || h <= 0f) return
        val w = h * 0.58f
        val left = cx - w / 2f
        val top = cy - h / 2f
        boltWork.reset()
        boltWork.moveTo(left + w * 0.62f, top)
        boltWork.lineTo(left, top + h * 0.58f)
        boltWork.lineTo(left + w * 0.45f, top + h * 0.58f)
        boltWork.lineTo(left + w * 0.30f, top + h)
        boltWork.lineTo(left + w, top + h * 0.40f)
        boltWork.lineTo(left + w * 0.55f, top + h * 0.40f)
        boltWork.close()
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = ColorUtils.setAlphaComponent(color, (Color.alpha(color) * alpha.coerceIn(0f, 1f)).toInt())
        canvas.drawPath(boltWork, shapePaint)
    }

    /** Power plug (two prongs, body, cable) centred on ([cx], [cy]) with height [h]: what the bolt becomes at 100%. */
    private fun drawPlug(canvas: Canvas, cx: Float, cy: Float, h: Float, alpha: Float) {
        if (alpha <= 0.01f || h <= 0f) return
        val w = h * 0.66f
        val top = cy - h / 2f
        val prongW = w * 0.19f
        val prongH = h * 0.32f
        val prongDx = w * 0.24f
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = ColorUtils.setAlphaComponent(color, (Color.alpha(color) * alpha.coerceIn(0f, 1f)).toInt())
        for (sign in intArrayOf(-1, 1)) {
            val px = cx + sign * prongDx
            canvas.drawRoundRect(px - prongW / 2f, top, px + prongW / 2f, top + prongH, prongW / 2f, prongW / 2f, shapePaint)
        }
        val bodyTop = top + prongH * 0.55f
        val bodyH = h * 0.46f
        canvas.drawRoundRect(cx - w / 2f, bodyTop, cx + w / 2f, bodyTop + bodyH, w * 0.28f, w * 0.28f, shapePaint)
        canvas.drawRoundRect(cx - w * 0.12f, bodyTop + bodyH * 0.7f, cx + w * 0.12f, cy + h / 2f, w * 0.12f, w * 0.12f, shapePaint)
    }

    private fun drawWifi(canvas: Canvas, left: Float, cy: Float, level: Int) {
        if (prefs.wifiStyle == 1) drawWifiIos(canvas, left + u(Metrics.WIFI_W) / 2f, cy, level)
        else if (prefs.wifiStyle == 2) drawWifiLiquid(canvas, left + u(Metrics.WIFI_W) / 2f, cy, level)
        else drawWifiGlyph(canvas, left, cy, level)
    }

    /**
     * "Hiosly 2" Wi-Fi: the shape of the Control Center icon (small rounded wedge, two round-capped arcs with even
     * air between them), with the same stroke thickness as "Hiosly 1".
     */
    private fun drawWifiIos(canvas: Canvas, cx: Float, cy: Float, level: Int) {
        val apexY = cy + u(Metrics.WIFI_H) / 2f
        val stroke = u(Metrics.WIFI_STROKE)
        val gap = u(Metrics.WIFI_GAP)
        val wedgeR = u(Metrics.WIFI_WEDGE)
        val soften = u(2.4f)
        val dim = ColorUtils.setAlphaComponent(color, Metrics.INACTIVE_ALPHA)
        val start = 270f - 39f
        val sweep = 78f

        val r = wedgeR - soften / 2f
        wifiRect.set(cx - r, apexY - r, cx + r, apexY + r)
        wifiPath.reset()
        wifiPath.moveTo(cx, apexY)
        wifiPath.arcTo(wifiRect, start, sweep, false)
        wifiPath.close()
        shapePaint.style = Paint.Style.FILL_AND_STROKE
        shapePaint.strokeWidth = soften
        shapePaint.strokeJoin = Paint.Join.ROUND
        shapePaint.color = if (level >= 1) color else dim
        canvas.drawPath(wifiPath, shapePaint)

        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeCap = Paint.Cap.ROUND
        shapePaint.strokeWidth = stroke
        for (i in 1..2) {
            val mid = wedgeR + gap * i + stroke * (i - 0.5f)
            shapePaint.color = if (level >= i + 1) color else dim
            wifiRect.set(cx - mid, apexY - mid, cx + mid, apexY + mid)
            canvas.drawArc(wifiRect, start, sweep, false, shapePaint)
        }
        shapePaint.style = Paint.Style.FILL
        shapePaint.strokeCap = Paint.Cap.BUTT
        shapePaint.strokeJoin = Paint.Join.MITER
        shapePaint.strokeWidth = 0f
    }

    /** "Hiosly 3" Wi-Fi, measured from the reference video: thick wide arcs (47 degrees), narrow gaps, small wedge. */
    private fun drawWifiLiquid(canvas: Canvas, cx: Float, cy: Float, level: Int) {
        val apexY = cy + u(Metrics.WIFI_H) / 2f
        val stroke = u(Metrics.WIFI_STROKE)
        val gap = u(Metrics.WIFI_GAP)
        val wedgeR = u(Metrics.WIFI_WEDGE)
        val soften = u(2.4f)
        val dim = ColorUtils.setAlphaComponent(color, Metrics.INACTIVE_ALPHA)
        val start = 270f - 47f
        val sweep = 94f

        val r = wedgeR - soften / 2f
        wifiRect.set(cx - r, apexY - r, cx + r, apexY + r)
        wifiPath.reset()
        wifiPath.moveTo(cx, apexY)
        wifiPath.arcTo(wifiRect, start, sweep, false)
        wifiPath.close()
        shapePaint.style = Paint.Style.FILL_AND_STROKE
        shapePaint.strokeWidth = soften
        shapePaint.strokeJoin = Paint.Join.ROUND
        shapePaint.color = if (level >= 1) color else dim
        canvas.drawPath(wifiPath, shapePaint)

        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeCap = Paint.Cap.ROUND
        shapePaint.strokeWidth = stroke
        for (i in 1..2) {
            val mid = wedgeR + gap * i + stroke * (i - 0.5f)
            shapePaint.color = if (level >= i + 1) color else dim
            wifiRect.set(cx - mid, apexY - mid, cx + mid, apexY + mid)
            // Round caps add to the arc, so trim the sweep to keep the measured width.
            val cap = Math.toDegrees((stroke / 2f / mid).toDouble()).toFloat() * 0.6f
            canvas.drawArc(wifiRect, start + cap, sweep - cap * 2f, false, shapePaint)
        }
        shapePaint.style = Paint.Style.FILL
        shapePaint.strokeCap = Paint.Cap.BUTT
        shapePaint.strokeJoin = Paint.Join.MITER
        shapePaint.strokeWidth = 0f
    }

    /** Fan with a filled wedge and two thick round-capped arcs, all concentric on the bottom apex. */
    private fun drawWifiGlyph(canvas: Canvas, left: Float, cy: Float, level: Int) {
        val cx = left + u(Metrics.WIFI_W) / 2f
        val apexY = cy + u(Metrics.WIFI_H) / 2f
        val stroke = u(Metrics.WIFI_STROKE)
        val gap = u(Metrics.WIFI_GAP)
        val wedgeR = u(Metrics.WIFI_WEDGE)
        val dim = ColorUtils.setAlphaComponent(color, Metrics.INACTIVE_ALPHA)
        val start = 270f - Metrics.WIFI_HALF_ANGLE
        val sweep = Metrics.WIFI_HALF_ANGLE * 2f

        // Wedge: slightly inset and stroked with a round join so the tip is softly rounded.
        val soften = u(2.4f)
        val r = wedgeR - soften / 2f
        wifiRect.set(cx - r, apexY - r, cx + r, apexY + r)
        wifiPath.reset()
        wifiPath.moveTo(cx, apexY)
        wifiPath.arcTo(wifiRect, start, sweep, false)
        wifiPath.close()
        shapePaint.style = Paint.Style.FILL_AND_STROKE
        shapePaint.strokeWidth = soften
        shapePaint.strokeJoin = Paint.Join.ROUND
        shapePaint.color = if (level >= 1) color else dim
        canvas.drawPath(wifiPath, shapePaint)

        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeCap = Paint.Cap.ROUND
        shapePaint.strokeWidth = stroke
        for (i in 1..2) {
            val mid = wedgeR + gap * i + stroke * (i - 0.5f)
            shapePaint.color = if (level >= i + 1) color else dim
            wifiRect.set(cx - mid, apexY - mid, cx + mid, apexY + mid)
            canvas.drawArc(wifiRect, start, sweep, false, shapePaint)
        }
        shapePaint.style = Paint.Style.FILL
        shapePaint.strokeCap = Paint.Cap.BUTT
        shapePaint.strokeJoin = Paint.Join.MITER
        shapePaint.strokeWidth = 0f
    }

    /** [narrow] 0..1 is the first morph stage: the pill narrows toward a bar, its number fading out and the fill filling it. */
    private fun drawBatteryGlyph(canvas: Canvas, rect: RectF, percent: Int, charging: Boolean, narrow: Float = 0f) {
        if (prefs.batteryStyle == 5) { drawBattery6(canvas, rect, percent, charging, narrow); return }
        if (prefs.batteryStyle == 4) { drawBattery5(canvas, rect, percent, charging, narrow); return }
        if (prefs.batteryStyle == 3) { drawOutlineBattery(canvas, rect, percent, charging, narrow); return }
        if (prefs.batteryStyle == 2) { drawFigmaBattery(canvas, rect, percent, charging, narrow); return }
        val radius = min(u(Metrics.BATT_RADIUS), rect.width() / 2f)
        val layer = canvas.saveLayer(rect.left - 1f, rect.top - 1f, rect.right + 1f, rect.bottom + 1f, null)
        clip.reset()
        clip.addRoundRect(rect, radius, radius, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clip)

        // Original design: opaque gray remainder. iOS design: the remainder is the same ink, translucent.
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = if (prefs.batteryStyle == 1) ColorUtils.setAlphaComponent(color, 92) else Metrics.EMPTY_GRAY
        canvas.drawRect(rect, shapePaint)

        val fill = lerp(percent.coerceIn(0, 100) / 100f, 1f, narrow)
        shapePaint.color = if (charging) Metrics.CHARGING_GREEN else color
        canvas.drawRect(rect.left, rect.top, rect.left + rect.width() * fill, rect.bottom, shapePaint)
        canvas.restore()

        // Percentage is a true transparent cut-out of the pill.
        val textAlpha = (1f - narrow * 2.2f).coerceIn(0f, 1f)
        if (textAlpha > 0f) {
            val text = percent.coerceIn(0, 100).toString()
            val size = if (prefs.batteryStyle == 1) (if (text.length >= 3) 23f else 31f) else (if (text.length >= 3) Metrics.BATT_TEXT_3 else Metrics.BATT_TEXT)
            batteryCutoutPaint.textSize = u(size)
            batteryCutoutPaint.alpha = (255 * textAlpha).toInt()
            batteryCutoutPaint.getTextBounds(text, 0, text.length, bounds)
            canvas.drawText(text, rect.centerX(), rect.centerY() + bounds.height() / 2f, batteryCutoutPaint)
        }
        canvas.restoreToCount(layer)
    }

    /**
     * One icon with everything inside (Figma "Battery Indicator"): number + bolt, green while charging, red at 20% or
     * less, yellow in power saver, grey remainder.
     */
    private fun drawFigmaBattery(canvas: Canvas, rect: RectF, percent: Int, charging: Boolean, narrow: Float) {
        val p = percent.coerceIn(0, 100)
        val radius = min(u(12f), rect.width() / 2f)
        val accent = when {
            charging -> Color.rgb(53, 193, 89)
            p <= 20 -> Color.rgb(255, 56, 48)
            state.powerSave -> Color.rgb(255, 196, 38)
            else -> color
        }
        val layer = canvas.saveLayer(rect.left - 1f, rect.top - 1f, rect.right + 1f, rect.bottom + 1f, null)
        clip.reset()
        clip.addRoundRect(rect, radius, radius, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clip)
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = Metrics.EMPTY_GRAY
        canvas.drawRect(rect, shapePaint)
        shapePaint.color = accent
        canvas.drawRect(rect.left, rect.top, rect.left + rect.width() * lerp(p / 100f, 1f, narrow), rect.bottom, shapePaint)
        canvas.restore()

        val textAlpha = (1f - narrow * 2.2f).coerceIn(0f, 1f)
        if (textAlpha > 0f) {
            val text = p.toString()
            // Normal state (ink-coloured fill): cut-out text. Coloured states: white text.
            val paint = if (accent == color) batteryCutoutPaint else figmaTextPaint
            paint.textSize = u(if (!charging) 30f else if (p >= 100) 22f else 28f)
            paint.alpha = (255 * textAlpha).toInt()
            paint.getTextBounds(text, 0, text.length, bounds)
            val boltW = if (charging) u(13f) else 0f
            val gap = if (charging) u(2f) else 0f
            val textW = bounds.width().toFloat()
            val start = rect.centerX() - (textW + gap + boltW) / 2f
            canvas.drawText(text, start - bounds.left + paint.measureText(text) / 2f, rect.centerY() - bounds.exactCenterY(), paint)
            if (charging) {
                val left = start + textW + gap
                val top = rect.centerY() - u(12f)
                val h = u(24f)
                boltWork.reset()
                boltWork.moveTo(left + boltW * 0.68f, top)
                boltWork.lineTo(left, top + h * 0.57f)
                boltWork.lineTo(left + boltW * 0.45f, top + h * 0.57f)
                boltWork.lineTo(left + boltW * 0.32f, top + h)
                boltWork.lineTo(left + boltW, top + h * 0.43f)
                boltWork.lineTo(left + boltW * 0.55f, top + h * 0.43f)
                boltWork.close()
                shapePaint.color = ColorUtils.setAlphaComponent(Color.WHITE, (255 * textAlpha).toInt())
                canvas.drawPath(boltWork, shapePaint)
            }
        }
        canvas.restoreToCount(layer)
    }

    /** Figma accent colour of the Hiosly 5 battery. */
    private fun accent5(percent: Int, charging: Boolean): Int = when {
        charging -> Color.rgb(53, 193, 89)
        percent <= 20 -> Color.rgb(255, 56, 48)
        state.powerSave -> Color.rgb(255, 196, 38)
        else -> color
    }

    /** Half-round tip of Hiosly 5: green while charging, ink when full, grey otherwise. */
    private fun drawNub5(canvas: Canvas, left: Float, cy: Float, w: Float, percent: Int, charging: Boolean, alpha: Float) {
        val h = u(Metrics.NUB5_H)
        val c = if (charging || percent >= 100) accent5(percent, charging) else Metrics.EMPTY_GRAY
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = ColorUtils.setAlphaComponent(c, (255 * alpha.coerceIn(0f, 1f)).toInt())
        canvas.drawArc(left - w, cy - h / 2f, left + w, cy + h / 2f, -90f, 180f, true, shapePaint)
    }

    /** Rounded body with iOS-style continuous corners. */
    private fun squircle(path: Path, r: RectF, radius: Float) {
        val e = min(radius * 1.528f, min(r.width(), r.height()) / 2f)
        val k = e * 0.36f
        path.reset()
        path.moveTo(r.left + e, r.top)
        path.lineTo(r.right - e, r.top)
        path.cubicTo(r.right - k, r.top, r.right, r.top + k, r.right, r.top + e)
        path.lineTo(r.right, r.bottom - e)
        path.cubicTo(r.right, r.bottom - k, r.right - k, r.bottom, r.right - e, r.bottom)
        path.lineTo(r.left + e, r.bottom)
        path.cubicTo(r.left + k, r.bottom, r.left, r.bottom - k, r.left, r.bottom - e)
        path.lineTo(r.left, r.top + e)
        path.cubicTo(r.left, r.top + k, r.left + k, r.top, r.left + e, r.top)
        path.close()
    }

    /** Warna isi Hiosly 6: hijau saat dicas, merah saat 20% ke bawah, kuning saat hemat daya. */
    private fun accent6(percent: Int, charging: Boolean): Int = when {
        charging -> Color.rgb(52, 199, 89)
        percent <= 20 -> Color.rgb(255, 59, 48)
        state.powerSave -> Color.rgb(255, 204, 0)
        else -> color
    }

    /** Hiosly 6 (gaya iOS 27): badan kapsul solid tanpa angka, sudut halus. */
    private fun drawBattery6(canvas: Canvas, rect: RectF, percent: Int, charging: Boolean, narrow: Float) {
        val p = percent.coerceIn(0, 100)
        val inset = min(u(1.5f), rect.height() / 8f)
        val l = rect.left
        val t = rect.top + inset
        val r = rect.right
        val b = rect.bottom - inset
        val e = min((b - t) * 0.42f, rect.width() / 2f)
        val k = e * 0.24f
        val body = Path().apply {
            moveTo(l + e, t)
            lineTo(r - e, t)
            cubicTo(r - k, t, r, t + k, r, t + e)
            lineTo(r, b - e)
            cubicTo(r, b - k, r - k, b, r - e, b)
            lineTo(l + e, b)
            cubicTo(l + k, b, l, b - k, l, b - e)
            lineTo(l, t + e)
            cubicTo(l, t + k, l + k, t, l + e, t)
            close()
        }
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = ColorUtils.setAlphaComponent(color, 92)
        canvas.drawPath(body, shapePaint)
        canvas.save()
        canvas.clipRect(l, t, l + rect.width() * lerp(p / 100f, 1f, narrow), b)
        shapePaint.color = accent6(p, charging)
        canvas.drawPath(body, shapePaint)
        canvas.restore()
    }

    /** Kutub Hiosly 6: setengah lingkaran (bentuk D) yang terpisah dari badan. */
    private fun drawNub6(canvas: Canvas, left: Float, cy: Float, width: Float, percent: Int, charging: Boolean, alpha: Float) {
        if (alpha <= 0f) return
        val full = percent >= 100
        val base = if (full) accent6(percent, charging) else color
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = ColorUtils.setAlphaComponent(base, ((if (full) 255 else 92) * alpha).toInt().coerceIn(0, 255))
        val h = u(Metrics.NUB6_H)
        canvas.drawArc(left - width, cy - h / 2f, left + width, cy + h / 2f, -90f, 180f, true, shapePaint)
    }

    /** Hiosly 5: traced from the Figma "Battery Indicator"; number + bolt are centred as one group. */
    private fun drawBattery5(canvas: Canvas, rect: RectF, percent: Int, charging: Boolean, narrow: Float) {
        val p = percent.coerceIn(0, 100)
        // Tidak dicas: isi putih supaya angka hitam terbaca.
        val accent = accent5(p, charging).let { if (!charging && it == color) Color.WHITE else it }
        val layer = canvas.saveLayer(rect.left - 1f, rect.top - 1f, rect.right + 1f, rect.bottom + 1f, null)
        val corner = min(u(12f), rect.width() / 2f) // same corner as Hoisly 3
        clip.reset()
        clip.addRoundRect(rect, corner, corner, Path.Direction.CW)
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = Metrics.EMPTY_GRAY
        canvas.drawPath(clip, shapePaint)
        canvas.save()
        canvas.clipRect(rect.left, rect.top, rect.left + rect.width() * lerp(p / 100f, 1f, narrow), rect.bottom)
        shapePaint.color = accent
        canvas.drawPath(clip, shapePaint)
        canvas.restore()

        val textAlpha = (1f - narrow * 2.2f).coerceIn(0f, 1f)
        if (textAlpha > 0f) {
            val text = p.toString()
            // Solid: putih saat dicas, hitam saat tidak dicas.
            val paint = figmaTextPaint
            paint.color = if (charging) Color.WHITE else Color.BLACK
            // Same typeface/weight as Hoisly 3 (sans-serif bold) so the digits are exactly as thick.
            val oldType = paint.typeface
            paint.textSize = u(if (!charging) 30f else if (p >= 100) 22f else 28f)
            paint.alpha = (255 * textAlpha).toInt()
            paint.getTextBounds(text, 0, text.length, bounds)
            val boltW = if (charging) u(12.4f) else 0f
            val gap = if (charging) u(7.6f) else 0f
            val total = bounds.width() + gap + boltW
            val start = rect.centerX() - total / 2f
            val cy = rect.centerY()
            canvas.save()
            // "100" + bolt is wider than the body: shrink the whole group so it stays centred.
            val fit = min(1f, (rect.width() - u(12f)) / total)
            canvas.scale(fit, fit, rect.centerX(), cy)
            canvas.drawText(text, start - bounds.left + paint.measureText(text) / 2f, cy - bounds.exactCenterY(), paint)
            if (charging) {
                val h = u(19.4f)
                val l = start + bounds.width() + gap
                val t = cy - h / 2f
                fun x(f: Float) = l + boltW * f
                fun y(f: Float) = t + h * f
                boltWork.reset()
                boltWork.moveTo(x(0.656f), y(0.014f))
                boltWork.quadTo(x(0.80f), y(-0.03f), x(0.753f), y(0.048f))
                boltWork.lineTo(x(0.538f), y(0.407f))
                boltWork.lineTo(x(0.945f), y(0.412f))
                boltWork.quadTo(x(1.03f), y(0.425f), x(0.978f), y(0.465f))
                boltWork.lineTo(x(0.36f), y(0.958f))
                boltWork.quadTo(x(0.21f), y(1.04f), x(0.244f), y(0.938f))
                boltWork.lineTo(x(0.441f), y(0.586f))
                boltWork.lineTo(x(0.045f), y(0.580f))
                boltWork.quadTo(x(-0.03f), y(0.568f), x(0.015f), y(0.524f))
                boltWork.close()
                canvas.drawPath(boltWork, paint)
            }
            canvas.restore()
            paint.typeface = oldType
            paint.color = Color.WHITE
        }
        canvas.restoreToCount(layer)
    }

    /** iOS "Status Bar Elements" battery: outline, inner fill (green / yellow / red) and a bolt over it. */
    private fun drawOutlineBattery(canvas: Canvas, rect: RectF, percent: Int, charging: Boolean, narrow: Float) {
        val p = percent.coerceIn(0, 100)
        val layer = canvas.saveLayer(rect.left - u(4f), rect.top - u(8f), rect.right + u(4f), rect.bottom + u(8f), null)
        val line = u(3f)
        glyphStroke.color = ColorUtils.setAlphaComponent(color, 110)
        glyphStroke.strokeWidth = line
        val r = min(u(11f), rect.width() / 2f)
        canvas.drawRoundRect(rect.left + line / 2f, rect.top + line / 2f, rect.right - line / 2f, rect.bottom - line / 2f, r, r, glyphStroke)
        val inset = min(u(5.5f), rect.width() / 4f)
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = when {
            charging -> Color.rgb(52, 199, 89)
            p <= 20 -> Color.rgb(255, 59, 48)
            state.powerSave -> Color.rgb(255, 204, 0)
            else -> color
        }
        val full = rect.width() - inset * 2f
        val right = rect.left + inset + max(u(4f), full * lerp(p / 100f, 1f, narrow))
        canvas.drawRoundRect(rect.left + inset, rect.top + inset, right, rect.bottom - inset, u(6f), u(6f), shapePaint)
        if (charging && narrow < 0.45f) {
            val h = u(42f)
            val w = u(23f)
            val left = rect.centerX() - w / 2f
            val top = rect.centerY() - h / 2f
            boltWork.reset()
            boltWork.moveTo(left + w * 0.68f, top)
            boltWork.lineTo(left, top + h * 0.57f)
            boltWork.lineTo(left + w * 0.45f, top + h * 0.57f)
            boltWork.lineTo(left + w * 0.32f, top + h)
            boltWork.lineTo(left + w, top + h * 0.43f)
            boltWork.lineTo(left + w * 0.55f, top + h * 0.43f)
            boltWork.close()
            slashPaint.xfermode = gapXfer
            slashPaint.color = Color.BLACK
            slashPaint.strokeWidth = u(7f)
            canvas.drawPath(boltWork, slashPaint)
            slashPaint.xfermode = null
            shapePaint.color = color
            canvas.drawPath(boltWork, shapePaint)
        }
        canvas.restoreToCount(layer)
    }

    private fun drawAirplaneGlyph(canvas: Canvas, left: Float, cy: Float, size: Float) {
        shapePaint.color = color
        planeMatrix.reset()
        // Point right, toward the battery at the far-right edge of the status bar.
        val ios = prefs.airplaneStyle >= 1
        if (!ios) planeMatrix.postRotate(90f, 12f, 12f)
        planeMatrix.postScale(size / 24f, size / 24f)
        planeMatrix.postTranslate(left, cy - size / 2f)
        planeWork.set(when (prefs.airplaneStyle) { 1 -> planeIosPath; 2 -> planeIosFatPath; else -> planePath })
        planeWork.transform(planeMatrix)
        canvas.drawPath(planeWork, shapePaint)
    }

    private fun drawBolt(canvas: Canvas, left: Float, cy: Float, alpha: Float = 1f) {
        val w = u(Metrics.BOLT_W)
        val h = u(Metrics.BOLT_H)
        val top = cy - h / 2f
        boltWork.reset()
        boltWork.moveTo(left + w * 0.62f, top)
        boltWork.lineTo(left, top + h * 0.58f)
        boltWork.lineTo(left + w * 0.45f, top + h * 0.58f)
        boltWork.lineTo(left + w * 0.30f, top + h)
        boltWork.lineTo(left + w, top + h * 0.40f)
        boltWork.lineTo(left + w * 0.55f, top + h * 0.40f)
        boltWork.close()
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = ColorUtils.setAlphaComponent(color, (255 * alpha.coerceIn(0f, 1f)).toInt())
        canvas.drawPath(boltWork, shapePaint)
    }

    /** Cached: loading a font resource inside onDraw ran on every frame and made scrolling stutter. */
    private val battery5Font: Typeface by lazy {
        com.hoisly.launcher.ui.theme.HoislyTypefaces.sfUi(context)
    }

    private fun font(weight: Int): Typeface = fontCache.getOrPut(weight) { loadFont(weight) }

    private fun loadFont(weight: Int): Typeface {
        // v139: every status bar weight uses SF UI Text Bold (Hoisly font).
        return com.hoisly.launcher.ui.theme.HoislyTypefaces.sfUi(context)
    }

    /**
     * Proportions measured from the iOS reference. Units are "battery height = 36"; [ICON_H] is the
     * battery height in dp. Signal (32), Wi-Fi (34) and battery (36) are therefore the same height.
     */
    private companion object {
        const val IND_BT = 0
        const val IND_ALARM = 1
        const val IND_LOC = 2
        const val IND_HP = 3
        const val IND_VPN = 4
        const val IND_ROT = 5
        const val IND_CAM = 6
        const val IND_MIC = 7
        const val PILL_NONE = 0
        const val PILL_CALL = 1
        const val PILL_FACETIME = 2
        const val PILL_SHAREPLAY = 3
        const val PILL_RECORD = 4
        const val PILL_NAV = 5
        const val PILL_CAMERA = 6
        const val PILL_MIC = 7
    }

    private object Metrics {
        val ORANGE = Color.rgb(255, 149, 0)
        val GREEN = Color.rgb(48, 209, 88)
        val RED = Color.rgb(255, 59, 48)
        val BLUE = Color.rgb(10, 132, 255)
        const val FALLBACK_HEIGHT = 28f
        const val CLOCK_TEXT = 16f
        const val BELL_BOX = 15f
        const val BELL_GAP = 3.5f
        /** Gap (clock dp) between the clock and the Duo group it was pulled next to. */
        const val CLOCK_DUO_GAP = 6f

        const val ICON_H = 12.5f
        const val ICON_GAP = 15.5f
        const val INACTIVE_ALPHA = 62

        // cellular bars: 8 wide, 5 apart, heights 12/18/25/32
        const val BAR_W = 8f
        const val BAR_GAP = 5f
        const val BAR_RADIUS = 3.2f
        val BAR_HEIGHTS = floatArrayOf(12f, 18f, 25f, 32f)

        // 4G/5G label shares the Wi-Fi slot; cap height stays below the signal height
        const val NET_TEXT = 33f

        // Wi-Fi fan
        const val WIFI_W = 46f
        const val WIFI_H = 34f
        const val WIFI_STROKE = 6.4f
        const val WIFI_GAP = 5.4f
        const val WIFI_WEDGE = 9.8f
        const val WIFI_HALF_ANGLE = 40f

        // battery
        const val BATT_W = 62f
        const val BATT_H = 36f
        const val BATT_RADIUS = 10f
        const val BATT_TEXT = 29f
        const val BATT_TEXT_3 = 22f
        const val BATT5_W = 65f
        const val NUB5_W = 4.15f
        const val NUB5_H = 13.8f
        const val NUB5_GAP = 1.5f
        const val BATT6_W = 65f
        const val NUB6_W = 4.5f
        const val NUB6_H = 12.5f
        const val NUB6_GAP = 3.1f
        const val NUB_W = 3.4f
        const val NUB_H = 8f
        const val NUB_GAP = 4f
        const val NUB_ALPHA = 125
        val EMPTY_GRAY = Color.rgb(132, 136, 144)
        val CHARGING_GREEN = Color.rgb(48, 209, 88)

        // bolt (charging)
        const val BOLT_W = 9f
        const val BOLT_GAP = 5f
        const val BOLT_H = 22f

        const val PLANE = 40f

        /** Box height of the small indicator glyphs (Bluetooth, alarm, VPN, location, headphones), in reference units. */
        const val GLYPH = 34f

        // orange activity dot
        const val DOT_R = 2.5f

        const val COLOR_ANIM_MS = 110L

        // signal dots (row stage) and the iOS dotted-column signal
        const val SIG_DOT = 6.5f
        const val SIG_DOT_GAP = 4.5f
        const val SIG_SEG_GAP = 3.6f
        // iOS dotted columns: total height of each column. Equal steps (+4) => the tops form a straight line
        // and the column 1 -> 2 -> 3 -> 4 rise is perfectly even. The tallest equals the old 32-unit signal height.
        val SIG_COL_H = floatArrayOf(20f, 24f, 28f, 32f)

        // iOS Duo ring: battery arc around the Wi-Fi, signal dots in its gap
        const val DUO_ANIM_MS = 2600L
        /** Stage 1 (battery narrows, signal -> dots) ends exactly where stage 2 (ring forms, dots travel) begins. */
        const val DUO_STAGE1_END = 0.30f
        const val DUO_R = 24f
        const val DUO_STROKE = 6.6f
        const val DUO_WIFI_SCALE = 0.56f
        const val DUO_DOT = 5.2f
        const val DUO_TOP_GAP = DuoRingGeometry.TOP_GAP
        /** Height of the bolt / plug in the opening at the top of the ring. */
        const val TOP_ICON_H = 13.5f
        const val BUDS_H = 22f
        val LOW_RED = Color.rgb(255, 95, 60)
        val HEADSET_BLUE = Color.rgb(10, 116, 222)
        /** Charging shine: one sweep around the arc every cycle, travelling for the first [SWEEP_ACTIVE] of it. */
        const val SWEEP_CYCLE_MS = 4800L
        const val SWEEP_ACTIVE = 0.5f
        const val SWEEP_TRAIL = 30f
        const val DUO_START = 155f
        const val DUO_SWEEP = 232f
        const val DUO_MIN_SWEEP = 22f
        // The four signal dots sit on the ring radius, mirrored around the bottom of the ring (90 deg, y points down),
        // with one constant angular step so the gaps between them are identical. Index 0 (weakest bar) is lower-left.
        const val DUO_DOT_CENTER = 90f
        const val DUO_DOT_STEP = 24f
        val DUO_DOT_ANGLES = FloatArray(4) { DUO_DOT_CENTER + (1.5f - it) * DUO_DOT_STEP }  // 126, 102, 78, 54
    }
}

/** A value that glides to a target over time. Read with [value]; asks for frames while [running]. */
private class Tween(initial: Float) {
    private var from = initial
    private var to = initial
    private var start = 0L
    private var duration = 0L
    private var interpolator: TimeInterpolator = EASE

    fun snap(v: Float) { from = v; to = v; duration = 0L }

    fun go(target: Float, durationMs: Long, animate: Boolean, delayMs: Long = 0L, interp: TimeInterpolator = EASE) {
        if (!animate) { snap(target); return }
        if (target == to) return
        val now = SystemClock.uptimeMillis()
        from = value(now)
        to = target
        start = now + delayMs
        duration = durationMs
        interpolator = interp
    }

    fun value(now: Long): Float {
        if (duration <= 0L) return to
        val t = (now - start).toFloat() / duration
        if (t <= 0f) return from
        if (t >= 1f) return to
        return from + (to - from) * interpolator.getInterpolation(t)
    }

    fun running(now: Long) = duration > 0L && now < start + duration

    private companion object {
        val EASE = AccelerateDecelerateInterpolator()
    }
}

/** Same silver as the lock-screen clock (SilverMid in LockScreenClock). */
private val STRIP_SILVER = Color.rgb(0xCD, 0xCF, 0xD4)
