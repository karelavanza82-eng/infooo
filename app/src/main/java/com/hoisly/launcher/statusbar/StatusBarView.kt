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
import android.view.View
import android.view.animation.LinearInterpolator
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
import kotlin.math.sin

/**
 * Custom status bar with one consistent compact icon family, live system indicators,
 * a borderless battery glyph, and optional activity marker.
 */
class StatusBarView(context: Context) : View(context) {

    var state: StatusBarState = StatusBarState()
        set(value) {
            if (field == value) return
            field = value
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
    private fun dp(v: Float) = v * density * prefs.scale

    private var color = Color.BLACK
    private var colorTarget = Color.BLACK
    private var hasColor = false
    private var colorAnimator: ValueAnimator? = null

    private val bell: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_status_bell)?.mutate()
    private val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val netPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF9500") }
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
        clockPaint.textSize = dp(Metrics.CLOCK_TEXT)
        clockPaint.typeface = when (value.clockWeight) {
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

    override fun onDetachedFromWindow() {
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
            invalidate()
            return
        }
        val remaining = abs(target - duoT)
        if (remaining < 0.001f) return
        duoAnimator = ValueAnimator.ofFloat(duoT, target).apply {
            duration = (Metrics.DUO_ANIM_MS * remaining).toLong().coerceAtLeast(250L)
            interpolator = LinearInterpolator()
            addUpdateListener { duoT = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    private fun ease(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) {
            MeasureSpec.getSize(heightMeasureSpec)
        } else dp(Metrics.FALLBACK_HEIGHT).toInt()
        setMeasuredDimension(getDefaultSize(0, widthMeasureSpec), h)
    }

    override fun onDraw(canvas: Canvas) {
        drawnOnce = true
        val cy = height / 2f + prefs.verticalOffset * density
        val pad = prefs.sidePadding * density
        drawLeft(canvas, pad, cy)
        drawRight(canvas, width - pad, cy)
    }

    private fun drawLeft(canvas: Canvas, x: Float, cy: Float) {
        clockPaint.color = color
        clockPaint.textSize = dp(Metrics.CLOCK_TEXT)
        clockPaint.getTextBounds("0", 0, 1, bounds)

        // Clock stays at the leading edge. DND crescent sits immediately AFTER the clock,
        // matching the requested iOS placement. DND replaces the silent-bell glyph.
        val clockX = x
        canvas.drawText(state.time, clockX, cy + bounds.height() / 2f, clockPaint)
        val afterClock = clockX + clockPaint.measureText(state.time) + dp(4f)
        if (state.doNotDisturb) {
            val moonSize = dp(12.5f)
            drawDoNotDisturbMoon(canvas, afterClock, cy - moonSize / 2f, moonSize)
            return
        }
        if (!prefs.showSilent || !state.silent) return
        val box = dp(Metrics.BELL_BOX)
        val left = afterClock + dp(Metrics.BELL_GAP) - box * (4f / 24f)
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
    private fun u(v: Float) = dp(Metrics.ICON_H) * v / 36f

    private fun drawRight(canvas: Canvas, right: Float, cy: Float) {
        val st = state
        val t = duoT
        val a = ease(t / 0.30f)              // stage 1: battery narrows, signal bars become dots
        val m = ease((t - 0.22f) / 0.62f)    // stage 2: battery bends into the ring, dots drop beneath Wi-Fi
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
        netPaint.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        val inds = ArrayList<String>(4)
        if (prefs.showVpn && st.vpn) inds.add("VPN")
        if (prefs.showHeadphones && st.headphones) inds.add("HP")
        if (prefs.showAlarm && st.alarm) inds.add("ALM")
        if (prefs.showBluetooth && st.bluetooth) inds.add("BT")
        var wInd = 0f
        for (l in inds) wInd += netPaint.measureText(l) + gap
        val dotR = dp(Metrics.DOT_R)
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
        val hasRing = prefs.showBattery || showWifi || showSignal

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
                drawBatteryRing(canvas, wifiCx, cy, bodyLeft + bodyW / 2f, bodyW, bh, m, st.batteryPercent, st.charging, ringR, stroke)
            }
        }

        // ---- indicators, activity dot
        var cursor = indRight
        // While the ring forms, these icons slide past the Wi-Fi; fade them out and back in at the crossing so they never overlap it.
        val crossFade = if (m > 0f && m < 1f) abs(1f - 2f * m) else 1f
        val crossColor = ColorUtils.setAlphaComponent(color, (Color.alpha(color) * crossFade).toInt())
        netPaint.textSize = u(13f)
        netPaint.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        netPaint.color = crossColor
        for (label in inds) {
            val width = netPaint.measureText(label)
            canvas.drawText(label, cursor - width, cy + u(4f), netPaint)
            cursor -= width + gap
        }
        if (showActivityDot) {
            dotPaint.color = Color.parseColor("#FF9500")
            dotPaint.alpha = (255 * crossFade).toInt()
            canvas.drawCircle(cursor - dotR, cy, dotR, dotPaint)
            dotPaint.alpha = 255
        }

        // ---- Wi-Fi (shrinks to sit inside the ring), or nothing when hidden
        if (showWifi) {
            val sc = lerp(1f, Metrics.DUO_WIFI_SCALE, m)
            canvas.save()
            canvas.scale(sc, sc, wifiCx, cy)
            drawWifi(canvas, wifiCx - wifiW / 2f, cy, st.wifiLevel)
            canvas.restore()
        }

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

    /** Cellular signal for every stage of the morph: bars (or iOS dotted columns) -> a row of dots -> dots on the ring's gap. */
    private fun drawSignal(canvas: Canvas, sigRight: Float, cy: Float, a: Float, m: Float, wifiCx: Float, ringR: Float, level: Int) {
        val barW = u(Metrics.BAR_W)
        val barGap = u(Metrics.BAR_GAP)
        val dotD = u(Metrics.SIG_DOT)
        val dotGap = u(Metrics.SIG_DOT_GAP)
        val ringDot = u(Metrics.DUO_DOT)
        val wSig = lerp(4 * barW + 3 * barGap, 4 * dotD + 3 * dotGap, a)
        val left = sigRight - wSig
        val bottom = lerp(cy + u(Metrics.BAR_HEIGHTS.last()) / 2f, cy + u(7f) + dotD / 2f, a)
        val w = lerp(barW, dotD, a)
        val step = lerp(barW + barGap, dotD + dotGap, a)
        val dim = ColorUtils.setAlphaComponent(color, Metrics.INACTIVE_ALPHA)
        shapePaint.style = Paint.Style.FILL
        for (i in 0 until 4) {
            shapePaint.color = if (i < level) color else dim
            val x = left + i * step
            if (m > 0f) {
                // one dot per bar travelling to its place on the ring (leftmost bar = lower-left dot)
                val h = if (prefs.signalStyle == 1) w else lerp(Metrics.BAR_HEIGHTS[i] * u(1f), dotD, a)
                val cxN = x + w / 2f
                val cyN = bottom - h / 2f
                val ang = Math.toRadians(Metrics.DUO_DOT_ANGLES[i].toDouble())
                val cxD = wifiCx + (ringR * cos(ang)).toFloat()
                val cyD = cy + (ringR * sin(ang)).toFloat()
                val ww = lerp(w, ringDot, m)
                val hh = lerp(h, ringDot, m)
                val px = lerp(cxN, cxD, m)
                val py = lerp(cyN, cyD, m)
                val r = min(ww, hh) / 2f
                canvas.drawRoundRect(px - ww / 2f, py - hh / 2f, px + ww / 2f, py + hh / 2f, r, r, shapePaint)
            } else if (prefs.signalStyle == 1) {
                // iOS reference: every column is a dot with a segment above it; the segment grows with the column.
                val d = lerp(barW, dotD, a)
                canvas.drawRoundRect(x, bottom - d, x + d, bottom, d / 2f, d / 2f, shapePaint)
                val topH = u(Metrics.SIG_TOP[i]) * (1f - a)
                if (topH > 0.5f) {
                    val topBottom = bottom - d - u(Metrics.SIG_SEG_GAP) * (1f - a)
                    val r = min(d / 2f, topH / 2f)
                    canvas.drawRoundRect(x, topBottom - topH, x + d, topBottom, r, r, shapePaint)
                }
            } else {
                val h = lerp(u(Metrics.BAR_HEIGHTS[i]), dotD, a)
                val r = lerp(min(u(Metrics.BAR_RADIUS), barW / 2f), w / 2f, a)
                canvas.drawRoundRect(x, bottom - h, x + w, bottom, r, r, shapePaint)
            }
        }
    }

    /** The battery as a stroked polyline, morphed in polar space around the Wi-Fi centre from a vertical bar into the arc. */
    private fun drawBatteryRing(
        canvas: Canvas, wx: Float, cy: Float, lineCx: Float, lineW: Float, bh: Float,
        m: Float, percent: Int, charging: Boolean, ringR: Float, ringStroke: Float,
    ) {
        val sweepFull = Metrics.DUO_SWEEP
        val sweep = max(Metrics.DUO_MIN_SWEEP, sweepFull * percent.coerceIn(0, 100) / 100f)
        val startA = Metrics.DUO_START
        val w = lerp(lineW, ringStroke, m)
        val half = max(0f, (bh - w) / 2f)
        val col = if (charging) Metrics.CHARGING_GREEN else color

        // Faint track for the part of the ring that is not charged, so a lower percentage visibly shortens the arc.
        if (sweepFull - sweep > 2f && m > 0.05f) {
            arcRect.set(wx - ringR, cy - ringR, wx + ringR, cy + ringR)
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeCap = Paint.Cap.ROUND
            shapePaint.strokeWidth = ringStroke
            shapePaint.color = ColorUtils.setAlphaComponent(color, (70 * m).toInt())
            canvas.drawArc(arcRect, startA + sweep, sweepFull - sweep, false, shapePaint)
        }

        arcPath.reset()
        val n = 40
        for (k in 0..n) {
            val s = k / n.toFloat()
            val dx = lineCx - wx
            val dy = (cy - half + s * 2f * half) - cy
            val rl = hypot(dx, dy)
            val thl = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() + 360f
            val r = lerp(rl, ringR, m)
            val th = lerp(thl, startA + s * sweep, m)
            val rad = Math.toRadians(th.toDouble())
            val px = wx + (r * cos(rad)).toFloat()
            val py = cy + (r * sin(rad)).toFloat()
            if (k == 0) arcPath.moveTo(px, py) else arcPath.lineTo(px, py)
        }
        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeCap = Paint.Cap.ROUND
        shapePaint.strokeJoin = Paint.Join.ROUND
        shapePaint.strokeWidth = w
        shapePaint.color = col
        canvas.drawPath(arcPath, shapePaint)
        shapePaint.style = Paint.Style.FILL
        shapePaint.strokeCap = Paint.Cap.BUTT
        shapePaint.strokeJoin = Paint.Join.MITER
        shapePaint.strokeWidth = 0f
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

    private fun font(weight: Int): Typeface {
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
        const val FALLBACK_HEIGHT = 28f
        const val CLOCK_TEXT = 16f
        const val BELL_BOX = 15f
        const val BELL_GAP = 3.5f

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
        val SIG_TOP = floatArrayOf(7.5f, 9f, 15.5f, 20.5f)

        // iOS Duo ring: battery arc around the Wi-Fi, signal dots in its gap
        const val DUO_ANIM_MS = 2600L
        const val DUO_R = 24f
        const val DUO_STROKE = 6.6f
        const val DUO_WIFI_SCALE = 0.56f
        const val DUO_DOT = 5.2f
        const val DUO_START = 155f
        const val DUO_SWEEP = 232f
        const val DUO_MIN_SWEEP = 22f
        val DUO_DOT_ANGLES = floatArrayOf(121f, 98f, 82f, 59f)
    }
}
