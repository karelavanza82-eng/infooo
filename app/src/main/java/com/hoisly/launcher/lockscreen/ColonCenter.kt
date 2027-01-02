package com.hoisly.launcher.lockscreen

import android.graphics.Path
import android.graphics.RectF

/** Geser titik dua supaya jarak tinta ke angka kiri = kanan (diukur dari sisi terluar angka). */
internal fun centerColon(parts: List<Path>, colon: Int) {
    if (colon <= 0 || colon >= parts.lastIndex) return
    val dots = RectF().also { parts[colon].computeBounds(it, true) }
    // Pakai batas utuh angka: bagian tengah angka 3 yang menjorok tidak boleh menggeser titik ke kanan.
    val left = RectF().also { parts[colon - 1].computeBounds(it, true) }
    val right = RectF().also { parts[colon + 1].computeBounds(it, true) }
    if (left.isEmpty || right.isEmpty) return
    parts[colon].offset((left.right + right.left) / 2f - dots.centerX(), 0f)
}
