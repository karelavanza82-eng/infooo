package com.hoisly.launcher.ui.icon

import android.graphics.Bitmap

/** Bagian logo yang netral dan terang (perak/abu bergradasi) dijadikan putih solid seperti iOS. */
internal fun solidWhite(bitmap: Bitmap) {
    val w = bitmap.width
    val h = bitmap.height
    val px = IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
    for (i in px.indices) {
        val p = px[i]
        val a = p ushr 24
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        if (a == 0 || maxOf(r, g, b) - minOf(r, g, b) > 36) continue
        val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
        val t = ((lum - 97f) / 43f).coerceIn(0f, 1f)
        if (t == 0f) continue
        fun up(c: Int) = (c + (255 - c) * t + 0.5f).toInt()
        px[i] = (a shl 24) or (up(r) shl 16) or (up(g) shl 8) or up(b)
    }
    bitmap.setPixels(px, 0, w, 0, 0, w, h)
}
