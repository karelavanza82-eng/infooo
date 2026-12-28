package com.hoisly.launcher.ui.icon

import android.graphics.Bitmap
import kotlin.math.abs

/** Mode Gelap dan Clear seperti iOS: latar ikon dipisah dari logonya. */
internal fun iosTile(src: Bitmap, clear: Boolean, keepSilver: Boolean = false): Bitmap {
    val w = src.width
    val h = src.height
    val px = IntArray(w * h).also { src.getPixels(it, 0, w, 0, 0, w, h) }
    fun ch(p: Int, c: Int) = ((p shr (16 - 8 * c)) and 0xFF) / 255f

    // Clear untuk ikon berkotak gelap (pack hitam-silver): kotak jadi kaca, logo silver tetap.
    if (clear) {
        fun lumOf(p: Int) = 0.2126f * ch(p, 0) + 0.7152f * ch(p, 1) + 0.0722f * ch(p, 2)
        val corners = ArrayList<Float>()
        for (fx in floatArrayOf(0.14f, 0.17f, 0.83f, 0.86f)) for (fy in floatArrayOf(0.14f, 0.17f, 0.83f, 0.86f)) {
            val p = px[(h * fy).toInt() * w + (w * fx).toInt()]
            if ((p ushr 24) >= 90) corners.add(lumOf(p))
        }
        val base = corners.sorted().getOrNull(corners.size / 3)
        if (base != null && base < 0.2f) {
            // Hanya logo yang digambar; kacanya = Liquid Glass Hoisly di bawah bitmap (AppIcon).
            for (y in 0 until h) for (x in 0 until w) {
                val i = y * w + x
                val p = px[i]
                val a = p ushr 24
                if (a == 0) continue
                val m = ((lumOf(p) - base - 0.04f) / 0.40f).coerceIn(0f, 1f)
                val alpha = (m * a + 0.5f).toInt()
                // Logo polos putih solid; logo berlapis tetap silver asli supaya detailnya tidak hilang.
                fun silver(c: Int) = (ch(p, c).coerceAtLeast(0.6f) * 255f + 0.5f).toInt()
                val rgb = if (keepSilver) (silver(0) shl 16) or (silver(1) shl 8) or silver(2) else 0xFFFFFF
                px[i] = (alpha shl 24) or rgb
            }
            return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true)
        }
    }

    // Warna latar = median pinggir kiri, kanan, atas.
    val ring = ArrayList<Int>()
    for (i in (w * 0.2f).toInt() until (w * 0.8f).toInt()) {
        val e = (w * 0.08f).toInt()
        for (p in intArrayOf(px[i * w + e], px[i * w + w - 1 - e], px[e * w + i])) if ((p ushr 24) >= 90) ring.add(p)
    }
    val bg = FloatArray(3) { c -> if (ring.isEmpty()) 0f else ring.map { ch(it, c) }.sorted()[ring.size / 2] }
    fun far(p: Int) = maxOf(abs(ch(p, 0) - bg[0]), abs(ch(p, 1) - bg[1]), abs(ch(p, 2) - bg[2]))
    // Ikon bergambar penuh (game, foto): pinggirnya tidak seragam.
    val art = ring.isEmpty() || ring.count { far(it) < 0.25f } < ring.size * 0.6f
    val colorful = maxOf(bg[0], bg[1], bg[2]) - minOf(bg[0], bg[1], bg[2]) > 0.25f

    for (y in 0 until h) for (x in 0 until w) {
        val i = y * w + x
        val p = px[i]
        val a = p ushr 24
        if (a == 0) continue
        val rgb = FloatArray(3) { ch(p, it) }
        val lum = 0.2126f * rgb[0] + 0.7152f * rgb[1] + 0.0722f * rgb[2]
        val m = if (art) 1f else ((far(p) - 0.06f) / 0.22f).coerceIn(0f, 1f)
        val t = y.toFloat() / h
        val out: FloatArray
        var alpha = 1f
        if (clear) {
            val glyph = if (art) lum else 1f
            val glyphA = if (art) 0.75f else 0.94f
            alpha = glyphA * m
            val v = 1f + (glyph - 1f) * m
            out = floatArrayOf(v, v, v)
        } else {
            val tile = 0.17f - 0.10f * t
            val white = minOf(rgb[0], rgb[1], rgb[2]) > 0.56f
            val dim = lum < 0.25f
            out = FloatArray(3) { c ->
                val glyph = when {
                    art -> rgb[c] * 0.78f
                    colorful && white -> (bg[c] * (1.12f - 0.24f * t)).coerceAtMost(1f)
                    !colorful && dim -> 0.92f
                    else -> rgb[c]
                }
                tile + (glyph - tile) * m
            }
        }
        fun b(v: Float) = (v * 255f + 0.5f).toInt().coerceIn(0, 255)
        px[i] = (b(alpha * a / 255f) shl 24) or (b(out[0]) shl 16) or (b(out[1]) shl 8) or b(out[2])
    }
    return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true)
}

/** Aplikasi yang logonya berlapis: melebur kalau dipaksa putih solid. */
private val LAYERED_LOGOS = listOf("browser", "chrome", "firefox", "safari", "camera", "gallery", "photo", "mail",
    "android.gm", "wallet", "maps", "weather")

internal fun hasLayeredLogo(packageName: String): Boolean = LAYERED_LOGOS.any { packageName.lowercase().contains(it) }
