package com.hoisly.launcher.lockscreen

import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min

/**
 * Lock clock digits drawn as centre lines and stroked with ONE width, so every stem, curve and diagonal
 * has the same thickness at every size. Curves and hooks grow with the height. 4 digits + colon = 1000 units.
 */
internal object SfClock {
    const val MIN_RATIO = 0.30f
    const val DEFAULT_RATIO = 0.353f
    const val MAX_RATIO = 1.059f // 3x

    private const val CELL = 222f
    private const val COLON = 112f
    private const val PAD = 15f

    /** Top of the digits is y = 0. [weight] -1..1 = thinner / bolder. */
    fun outline(text: String, ratio: Float, weight: Float = 0f): Pair<Path, RectF> {
        val h = ratio.coerceIn(MIN_RATIO * 0.9f, MAX_RATIO * 1.08f) * 1000f // small headroom for the spring overshoot
        val s = 70f + 20f * weight.coerceIn(-1f, 1f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s
            strokeCap = Paint.Cap.BUTT
            strokeJoin = Paint.Join.ROUND
        }
        val path = Path()
        var x = 0f
        for (ch in text) {
            if (ch == ':') {
                for (f in floatArrayOf(0.32f, 0.68f)) path.addCircle(x + COLON / 2f, h * f, s * 0.65f, Path.Direction.CW)
                x += COLON
                continue
            }
            val d = ch.digitToIntOrNull() ?: continue
            val filled = Path()
            paint.getFillPath(skeleton(d, x + PAD + s / 2f, x + CELL - PAD - s / 2f, s / 2f, h - s / 2f, h), filled)
            val merged = Path()
            path.addPath(if (merged.op(filled, Path(), Path.Op.UNION) && !merged.isEmpty) merged else filled)
            x += CELL
        }
        return softenCorners(path, 7f) to RectF(0f, 0f, x, h)
    }

    private fun skeleton(d: Int, l: Float, r: Float, t: Float, b: Float, h: Float): Path {
        val rx = (r - l) / 2f
        val cx = l + rx
        val ry = min(rx * 1.7f, max(rx, h * 0.13f)) // curve height follows the clock height
        val m = h * 0.48f
        val hook = h * 0.07f
        val top = RectF(l, t, r, t + 2 * ry)
        val bottom = RectF(l, b - 2 * ry, r, b)
        val p = Path()
        fun loop(y0: Float, y1: Float) {
            p.addRoundRect(RectF(l, y0, r, y1), rx, min(ry, (y1 - y0) / 2f), Path.Direction.CW)
        }
        fun tail() { // right stem, bottom curve and hook (3, 5, 9)
            p.lineTo(r, b - ry)
            p.arcTo(bottom, 0f, 180f)
            p.lineTo(l, b - ry - hook)
        }
        when (d) {
            0 -> loop(t, b)
            1 -> { p.moveTo(l, t + h * 0.11f); p.lineTo(cx + rx * 0.35f, t); p.lineTo(cx + rx * 0.35f, b) }
            2 -> {
                p.moveTo(l, t + ry + hook); p.lineTo(l, t + ry); p.arcTo(top, 180f, 180f)
                p.lineTo(r, h * 0.34f); p.lineTo(l, b); p.lineTo(r, b)
            }
            3 -> {
                p.moveTo(l, t + ry + hook); p.lineTo(l, t + ry); p.arcTo(top, 180f, 180f)
                p.lineTo(r, m - ry); p.arcTo(RectF(l, m - 2 * ry, r, m), 0f, 90f); p.lineTo(cx - rx * 0.4f, m)
                p.moveTo(cx, m); p.arcTo(RectF(l, m, r, m + 2 * ry), 270f, 90f); tail()
            }
            4 -> {
                val stem = r - rx * 0.5f
                p.moveTo(stem, b); p.lineTo(stem, t); p.lineTo(l, h * 0.68f); p.lineTo(r, h * 0.68f)
            }
            5 -> {
                p.moveTo(r, t); p.lineTo(l, t); p.lineTo(l, m)
                p.arcTo(RectF(l, m - ry, r, m + ry), 180f, 180f); tail()
            }
            6 -> {
                p.moveTo(r, t + ry + hook); p.lineTo(r, t + ry); p.arcTo(top, 0f, -180f)
                p.lineTo(l, b - ry); p.arcTo(bottom, 180f, -180f)
                p.lineTo(r, m + ry); p.arcTo(RectF(l, m, r, m + 2 * ry), 0f, -180f)
            }
            7 -> { p.moveTo(l, t); p.lineTo(r, t); p.lineTo(cx - rx * 0.35f, b) }
            8 -> { loop(t, m); loop(m, b) }
            else -> {
                p.moveTo(l, t + ry); p.arcTo(top, 180f, 180f); tail()
                p.moveTo(r, m - ry); p.arcTo(RectF(l, m - 2 * ry, r, m), 0f, 180f); p.lineTo(l, t + ry)
            }
        }
        return p
    }
}
