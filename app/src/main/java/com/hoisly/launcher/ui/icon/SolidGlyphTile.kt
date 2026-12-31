package com.hoisly.launcher.ui.icon

import android.graphics.Bitmap
import kotlin.math.abs

/**
 * Warna untuk ikon dari icon pack: HANYA kotak (latar) yang diganti warna, logo tetap memakai warna asli icon pack.
 * Latar dicari dari tepi lalu menjalar ke piksel yang warnanya berubah halus, jadi latar bergradasi ikut terganti.
 */
internal fun keepGlyphTile(src: Bitmap, color: Int): Bitmap {
    val w = src.width
    val h = src.height
    val n = w * h
    val px = IntArray(n).also { src.getPixels(it, 0, w, 0, 0, w, h) }

    fun dist(a: Int, b: Int) = maxOf(
        abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)),
        abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)),
        abs((a and 0xFF) - (b and 0xFF)),
    )

    var body = 0
    for (p in px) if ((p ushr 24) >= 90) body++
    // Logo tanpa kotak: seluruhnya logo, tinggal ditaruh di atas kotak berwarna.
    val tiled = body >= n * 0.6f
    val bg = BooleanArray(n)
    // Warna latar lama di tiap piksel latar, dipakai untuk menghaluskan tepi logo.
    val from = IntArray(n)

    if (tiled) {
        // Jarak dari tepi bentuk ikon: bingkai / kilap tipis di tepi ikut dianggap latar.
        val rim = maxOf(2, (w * 0.04f).toInt())
        val depth = IntArray(n) { if ((px[it] ushr 24) < 90) 0 else w }
        fun at(x: Int, y: Int) = if (x < 0 || y < 0 || x >= w || y >= h) 0 else depth[y * w + x]
        for (y in 0 until h) for (x in 0 until w) depth[y * w + x] = minOf(depth[y * w + x], at(x - 1, y) + 1, at(x, y - 1) + 1)
        for (y in h - 1 downTo 0) for (x in w - 1 downTo 0) depth[y * w + x] = minOf(depth[y * w + x], at(x + 1, y) + 1, at(x, y + 1) + 1)

        val ring = ArrayList<Int>()
        for (i in 0 until n) if (depth[i] > rim && depth[i] <= rim * 3) ring.add(i)
        fun key(p: Int) = (((p shr 21) and 7) shl 6) or (((p shr 13) and 7) shl 3) or ((p shr 5) and 7)
        val groups = ring.groupBy { key(px[it]) }.values
        val main = groups.maxByOrNull { it.size }.orEmpty()
        val base = if (main.isEmpty()) 0 else px[main[main.size / 2]]

        val queue = IntArray(n)
        var head = 0
        var tail = 0
        fun add(i: Int) {
            bg[i] = true
            from[i] = px[i]
            queue[tail++] = i
        }
        for (i in ring) if (dist(px[i], base) < 70) add(i)
        while (head < tail) {
            val i = queue[head++]
            val x = i % w
            fun grow(j: Int) {
                if (!bg[j] && depth[j] > 0 && dist(px[j], from[i]) < 14 && dist(px[j], base) < 115) add(j)
            }
            if (x > 0) grow(i - 1)
            if (x < w - 1) grow(i + 1)
            if (i >= w) grow(i - w)
            if (i < n - w) grow(i + w)
        }
        for (i in 0 until n) if (depth[i] == 0) bg[i] = true
        for (i in 0 until n) {
            // Lubang di dalam logo yang warnanya sama dengan latar, dan bingkai tepi yang mirip latar.
            // Gambar yang memang sampai ke tepi (kepala Catatan, jalan Maps) dibiarkan utuh.
            if (!bg[i] && (dist(px[i], base) < 24 || (depth[i] <= rim && dist(px[i], base) < 70))) {
                bg[i] = true
                from[i] = px[i]
            }
        }
    }

    fun tile(shift: Int, k: Float) = (((color shr shift) and 0xFF) * k).toInt().coerceIn(0, 255)
    val out = IntArray(n)
    for (y in 0 until h) {
        val k = 1.12f - 0.26f * y / h
        val r = tile(16, k)
        val g = tile(8, k)
        val b = tile(0, k)
        val plate = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        for (x in 0 until w) {
            val i = y * w + x
            if (bg[i]) {
                out[i] = plate
                continue
            }
            val p = px[i]
            val a = (p ushr 24) / 255f
            // Piksel tepi logo masih membawa sedikit warna latar lama: buang bagian itu.
            var old = 0
            var near = false
            if (tiled) {
                for (d in 1..2) {
                    val j = when {
                        x >= d && bg[i - d] -> i - d
                        x < w - d && bg[i + d] -> i + d
                        y >= d && bg[i - d * w] -> i - d * w
                        y < h - d && bg[i + d * w] -> i + d * w
                        else -> -1
                    }
                    if (j >= 0) {
                        old = from[j]
                        near = true
                        break
                    }
                }
            }
            val spill = if (near) 1f - (dist(p, old) / 110f).coerceIn(0f, 1f) else 0f
            fun mix(shift: Int, under: Int): Int {
                val c = ((p shr shift) and 0xFF) + (under - ((old shr shift) and 0xFF)) * spill
                return (under + (c.coerceIn(0f, 255f) - under) * a + 0.5f).toInt().coerceIn(0, 255)
            }
            out[i] = (0xFF shl 24) or (mix(16, r) shl 16) or (mix(8, g) shl 8) or mix(0, b)
        }
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true)
}
