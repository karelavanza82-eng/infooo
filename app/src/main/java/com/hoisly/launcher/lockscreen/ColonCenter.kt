package com.hoisly.launcher.lockscreen

import android.graphics.Path
import android.graphics.RectF

/** Geser titik dua supaya jarak tinta ke angka kiri = kanan (diukur setinggi titiknya). */
internal fun centerColon(parts: List<Path>, colon: Int) {
    if (colon <= 0 || colon >= parts.lastIndex) return
    val dots = RectF().also { parts[colon].computeBounds(it, true) }
    fun edge(p: Path): RectF? {
        val band = Path().apply { addRect(-100000f, dots.top, 100000f, dots.bottom, Path.Direction.CW) }
        if (!band.op(p, Path.Op.INTERSECT)) return null
        return RectF().also { band.computeBounds(it, true) }.takeIf { !it.isEmpty }
    }
    val left = edge(parts[colon - 1]) ?: return
    val right = edge(parts[colon + 1]) ?: return
    parts[colon].offset((left.right + right.left) / 2f - dots.centerX(), 0f)
}
