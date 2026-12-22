package com.hoisly.launcher.lockscreen

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint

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

    private const val GW = 104
    private const val GH = 208
    private val fields = android.util.LruCache<String, FloatArray>(64)

    /** Peta jarak bertanda (+ di dalam angka) dari kontur yang dipaskan ke kotak satuan. */
    private fun field(cs: List<FloatArray>, r: RectF, key: String): FloatArray = fields.get(key) ?: run {
        val bmp = Bitmap.createBitmap(GW, GH, Bitmap.Config.ARGB_8888)
        val p = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            for (c in cs) {
                for (i in 0 until N) {
                    val x = 4f + (c[i * 2] - r.left) / r.width() * (GW - 9)
                    val y = 4f + (c[i * 2 + 1] - r.top) / r.height() * (GH - 9)
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
        }
        Canvas(bmp).drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG))
        val px = IntArray(GW * GH).also { bmp.getPixels(it, 0, GW, 0, 0, GW, GH) }
        bmp.recycle()
        val inside = BooleanArray(px.size) { (px[it] ushr 24) >= 128 }
        fun dist(target: Boolean): FloatArray {
            val d = FloatArray(px.size) { if (inside[it] == target) 0f else 1e4f }
            fun relax(i: Int, x: Int, y: Int, w: Float) {
                if (x in 0 until GW && y in 0 until GH) d[i] = minOf(d[i], d[y * GW + x] + w)
            }
            for (step in intArrayOf(1, -1)) for (k in px.indices) {
                val i = if (step == 1) k else px.size - 1 - k
                val x = i % GW; val y = i / GW
                relax(i, x - step, y, 1f); relax(i, x, y - step, 1f)
                relax(i, x - step, y - step, 1.414f); relax(i, x + step, y - step, 1.414f)
            }
            return d
        }
        val out = dist(false); val inn = dist(true)
        FloatArray(px.size) { if (inside[it]) out[it] - 0.5f else 0.5f - inn[it] }.also { fields.put(key, it) }
    }

    private fun boundsOf(cs: List<FloatArray>): RectF {
        val r = RectF(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
        for (c in cs) for (i in 0 until N) {
            r.left = minOf(r.left, c[i * 2]); r.right = maxOf(r.right, c[i * 2])
            r.top = minOf(r.top, c[i * 2 + 1]); r.bottom = maxOf(r.bottom, c[i * 2 + 1])
        }
        return r
    }

    /** Garis batas nol (marching squares), disambung jadi loop tertutup lalu dipetakan ke [r]. */
    private fun trace(f: FloatArray, r: RectF, out: Path) {
        val next = HashMap<Int, Int>()
        val pts = HashMap<Int, Pair<Float, Float>>()
        for (y in 0 until GH - 1) for (x in 0 until GW - 1) {
            val i = y * GW + x
            val v = floatArrayOf(f[i], f[i + 1], f[i + GW + 1], f[i + GW])
            val cx = intArrayOf(x, x + 1, x + 1, x)
            val cy = intArrayOf(y, y, y + 1, y + 1)
            val ids = intArrayOf(i * 2, (i + 1) * 2 + 1, (i + GW) * 2, i * 2 + 1)
            var from = -1
            val tos = ArrayList<Int>(2); val froms = ArrayList<Int>(2); val order = ArrayList<Pair<Int, Boolean>>(4)
            for (e in 0 until 4) {
                val g = (e + 1) % 4
                if ((v[e] > 0f) == (v[g] > 0f)) continue
                val t = v[e] / (v[e] - v[g])
                pts[ids[e]] = (cx[e] + (cx[g] - cx[e]) * t) to (cy[e] + (cy[g] - cy[e]) * t)
                order.add(ids[e] to (v[e] > 0f))
            }
            for ((k, o) in order.withIndex()) if (o.second) next[o.first] = order[(k + 1) % order.size].first
        }
        while (next.isNotEmpty()) {
            val start = next.keys.first()
            var id = start
            var first = true
            while (true) {
                val p = pts[id] ?: break
                val x = r.left + (p.first - 4f) / (GW - 9) * r.width()
                val y = r.top + (p.second - 4f) / (GH - 9) * r.height()
                if (first) out.moveTo(x, y) else out.lineTo(x, y)
                first = false
                id = next.remove(id) ?: break
            }
            out.close()
        }
    }

    /** Transisi = campuran peta jarak per angka: tidak ada pasangan titik, jadi tidak bisa melintir. */
    fun morph(ctx: Context, text: String, from: Path, t: Float): Path {
        if (t <= 0f) return from
        val ink = RectF().also { from.computeBounds(it, true) }
        // Kontur SF dikelompokkan per karakter (yang rentang x-nya bertumpuk).
        val groups = mutableListOf<MutableList<FloatArray>>()
        var right = -Float.MAX_VALUE
        for (c in contours(from).sortedBy { boundsOf(listOf(it)).left }) {
            val b = boundsOf(listOf(c))
            if (groups.isEmpty() || b.left > right) groups.add(mutableListOf(c)) else groups.last().add(c)
            right = maxOf(right, b.right)
        }
        val table = load(ctx)
        val all = target(table, text, ink)
        var at = 0
        val goals = text.mapNotNull { ch ->
            val d = Character.digit(ch, 10)
            val key = if (d >= 0) '0' + d else ch
            table[key]?.let { g -> key to all.subList(at, at + g.c.size).also { at += g.c.size } }
        }
        // Sudah panjang penuh: pakai vektor i26 asli (tajam), bukan hasil grid.
        if (t >= 0.999f) return Path().apply {
            fillType = Path.FillType.EVEN_ODD
            for (c in all) {
                moveTo(c[0], c[1])
                for (i in 1 until N) lineTo(c[i * 2], c[i * 2 + 1])
                close()
            }
        }
        if (groups.size != goals.size) return from
        val out = Path().apply { fillType = Path.FillType.EVEN_ODD }
        goals.forEachIndexed { n, (key, goal) ->
            val a = boundsOf(groups[n]); val b = boundsOf(goal)
            val fa = field(groups[n], a, "a$key${(a.height() / a.width() * 20).toInt()}")
            val fb = field(goal, b, "b$key${(b.height() / b.width() * 20).toInt()}")
            val box = RectF(
                a.left + (b.left - a.left) * t, a.top + (b.top - a.top) * t,
                a.right + (b.right - a.right) * t, a.bottom + (b.bottom - a.bottom) * t,
            )
            trace(FloatArray(GW * GH) { fa[it] + (fb[it] - fa[it]) * t }, box, out)
        }
        return out
    }
}
