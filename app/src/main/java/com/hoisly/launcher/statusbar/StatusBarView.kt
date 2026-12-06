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
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.PathParser
import com.hoisly.launcher.R
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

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
    private val mediumBold: Typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)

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
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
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
        clockPaint.typeface = when (if (value.duoMode) value.clockDuoWeight else value.clockWeight) {
            400 -> Typeface.create("sans-serif", Typeface.NORMAL)
            500 -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
            600 -> Typeface.create("sans-serif", Typeface.BOLD)
            else -> Typeface.create("sans-serif", Typeface.BOLD)
        }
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

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        com.akira.island.core.SwallowFx.listeners.add(swallowRedraw)
    }

    override fun onDetachedFromWindow() {
        com.akira.island.core.SwallowFx.listeners.remove(swallowRedraw)
        colorAnimator?.cancel()
        duoAnimator?.cancel()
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
        // Clock set and icon set never share a value. Only the icon set is blended (normal <-> duo) during the morph.
        val m = duoBlend(duoT)
        rightScale = lerp(prefs.scale, prefs.duoScale, m)
        // The clock has two sets as well (normal / Duo), blended the same way while the morph runs.
        clockScaleNow = lerp(prefs.clockScale, prefs.clockDuoScale, m)
        val clockCy = height / 2f + lerp(prefs.clockVerticalOffset, prefs.clockDuoVerticalOffset, m) * density
        val clockPad = prefs.clockPadding * density
        val rightCy = height / 2f + lerp(prefs.verticalOffset, prefs.duoVerticalOffset, m) * density
        val rightPad = lerp(prefs.sidePadding, prefs.duoPadding, m) * density
        // The island is widening: the clock side slides left and the icon side slides right, but never off the screen.
        val push = com.akira.island.core.SwallowFx.stretch.floatValue.coerceIn(0f, 1.2f) *
            com.akira.island.core.SwallowFx.STATUS_PUSH_DP * density
        drawRight(canvas, width - rightPad + minOf(push, (rightPad - 2f * density).coerceAtLeast(0f)), rightCy)
        // Clock: leading edge in the normal mode; in Duo it is pulled to the right until it sits right beside the
        // ring group (the left edge stays empty). Size / padding / offset stay on the clock's own set.
        val clockW = clockBlockWidth()
        // In Duo the clock's "side margin" is its distance to the ring (22 keeps the original spacing).
        val duoGap = (cdp(Metrics.CLOCK_DUO_GAP) + (prefs.clockDuoPadding - StatusBarPreferences.DEFAULT_SIDE_PADDING) * 0.5f * density)
            .coerceAtLeast(0f)
        val clockXDuo = duoGroupLeft - duoGap - clockW
        val clockX = lerp(clockPad, max(clockPad, clockXDuo), m)
        drawLeft(canvas, clockX - minOf(push, (clockX - 2f * density).coerceAtLeast(0f)), clockCy)
        scheduleFrames(frame)
    }

    /** Left edge of everything that is on the right in Duo (ring, indicators, label, airplane). Set by [drawRight]. */
    private var duoGroupLeft = 0f

    /** Width of clock + DND moon / muted bell, in the clock set's size. */
    private fun clockBlockWidth(): Float {
        clockPaint.textSize = cdp(Metrics.CLOCK_TEXT)
        val text = clockPaint.measureText(state.time)
        val afterClock = text + cdp(4f)
        if (state.doNotDisturb) return afterClock + cdp(12.5f)
        if (!prefs.showSilent || !state.silent) return text
        val box = cdp(Metrics.BELL_BOX)
        return afterClock + cdp(Metrics.BELL_GAP) - box * (4f / 24f) + box
    }

    private fun drawLeft(canvas: Canvas, x: Float, cy: Float) {
        clockPaint.color = color
        clockPaint.textSize = cdp(Metrics.CLOCK_TEXT)
        clockPaint.getTextBounds("0", 0, 1, bounds)

        // Clock stays at the leading edge. DND crescent sits immediately AFTER the clock,
        // matching the requested iOS placement. DND replaces the silent-bell glyph.
        val clockX = x
        canvas.drawText(state.time, clockX, cy + bounds.height() / 2f, clockPaint)
        val afterClock = clockX + clockPaint.measureText(state.time) + cdp(4f)
        if (state.doNotDisturb) {
            val moonSize = cdp(12.5f)
            drawDoNotDisturbMoon(canvas, afterClock, cy - moonSize / 2f, moonSize)
            return
        }
        if (!prefs.showSilent || !state.silent) return
        val box = cdp(Metrics.BELL_BOX)
        val left = afterClock + cdp(Metrics.BELL_GAP) - box * (4f / 24f)
        drawMutedBell(canvas, left, cy - box / 2f, box)
    }


    private fun drawDoNotDisturbMoon(canvas: Canvas, left: Float, top: Float, size: Float) {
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

        // ---- widths of every element
        val bw = u(Metrics.BATT_W)
        val bh = u(Metrics.BATT_H)
        val nubW = u(Metrics.NUB_W)
        val nubH = u(Metrics.NUB_H)
        val nubGap = u(Metrics.NUB_GAP)
        val boltW = if (st.charging) u(Metrics.BOLT_W) else 0f
        val boltGap = if (st.charging) u(Metrics.BOLT_GAP) else 0f
        val extras = nubGap + nubW + boltW + boltGap
        val bodyW = lerp(bw, stroke, a)
        val wBatt = if (prefs.showBattery) bodyW + extras * (1f - a) else 0f
        val battLeft = right - wBatt

        netPaint.textSize = u(13f)
        netPaint.typeface = mediumBold
        val inds = ArrayList<String>(4)
        if (prefs.showVpn && st.vpn) inds.add("VPN")
        // In Duo the earbuds sit inside the ring, so the "HP" text would only duplicate them.
        if (prefs.showHeadphones && st.headphones && !prefs.duoMode) inds.add("HP")
        if (prefs.showAlarm && st.alarm) inds.add("ALM")
        if (prefs.showBluetooth && st.bluetooth) inds.add("BT")
        var wInd = 0f
        for (l in inds) wInd += netPaint.measureText(l) + gap
        val dotR = rdp(Metrics.DOT_R)
        val dotW = if (showActivityDot) dotR * 2f + gap else 0f

        val showWifi = prefs.showWifi && st.wifiConnected
        val wifiW = u(Metrics.WIFI_W)
        val showLabel = prefs.showNetworkLabel && !st.airplane && st.networkLabel.isNotEmpty()
        netPaint.textSize = u(Metrics.NET_TEXT)
        netPaint.typeface = font(600)
        val labelTw = if (showLabel) netPaint.measureText(st.networkLabel) else 0f
        val labelW = if (showLabel) labelTw + gap else 0f

        val barW = u(Metrics.BAR_W)
        val barGap = u(Metrics.BAR_GAP)
        val dotD = u(Metrics.SIG_DOT)
        val dotGap = u(Metrics.SIG_DOT_GAP)
        val planeSize = u(Metrics.PLANE)
        val showSignal = prefs.showSignal && !st.airplane
        val headsetOn = prefs.showHeadphones && st.headphones
        val hasRing = prefs.showBattery || showWifi || showSignal || headsetOn

        // ---- positions: normal order (right to left) = battery, indicators, dot, Wi-Fi, label, signal.
        // Duo order = ring (battery + Wi-Fi + signal dots), indicators, dot, label, plane. Each x is blended by [m],
        // so every other icon (airplane, VPN, ...) glides in against the ring.
        val indRightN = battLeft - if (prefs.showBattery) gap else 0f
        val afterIndN = indRightN - wInd - dotW
        val wifiCxN = afterIndN - wifiW / 2f
        val labelRightN = afterIndN - if (showWifi) wifiW + gap else 0f
        val sigRightN = labelRightN - labelW

        val ringSlot = if (hasRing) ringW else 0f
        val indRightD = right - ringSlot - if (hasRing) gap else 0f
        val afterIndD = indRightD - wInd - dotW
        val wifiCxD = right - ringW / 2f
        val labelRightD = afterIndD
        val sigRightD = labelRightD - labelW
        duoGroupLeft = sigRightD - if (st.airplane) planeSize + gap else 0f

        val indRight = lerp(indRightN, indRightD, m)
        val wifiCx = lerp(wifiCxN, wifiCxD, m)
        val labelRight = lerp(labelRightN, labelRightD, m)
        val planeRight = lerp(sigRightN, sigRightD, m)

        // ---- battery: pill -> thin bar -> arc around the Wi-Fi
        if (prefs.showBattery) {
            val bodyLeft = battLeft
            if (m <= 0f) {
                body.set(bodyLeft, cy - bh / 2f, bodyLeft + bodyW, cy + bh / 2f)
                val nubLeft = body.right + nubGap * (1f - a)
                val nubAlpha = (Metrics.NUB_ALPHA * (1f - a)).toInt()
                if (nubAlpha > 0) {
                    shapePaint.style = Paint.Style.FILL
                    shapePaint.color = ColorUtils.setAlphaComponent(color, nubAlpha)
                    canvas.drawRoundRect(nubLeft, cy - nubH / 2f, nubLeft + nubW, cy + nubH / 2f, nubW / 2f, nubW / 2f, shapePaint)
                }
                drawBatteryGlyph(canvas, body, st.batteryPercent, st.charging, a)
                if (st.charging && a < 0.6f) drawBolt(canvas, right - boltW, cy, 1f - a / 0.6f)
            } else {
                drawBatteryRing(canvas, wifiCx, cy, bodyLeft + bodyW / 2f, bodyW, bh, m, ringR, stroke)
            }
        }

        // ---- indicators, activity dot
        var cursor = indRight
        // While the ring forms, these icons slide past the Wi-Fi; fade them out and back in at the crossing so they never overlap it.
        val crossFade = if (m > 0f && m < 1f) abs(1f - 2f * m) else 1f
        val crossColor = ColorUtils.setAlphaComponent(color, (Color.alpha(color) * crossFade).toInt())
        netPaint.textSize = u(13f)
        netPaint.typeface = mediumBold
        netPaint.color = crossColor
        for (label in inds) {
            val width = netPaint.measureText(label)
            canvas.drawText(label, cursor - width, cy + u(4f), netPaint)
            cursor -= width + gap
        }
        if (showActivityDot) {
            dotPaint.color = Metrics.ORANGE
            dotPaint.alpha = (255 * crossFade).toInt()
            canvas.drawCircle(cursor - dotR, cy, dotR, dotPaint)
            dotPaint.alpha = 255
        }

        // ---- middle of the ring: Wi-Fi (shrunk to fit), taken over by the earbuds while a headset is connected.
        // hv is the amount of takeover; it only exists in Duo (m), so the normal row never fades its Wi-Fi.
        val hv = (if (prefs.showHeadphones) headT.value(frameNow) else 0f).coerceIn(0f, 1f) * m
        if (showWifi) {
            val sc = lerp(1f, Metrics.DUO_WIFI_SCALE, m) * (1f - 0.3f * ease(hv))
            val keep = 1f - ease(hv * 1.8f)
            if (keep > 0.01f) {
                val layer = if (keep < 0.99f) {
                    canvas.saveLayerAlpha(wifiCx - wifiW, cy - wifiW, wifiCx + wifiW, cy + wifiW, (255 * keep).toInt())
                } else -1
                canvas.save()
                canvas.scale(sc, sc, wifiCx, cy)
                drawWifi(canvas, wifiCx - wifiW / 2f, cy, st.wifiLevel)
                canvas.restore()
                if (layer >= 0) canvas.restoreToCount(layer)
            }
        }
        if (hv > 0.01f) {
            // Earbuds appear beside the ring, then glide into the middle while the Wi-Fi fades out.
            val e = ease(hv)
            drawBuds(canvas, lerp(wifiCx + ringW * 0.95f, wifiCx, e), cy, u(Metrics.BUDS_H) * lerp(0.6f, 1f, e), ease(hv * 2.4f))
        }
        if (prefs.showBattery) drawRingTop(canvas, wifiCx, cy, ringR, m)
        drawHeadsetArc(canvas, wifiCx, cy, ringR, stroke, m)

        // ---- 4G/5G label
        if (showLabel) {
            netPaint.color = if (inds.isEmpty()) color else crossColor
            netPaint.textSize = u(Metrics.NET_TEXT)
            netPaint.typeface = font(600)
            netPaint.getTextBounds("5", 0, 1, bounds)
            canvas.drawText(st.networkLabel, labelRight - labelTw, cy + bounds.height() / 2f, netPaint)
        }

        // ---- airplane, or cellular bars -> dots -> dots under Wi-Fi
        if (st.airplane) {
            drawAirplaneGlyph(canvas, planeRight - planeSize, cy, planeSize)
        } else if (showSignal) {
            drawSignal(canvas, sigRightN, cy, a, m, wifiCx, ringR, st.signalLevel)
        }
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
        else drawWifiGlyph(canvas, left, cy, level)
    }

    /**
     * iOS reference Wi-Fi: two thick round-capped arcs over a fan whose lower tip is ROUNDED (not a sharp cone).
     * All shapes are concentric on a centre lifted just above the glyph's bottom edge.
     */
    private fun drawWifiIos(canvas: Canvas, cx: Float, cy: Float, level: Int) {
        val bottom = cy + u(Metrics.WIFI_H) / 2f
        val stroke = u(6.6f)
        val gap = u(4.4f)
        val soften = u(5.2f)
        val half = 46f
        val centerY = bottom - soften / 2f
        val wedgeR = u(10.5f)
        val dim = ColorUtils.setAlphaComponent(color, Metrics.INACTIVE_ALPHA)
        val start = 270f - half
        val sweep = half * 2f

        val r = wedgeR - soften / 2f
        wifiRect.set(cx - r, centerY - r, cx + r, centerY + r)
        wifiPath.reset()
        wifiPath.moveTo(cx, centerY)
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
            wifiRect.set(cx - mid, centerY - mid, cx + mid, centerY + mid)
            canvas.drawArc(wifiRect, start, sweep, false, shapePaint)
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

    private fun drawAirplaneGlyph(canvas: Canvas, left: Float, cy: Float, size: Float) {
        shapePaint.color = color
        planeMatrix.reset()
        // Point right, toward the battery at the far-right edge of the status bar.
        planeMatrix.postRotate(90f, 12f, 12f)
        planeMatrix.postScale(size / 24f, size / 24f)
        planeMatrix.postTranslate(left, cy - size / 2f)
        planeWork.set(planePath)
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
    private fun font(weight: Int): Typeface = fontCache.getOrPut(weight) { loadFont(weight) }

    private fun loadFont(weight: Int): Typeface {
        val res = when {
            weight >= 700 -> R.font.inter_bold
            weight >= 600 -> R.font.inter_semibold
            weight >= 500 -> R.font.inter_medium
            else -> R.font.inter_regular
        }
        return ResourcesCompat.getFont(context, res) ?: Typeface.DEFAULT
    }

    /**
     * Proportions measured from the iOS reference. Units are "battery height = 36"; [ICON_H] is the
     * battery height in dp. Signal (32), Wi-Fi (34) and battery (36) are therefore the same height.
     */
    private object Metrics {
        val ORANGE = Color.rgb(255, 149, 0)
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
        const val WIFI_STROKE = 7f
        const val WIFI_GAP = 4.5f
        const val WIFI_WEDGE = 11f
        const val WIFI_HALF_ANGLE = 40f

        // battery
        const val BATT_W = 62f
        const val BATT_H = 36f
        const val BATT_RADIUS = 10f
        const val BATT_TEXT = 29f
        const val BATT_TEXT_3 = 22f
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

        // orange activity dot
        const val DOT_R = 2.5f

        const val COLOR_ANIM_MS = 180L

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
