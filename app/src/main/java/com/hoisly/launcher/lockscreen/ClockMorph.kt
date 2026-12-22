package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import org.json.JSONObject
import kotlin.math.hypot

/** Morph halus: angka SF (jam pendek) -> angka Hoisly asli (jam panjang). Satu bentuk, bukan crossfade dua font. */
internal object ClockMorph {
    private const val N = 240
    private class Old(val adv: Float, val s: FloatArray, val c: List<FloatArray>)
    private var table: Map<Char, Old>? = null

    private fun load(c: Context) = table ?: run {
        val j = JSONObject(c.assets.open("jam_panjang.json").bufferedReader().use { it.readText() })
        j.keys().asSequence().associate { key ->
            val o = j.getJSONObject(key)
            val s = o.getJSONArray("s")
            val cs = o.getJSONArray("c")
            key[0] to Old(o.getDouble("a").toFloat(), FloatArray(s.length()) { s.getDouble(it).toFloat() },
                List(cs.length()) { n -> cs.getJSONArray(n).let { a -> FloatArray(a.length()) { a.getDouble(it).toFloat() } } })
        }.also { table = it }
    }

    /** 0 di ukuran terkecil, 1 saat sudah panjang (smootherstep, jadi awal dan akhirnya tidak terasa). */
    fun progress(w: Float, h: Float): Float {
        val t = ((h / w * 528f - 250f) / (560f - 250f)).coerceIn(0f, 1f)
        return t * t * t * (t * (t * 6f - 15f) + 10f)
    }

    private fun contours(p: Path): MutableList<FloatArray> {
        val out = mutableListOf<FloatArray>()
        val m = PathMeasure(p, true)
        val pos = FloatArray(2)
        do {
            val len = m.length
            if (len > 1f) out += FloatArray(N * 2).also { a ->
                for (i in 0 until N) { m.getPosTan(len * i / N, pos, null); a[i * 2] = pos[0]; a[i * 2 + 1] = pos[1] }
            }
        } while (m.nextContour())
        return out
    }

    private fun center(a: FloatArray): Pair<Float, Float> {
        var x = 0f; var y = 0f
        for (i in 0 until N) { x += a[i * 2]; y += a[i * 2 + 1] }
        return x / N to y / N
    }

    private fun area(a: FloatArray): Float {
        var s = 0f
        for (i in 0 until N) { val j = (i + 1) % N; s += a[i * 2] * a[j * 2 + 1] - a[j * 2] * a[i * 2 + 1] }
        return s
    }

    private fun normalized(a: FloatArray): FloatArray {
        val lo = floatArrayOf(Float.MAX_VALUE, Float.MAX_VALUE); val hi = floatArrayOf(-Float.MAX_VALUE, -Float.MAX_VALUE)
        a.forEachIndexed { k, v -> lo[k % 2] = minOf(lo[k % 2], v); hi[k % 2] = maxOf(hi[k % 2], v) }
        return FloatArray(a.size) { (a[it] - lo[it % 2]) / (hi[it % 2] - lo[it % 2]).coerceAtLeast(1f) }
    }

    /** Pasangkan titik sepanjang kontur (posisi + arah tepi) supaya bentuk tengah tidak terpelintir. */
    private fun dtw(x: FloatArray, y: FloatArray, pts: FloatArray): FloatArray {
        fun tangents(a: FloatArray) = FloatArray(N * 2) {
            val i = it / 2; val q = (i + 3) % N; val r = (i + N - 3) % N
            val u = a[q * 2] - a[r * 2]; val v = a[q * 2 + 1] - a[r * 2 + 1]
            (if (it % 2 == 0) u else v) / hypot(u, v).coerceAtLeast(1e-6f)
        }
        val tx = tangents(x); val ty = tangents(y)
        val d = FloatArray(N * N)
        for (i in 0 until N) for (j in 0 until N) {
            val dx = x[i * 2] - y[j * 2]; val dy = x[i * 2 + 1] - y[j * 2 + 1]
            val c = dx * dx + dy * dy + 0.12f * (1f - tx[i * 2] * ty[j * 2] - tx[i * 2 + 1] * ty[j * 2 + 1])
            d[i * N + j] = c + when {
                i > 0 && j > 0 -> minOf(d[(i - 1) * N + j - 1], d[(i - 1) * N + j], d[i * N + j - 1])
                i > 0 -> d[(i - 1) * N + j]
                j > 0 -> d[j - 1]
                else -> 0f
            }
        }
        val sum = FloatArray(N * 2); val n = IntArray(N)
        var i = N - 1; var j = N - 1
        while (true) {
            sum[j * 2] += pts[i * 2]; sum[j * 2 + 1] += pts[i * 2 + 1]; n[j]++
            if (i == 0 && j == 0) break
            val diag = if (i > 0 && j > 0) d[(i - 1) * N + j - 1] else Float.MAX_VALUE
            val up = if (i > 0) d[(i - 1) * N + j] else Float.MAX_VALUE
            val left = if (j > 0) d[i * N + j - 1] else Float.MAX_VALUE
            if (diag <= up && diag <= left) { i--; j-- } else if (up < left) i-- else j--
        }
        return FloatArray(N * 2) { sum[it] / n[it / 2] }
    }

    private fun target(t: Map<Char, Old>, text: String, box: RectF): List<FloatArray> {
        val chars = text.mapNotNull { ch -> val d = Character.digit(ch, 10); t[if (d >= 0) '0' + d else ch] }
        val total = chars.fold(0f) { s, g -> s + g.adv }
        var x = 0f
        val raw = chars.flatMap { g ->
            val at = x; x += g.adv
            g.c.map { c -> Triple(g, at, c) }
        }
        if (raw.isEmpty() || total <= 0f) return emptyList()
        var l = Float.MAX_VALUE; var r = -Float.MAX_VALUE
        for ((_, at, c) in raw) for (i in 0 until N) { l = minOf(l, at + c[i * 2]); r = maxOf(r, at + c[i * 2]) }
        val sx = box.width() / (r - l)
        val extra = box.height() - 1000f * sx
        return raw.map { (g, at, c) ->
            FloatArray(N * 2) { k ->
                if (k % 2 == 0) box.left + (at + c[k] - l) * sx
                else if (extra <= 0f) box.top + c[k] / 1000f * box.height()
                else {
                    // Hanya batang tegak yang memanjang; lengkung dan batang datar tetap tebalnya.
                    val v = (c[k] / 10f).coerceIn(0f, 99.999f); val i = v.toInt()
                    box.top + c[k] * sx + extra * (g.s[i] + (g.s[i + 1] - g.s[i]) * (v - i))
                }
            }
        }
    }

    fun morph(ctx: Context, text: String, from: Path, t: Float): Path {
        if (t <= 0f) return from
        val ink = RectF().also { from.computeBounds(it, true) }
        val src = contours(from)
        val out = Path().apply { fillType = Path.FillType.EVEN_ODD }
        fun emit(a: FloatArray) {
            // Kurva kuadrat lewat titik tengah: tepi mulus, tanpa sudut patah antar titik.
            out.moveTo((a[0] + a[N * 2 - 2]) / 2f, (a[1] + a[N * 2 - 1]) / 2f)
            for (i in 0 until N) {
                val j = (i + 1) % N
                out.quadTo(a[i * 2], a[i * 2 + 1], (a[i * 2] + a[j * 2]) / 2f, (a[i * 2 + 1] + a[j * 2 + 1]) / 2f)
            }
            out.close()
        }
        fun shrink(a: FloatArray, k: Float) {
            val (cx, cy) = center(a)
            emit(FloatArray(N * 2) { val c = if (it % 2 == 0) cx else cy; c + (a[it] - c) * k })
        }
        for (b in target(load(ctx), text, ink).sortedByDescending { kotlin.math.abs(area(it)) }) {
            val (bx, by) = center(b)
            val a = src.minByOrNull { val (x, y) = center(it); hypot(x - bx, (y - by) * 0.5f) }
            if (a == null || kotlin.math.abs(center(a).first - bx) > ink.width() / 10f) { shrink(b, t); continue }
            src.remove(a)
            val na = normalized(a); val nb = normalized(b)
            val dir = if (area(a) * area(b) >= 0f) 1 else -1
            var best = 0; var cost = Float.MAX_VALUE
            for (s in 0 until N) {
                var sum = 0f
                for (i in 0 until N step 4) {
                    val j = Math.floorMod(s + dir * i, N)
                    val dx = na[j * 2] - nb[i * 2]; val dy = na[j * 2 + 1] - nb[i * 2 + 1]
                    sum += dx * dx + dy * dy
                }
                if (sum < cost) { cost = sum; best = s }
            }
            val m = dtw(FloatArray(N * 2) { na[Math.floorMod(best + dir * (it / 2), N) * 2 + it % 2] }, nb,
                FloatArray(N * 2) { a[Math.floorMod(best + dir * (it / 2), N) * 2 + it % 2] })
            emit(FloatArray(N * 2) { k -> m[k] + (b[k] - m[k]) * t })
        }
        src.forEach { shrink(it, 1f - t) }
        return out
    }
}
