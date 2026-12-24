package com.hoisly.launcher.ui.icon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs

/** Warna kotak untuk tombol Terang dan Gelap. */
const val LIGHT_TILE_COLOR: Int = 0xFF9EACBA.toInt()
const val DARK_TILE_COLOR: Int = 0xFF1A1A1E.toInt()

/**
 * Mewarnai KOTAK ikon saja; logonya tetap. Semua ikon ikut berubah:
 * - ikon berkotak: warna latarnya diganti,
 * - ikon bulat / tanpa kotak: ditaruh di atas kotak berwarna,
 * - ikon bergambar penuh: diperkecil di atas kotak berwarna (jadi bingkai).
 * [layered] (peta) mempertahankan lapisan latar seperti garis jalan. [glyphOnly] = logo tanpa latar.
 */
internal fun colorTile(src: Bitmap, color: Int, layered: Boolean, glyphOnly: Boolean, shapeArea: Int): Bitmap {
    val s = src.width
    val h = src.height
    val px = IntArray(s * h).also { src.getPixels(it, 0, s, 0, 0, s, h) }
    val top = scaleRgb(color, 1.12f)
    val bottom = scaleRgb(color, 0.86f)

    var opaque = 0
    for (p in px) if ((p ushr 24) >= 90) opaque++
    val filled = !glyphOnly && s == h && opaque >= shapeArea * 0.94f

    // Warna latar asli, diambil dari pinggir kiri dan kanan (bagian atas dan bawah).
    fun side(from: Float, to: Float, left: Boolean, right: Boolean): List<Int> = buildList {
        for (y in (h * from).toInt() until (h * to).toInt()) for (x in (s * 0.05f).toInt() until (s * 0.12f).toInt()) {
            listOfNotNull(px[y * s + x].takeIf { left }, px[y * s + (s - 1 - x)].takeIf { right }).forEach { if ((it ushr 24) >= 90) add(it) }
        }
    }
    fun median(list: List<Int>): FloatArray = FloatArray(3) { c ->
        val v = list.map { (it shr (16 - 8 * c)) and 0xFF }.sorted()
        v[v.size / 2] / 255f
    }
    if (filled) {
        // Dua sisi dulu; kalau logo menutupi satu tepi (mis. kucing Shizuku), pakai sisi yang lain.
        for ((left, right) in listOf(true to true, false to true, true to false)) {
            val upper = side(0.22f, 0.40f, left, right)
            val lower = side(0.60f, 0.80f, left, right)
            if (upper.isEmpty() || lower.isEmpty()) continue
            val a = median(upper)
            val b = median(lower)
            fun bg(y: Int, c: Int) = a[c] + (b[c] - a[c]) * ((y.toFloat() / h - 0.31f) / 0.39f).coerceIn(-0.5f, 1.5f)
            fun dist(p: Int, y: Int): Float {
                var worst = 0f
                for (c in 0 until 3) worst = maxOf(worst, abs(((p shr (16 - 8 * c)) and 0xFF) / 255f - bg(y, c)))
                return worst
            }
            var near = 0
            var total = 0
            for (y in (h * 0.22f).toInt() until (h * 0.80f).toInt()) for (x in (s * 0.05f).toInt() until (s * 0.12f).toInt()) {
                total += if (left && right) 2 else 1
                if (left && dist(px[y * s + x], y) < 0.16f) near++
                if (right && dist(px[y * s + (s - 1 - x)], y) < 0.16f) near++
            }
            if (total > 0 && near >= total * (if (left && right) 0.5f else 0.8f)) {
                val nearD = if (layered) 0.24f else 0.03f
                val farD = if (layered) 0.36f else 0.12f
                val keep = if (layered) 0.95f else 0.3f
                for (y in 0 until h) {
                    val t = y.toFloat() / h
                    val tint = FloatArray(3) { c ->
                        val u = ((top shr (16 - 8 * c)) and 0xFF) / 255f
                        val v = ((bottom shr (16 - 8 * c)) and 0xFF) / 255f
                        u + (v - u) * t
                    }
                    val base = 0.2126f * bg(y, 0) + 0.7152f * bg(y, 1) + 0.0722f * bg(y, 2)
                    for (x in 0 until s) {
                        val i = y * s + x
                        val p = px[i]
                        val alpha = p ushr 24
                        if (alpha == 0) continue
                        val q = ((farD - dist(p, y)) / (farD - nearD)).coerceIn(0f, 1f)
                        val w = q * q * (3f - 2f * q)
                        if (w <= 0f) continue
                        val rgb = FloatArray(3) { c -> ((p shr (16 - 8 * c)) and 0xFF) / 255f }
                        val offset = (0.2126f * rgb[0] + 0.7152f * rgb[1] + 0.0722f * rgb[2] - base) * keep
                        val out = IntArray(3) { c ->
                            val target = (tint[c] + offset).coerceIn(0f, 1f)
                            ((rgb[c] + (target - rgb[c]) * w) * 255f + 0.5f).toInt().coerceIn(0, 255)
                        }
                        val newAlpha = if (alpha > 40) (alpha + (255 - alpha) * w).toInt().coerceIn(0, 255) else alpha
                        px[i] = (newAlpha shl 24) or (out[0] shl 16) or (out[1] shl 8) or out[2]
                    }
                }
                return Bitmap.createBitmap(px, s, h, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true)
            }
        }
    }

    val out = Bitmap.createBitmap(s, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawRect(0f, 0f, s.toFloat(), h.toFloat(), Paint().apply {
        shader = LinearGradient(0f, 0f, 0f, h.toFloat(), top, bottom, Shader.TileMode.CLAMP)
    })
    val k = if (glyphOnly) 1f else if (filled) 0.80f else 0.72f
    val dx = s * (1f - k) / 2f
    val dy = h * (1f - k) / 2f
    canvas.drawBitmap(src, null, RectF(dx, dy, s - dx, h - dy), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    return out
}

private fun scaleRgb(color: Int, k: Float): Int {
    fun ch(shift: Int) = (((color shr shift) and 0xFF) * k).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}
