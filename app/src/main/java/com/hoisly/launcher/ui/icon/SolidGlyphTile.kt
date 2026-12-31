package com.hoisly.launcher.ui.icon

import android.graphics.Bitmap
import kotlin.math.abs

/**
 * Warna untuk ikon dari icon pack: SEMUA ikon dibuat dengan cara yang sama, yaitu logo solid di atas
 * kotak berwarna. Tidak ada piksel asli yang tersisa, jadi ikon bergradasi / bergambar tidak belang.
 */
internal fun solidGlyphTile(src: Bitmap, color: Int, pkg: String): Bitmap {
    val name = pkg.lowercase()
    // Logo berlapis (lensa, kelopak) butuh celah tipis; peta dibaca dari terang-gelapnya.
    val layered = listOf("camera", "gallery", "photo", "chrome", "browser").any { it in name }
    val map = "maps" in name
    val w = src.width
    val h = src.height
    val n = w * h
    val px = IntArray(n).also { src.getPixels(it, 0, w, 0, 0, w, h) }
    val lum = FloatArray(n) { i ->
        val p = px[i]
        (0.2126f * ((p shr 16) and 0xFF) + 0.7152f * ((p shr 8) and 0xFF) + 0.0722f * (p and 0xFF)) / 255f
    }
    // Jarak tiap piksel dari tepi bentuk ikon: bevel / kilap di tepi asli tidak ikut jadi logo.
    val band = maxOf(2, (w * 0.07f).toInt())
    val depth = IntArray(n) { if ((px[it] ushr 24) < 90) 0 else band + 1 }
    fun at(x: Int, y: Int) = if (x < 0 || y < 0 || x >= w || y >= h) 0 else depth[y * w + x]
    for (y in 0 until h) for (x in 0 until w) depth[y * w + x] = minOf(depth[y * w + x], at(x - 1, y) + 1, at(x, y - 1) + 1)
    for (y in h - 1 downTo 0) for (x in w - 1 downTo 0) depth[y * w + x] = minOf(depth[y * w + x], at(x + 1, y) + 1, at(x, y + 1) + 1)

    var body = 0
    for (p in px) if ((p ushr 24) >= 90) body++
    val mask = FloatArray(n)
    if (body < n * 0.6f) {
        // Logo tanpa kotak: bentuknya sendiri yang dipakai.
        for (i in 0 until n) mask[i] = (px[i] ushr 24) / 255f
    } else {
        // Warna latar = kelompok warna terbanyak di cincin dekat tepi.
        val ring = ArrayList<Int>()
        for (i in 0 until n) if (depth[i] > band && (i % w < w * 0.18f || i % w > w * 0.82f || i / w < h * 0.18f || i / w > h * 0.82f)) ring.add(px[i])
        fun key(p: Int) = (((p shr 21) and 7) shl 6) or (((p shr 13) and 7) shl 3) or ((p shr 5) and 7)
        val top = ring.groupBy { key(it) }.values.maxByOrNull { it.size }.orEmpty()
        fun mid(shift: Int) = if (top.isEmpty()) 0 else top.map { (it shr shift) and 0xFF }.sorted()[top.size / 2]
        val br = mid(16)
        val bg = mid(8)
        val bb = mid(0)
        fun dist(p: Int) = maxOf(abs(((p shr 16) and 0xFF) - br), abs(((p shr 8) and 0xFF) - bg), abs((p and 0xFF) - bb)) / 255f
        val plain = !map && ring.isNotEmpty() && ring.count { dist(it) < 0.18f } >= ring.size * 0.6f
        val base = if (plain) (0.2126f * br + 0.7152f * bg + 0.0722f * bb) / 255f
            else lum.filterIndexed { i, _ -> depth[i] > band }.sorted().let { if (it.isEmpty()) 0.5f else it[it.size / 2] }
        // Gambar penuh (peta, foto): terang-gelapnya yang dipakai, seperti mode Tinted iOS.
        val sorted = lum.filterIndexed { i, _ -> depth[i] > band }.sorted()
        val lo = if (sorted.isEmpty()) 0f else sorted[sorted.size / 10]
        val range = if (sorted.isEmpty()) 1f else maxOf(0.12f, sorted[sorted.size * 95 / 100] - lo)
        // Garis batas di dalam logo (cincin lensa, jalan) diberi celah agar tidak jadi gumpalan putih.
        val r = maxOf(1, w / 96)
        for (i in 0 until n) {
            if (depth[i] <= band) continue
            val x = i % w
            val y = i / w
            val edge = x >= r && x < w - r && y >= r && y < h - r &&
                abs(lum[i + r] - lum[i - r]) + abs(lum[i + r * w] - lum[i - r * w]) > 0.12f
            mask[i] = if (plain) {
                // Latar polos: beda warna = logo. Bagian paling kontras solid penuh, detail lain setengah.
                val m = smooth((dist(px[i]) - 0.10f) / 0.16f)
                val strong = 0.45f + 0.55f * smooth((abs(lum[i] - base) - 0.16f) / 0.20f)
                val inner = layered && edge && smooth((dist(px[i - r * w * (if (y >= r) 1 else 0)]) - 0.10f) / 0.16f) > 0.5f && m > 0.9f
                m * strong * (if (inner) 0.45f else 1f)
            } else {
                val t = smooth((lum[i] - lo) / range)
                t * t * (if (edge) 0.6f else 1f)
            }
        }
    }

    fun tile(shift: Int, k: Float) = (((color shr shift) and 0xFF) * k).toInt().coerceIn(0, 255)
    val light = (0.2126f * tile(16, 1f) + 0.7152f * tile(8, 1f) + 0.0722f * tile(0, 1f)) / 255f > 0.72f
    val ink = if (light) 0x1C else 0xFF
    val out = IntArray(n)
    for (y in 0 until h) {
        val k = 1.12f - 0.26f * y / h
        val r = tile(16, k)
        val g = tile(8, k)
        val b = tile(0, k)
        for (x in 0 until w) {
            val i = y * w + x
            val m = mask[i]
            fun mix(c: Int) = (c + (ink - c) * m + 0.5f).toInt()
            out[i] = (0xFF shl 24) or (mix(r) shl 16) or (mix(g) shl 8) or mix(b)
        }
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true)
}

private fun smooth(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
