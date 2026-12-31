package com.hoisly.launcher.ui.icon

import android.graphics.Bitmap
import kotlin.math.abs

private fun lumOf(p: Int) = (0.2126f * ((p shr 16) and 0xFF) + 0.7152f * ((p shr 8) and 0xFF) + 0.0722f * (p and 0xFF)) / 255f

/**
 * Terang logo putih ([level] 0..1); warna kotak dan logo berwarna tidak diubah.
 * [clear] = bitmap hanya berisi logo di atas latar tembus.
 */
internal fun glyphBrightness(bitmap: Bitmap, level: Float, clear: Boolean) {
    val w = bitmap.width
    val h = bitmap.height
    val px = IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
    val strength = 0.35f + 0.65f * level.coerceIn(0f, 1f)
    if (clear) {
        val alphas = px.map { it ushr 24 }.filter { it > 20 }.sorted()
        if (alphas.isEmpty()) return
        val top = alphas[alphas.size * 95 / 100].coerceAtLeast(1)
        for (i in px.indices) {
            val a = px[i] ushr 24
            if (a == 0) continue
            val na = ((a.toFloat() / top).coerceAtMost(1f) * strength * 255f + 0.5f).toInt()
            px[i] = (na shl 24) or 0xFFFFFF
        }
    } else {
        for (y in 0 until h) {
            // Warna kotak pada baris ini = sisi yang lebih gelap.
            val l = px[y * w + (w * 0.09f).toInt()]
            val r = px[y * w + (w * 0.91f).toInt()]
            val bg = if (lumOf(l) <= lumOf(r)) l else r
            val b = FloatArray(3) { ((bg shr (16 - 8 * it)) and 0xFF) / 255f }
            val room = FloatArray(3) { 1f - b[it] }
            val norm = room[0] * room[0] + room[1] * room[1] + room[2] * room[2]
            if (norm < 0.05f) continue
            for (x in 0 until w) {
                val i = y * w + x
                val p = px[i]
                if ((p ushr 24) == 0) continue
                val c = FloatArray(3) { ((p shr (16 - 8 * it)) and 0xFF) / 255f }
                val t = (((c[0] - b[0]) * room[0] + (c[1] - b[1]) * room[1] + (c[2] - b[2]) * room[2]) / norm).coerceIn(0f, 1f)
                // Hanya campuran antara warna kotak dan putih/perak; warna lain dibiarkan.
                if (t < 0.04f || (0 until 3).maxOf { abs(c[it] - (b[it] + room[it] * t)) } > 0.14f) continue
                val m = (t / 0.85f).coerceAtMost(1f) * strength
                val out = IntArray(3) { ((b[it] + room[it] * m) * 255f + 0.5f).toInt().coerceIn(0, 255) }
                px[i] = (p and 0xFF000000.toInt()) or (out[0] shl 16) or (out[1] shl 8) or out[2]
            }
        }
    }
    bitmap.setPixels(px, 0, w, 0, 0, w, h)
}

/** Membuang garis putih tipis di tepi: piksel tepi yang lebih terang dari bagian dalamnya disamakan. */
internal fun cleanRim(bitmap: Bitmap, shape: IntArray) {
    val w = bitmap.width
    val h = bitmap.height
    if (shape.size != w * h) return
    val band = maxOf(2, (w * 0.045f + 0.5f).toInt())
    val d = IntArray(w * h) { if ((shape[it] ushr 24) < 250) 0 else band + 1 }
    fun at(x: Int, y: Int) = if (x < 0 || y < 0 || x >= w || y >= h) 0 else d[y * w + x]
    for (y in 0 until h) for (x in 0 until w) d[y * w + x] = minOf(d[y * w + x], at(x - 1, y) + 1, at(x, y - 1) + 1)
    for (y in h - 1 downTo 0) for (x in w - 1 downTo 0) d[y * w + x] = minOf(d[y * w + x], at(x + 1, y) + 1, at(x, y + 1) + 1)
    val px = IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
    val src = px.copyOf()
    fun bright(p: Int) = lumOf(p) * (p ushr 24) / 255f
    for (y in 0 until h) for (x in 0 until w) {
        val i = y * w + x
        if ((src[i] ushr 24) == 0 || d[i] > band) continue
        val dx = w / 2f - x
        val dy = h / 2f - y
        val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        val ix = (x + dx / len * band * 1.8f + 0.5f).toInt().coerceIn(0, w - 1)
        val iy = (y + dy / len * band * 1.8f + 0.5f).toInt().coerceIn(0, h - 1)
        val inner = src[iy * w + ix]
        if (bright(src[i]) <= bright(inner) + 0.025f) continue
        px[i] = (minOf(src[i] ushr 24, inner ushr 24) shl 24) or (inner and 0xFFFFFF)
    }
    bitmap.setPixels(px, 0, w, 0, 0, w, h)
}
