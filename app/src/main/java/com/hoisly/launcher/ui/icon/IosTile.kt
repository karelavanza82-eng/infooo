package com.hoisly.launcher.ui.icon

import android.graphics.Bitmap
import kotlin.math.abs

/** Mode Gelap dan Clear seperti iOS: latar ikon dipisah dari logonya. */
internal fun iosTile(src: Bitmap, clear: Boolean, keepSilver: Boolean = false, petals: Boolean = false): Bitmap {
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
                val m = ((lumOf(p) - base - 0.04f) / 0.25f).coerceIn(0f, 1f)
                val alpha = (m * a + 0.5f).toInt()
                // Semua logo putih, apa pun ikonnya.
                px[i] = (alpha shl 24) or 0xFFFFFF
            }
            defineTwoTone(src, px, w, h)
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
    if (clear && !art) defineTwoTone(src, px, w, h)
    return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true)
}

/**
 * Logo dua warna tetap putih tapi tetap terbaca: warna yang lebih gelap dibuat lebih tembus, dan
 * batas antar warna diberi celah tipis. Logo satu warna atau gradasi halus dibiarkan putih solid.
 */
private fun defineTwoTone(src: Bitmap, px: IntArray, w: Int, h: Int) {
    val orig = IntArray(w * h).also { src.getPixels(it, 0, w, 0, 0, w, h) }
    val lum = FloatArray(w * h) { i ->
        val p = orig[i]
        (0.2126f * ((p shr 16) and 0xFF) + 0.7152f * ((p shr 8) and 0xFF) + 0.0722f * (p and 0xFF)) / 255f
    }
    val inside = BooleanArray(w * h) { (px[it] ushr 24) > 128 }
    val r = maxOf(1, w / 96)
    val edge = BooleanArray(w * h)
    var edges = 0
    var total = 0
    for (y in r until h - r) for (x in r until w - r) {
        val i = y * w + x
        if (!inside[i]) continue
        total++
        // Hanya batas di DALAM logo; tepi luarnya tidak disentuh.
        if (!inside[i - r] || !inside[i + r] || !inside[i - r * w] || !inside[i + r * w]) continue
        if (abs(lum[i + r] - lum[i - r]) + abs(lum[i + r * w] - lum[i - r * w]) > 0.12f) {
            edge[i] = true
            edges++
        }
    }
    if (total == 0 || edges < total / 100) return
    val tones = lum.filterIndexed { i, _ -> inside[i] }.sorted()
    val lo = tones[tones.size / 10]
    val range = tones[tones.size * 9 / 10] - lo
    for (i in px.indices) {
        val a = px[i] ushr 24
        if (a == 0) continue
        val t = if (range > 0.10f) ((lum[i] - lo) / range).coerceIn(0f, 1f) else 1f
        // Celah hanya memotong sisi yang redup: garis tipis dan jarum yang terang tetap utuh.
        val k = if (edge[i] && t < 0.5f) 0.20f else 0.18f + 0.82f * t * t * (3f - 2f * t)
        px[i] = ((a * k + 0.5f).toInt() shl 24) or (px[i] and 0xFFFFFF)
    }
}

internal fun isGalleryApp(packageName: String): Boolean =
    listOf("gallery", "apps.photos").any { packageName.lowercase().contains(it) }

/** Bunga Galeri mode Clear: 8 kelopak putih, selang-seling tegas dan tembus, saling menumpuk. */
internal fun clearGalleryFlower(size: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    val unit = size / 198f
    val center = size / 2f
    for (i in 0 until 8) {
        paint.color = android.graphics.Color.argb(if (i % 2 == 0) 205 else 150, 255, 255, 255)
        canvas.save()
        canvas.rotate(i * 45f, center, center)
        canvas.drawOval(center - 22f * unit, center - 82f * unit, center + 22f * unit, center - 6f * unit, paint)
        canvas.restore()
    }
    return bitmap
}

/** Aplikasi yang logonya berlapis: melebur kalau dipaksa putih solid. */
private val LAYERED_LOGOS = listOf("browser", "chrome", "firefox", "safari", "camera", "gallery", "photo", "mail",
    "android.gm", "wallet", "maps", "weather")

internal fun hasLayeredLogo(packageName: String): Boolean = LAYERED_LOGOS.any { packageName.lowercase().contains(it) }
