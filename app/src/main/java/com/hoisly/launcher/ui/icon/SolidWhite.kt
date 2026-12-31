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

/**
 * Ikon pilihan pengguna yang logonya netral (putih/perak/abu/hitam, termasuk bergradasi) dijadikan putih solid.
 * Tepi logo tetap halus (anti-alias). Ikon berwarna dan gambar penuh dibiarkan apa adanya.
 * [clear] = latar kotak dibuang (mode Clear); selain itu latar kotak dipertahankan.
 */
internal fun solidWhiteCustom(bitmap: Bitmap, clear: Boolean) {
    val w = bitmap.width
    val h = bitmap.height
    if (w < 16 || h < 16) return
    val px = IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
    fun lum(p: Int) = (0.2126f * ((p shr 16) and 0xFF) + 0.7152f * ((p shr 8) and 0xFF) + 0.0722f * (p and 0xFF)) / 255f
    fun diff(a: Int, b: Int) = maxOf(
        kotlin.math.abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)),
        kotlin.math.abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)),
        kotlin.math.abs((a and 0xFF) - (b and 0xFF)),
    )

    // Latar kotak = warna di cincin dekat tepi (kosong kalau logonya tanpa kotak).
    val ring = ArrayList<Int>()
    val e = (w * 0.08f).toInt()
    val ey = (h * 0.08f).toInt()
    var samples = 0
    for (i in (w * 0.2f).toInt() until (w * 0.8f).toInt()) {
        val y = i * h / w
        for (p in intArrayOf(px[y * w + e], px[y * w + w - 1 - e], px[ey * w + i], px[(h - 1 - ey) * w + i])) {
            samples++
            if ((p ushr 24) >= 200) ring.add(p)
        }
    }
    val plate = if (ring.size < samples * 0.6f) null else ring.sortedBy { lum(it) }[ring.size / 2]
    // Pinggir tidak seragam = gambar penuh (foto, game): jangan disentuh.
    if (plate != null && ring.count { diff(it, plate) < 60 } < ring.size * 0.7f) return

    var glyph = 0
    var colored = 0
    for (p in px) {
        if ((p ushr 24) < 128 || (plate != null && diff(p, plate) < 24)) continue
        glyph++
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        if (maxOf(r, g, b) - minOf(r, g, b) > 48) colored++
    }
    if (glyph == 0 || colored > glyph * 0.08f) return

    val base = plate?.let { lum(it) }
    for (i in px.indices) {
        val p = px[i]
        val a = p ushr 24
        if (a == 0) continue
        val m = if (base == null) 1f else {
            val d = if (base < 0.5f) lum(p) - base else base - lum(p)
            val t = ((d - 0.07f) / 0.13f).coerceIn(0f, 1f)
            t * t * (3f - 2f * t)
        }
        px[i] = if (plate == null || clear) {
            ((a * m + 0.5f).toInt() shl 24) or 0xFFFFFF
        } else {
            // Plat terang berlogo gelap dibalik jadi plat gelap berlogo putih.
            val under = if (base!! < 0.5f) plate else 0xFF17181B.toInt()
            fun mix(shift: Int): Int {
                val c = (under shr shift) and 0xFF
                return (c + (255 - c) * m + 0.5f).toInt()
            }
            (a shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
        }
    }
    bitmap.setPixels(px, 0, w, 0, 0, w, h)
}
