package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.LruCache
import java.io.DataInputStream
import kotlin.math.roundToInt

/** Tata letak jam lock screen (kotak 528 lebar); angka = outline asli hoisly_lock_date (kecil) yang morph ke hoisly_lock_clock (tinggi). */
internal object SfVar {
    private const val W = 528f
    /** Lebar kotak gambar. */
    internal const val BOX_W = 528f
    /** Ruang aman atas/bawah: lengkung angka + tepi kaca tidak boleh menyentuh batas kotak. */
    private const val PAD_Y = 16f
    private const val H1 = 799f // tinggi kotak terbesar (satuan desain)
    private const val PULL = 2f // sama dengan CLOCK_PULL_RANGE
    /** Tinggi terkecil jam = proporsi acuan iOS (angka 159 : jam 534). */
    internal const val H_MIN = 200f
    private const val H0 = H_MIN
    private val cache = LruCache<String, Pair<Path, RectF>>(96)

    private class Digit(val rs: Float, val rt: Float, val ws: Float, val wt: Float, val contours: List<FloatArray>)
    private var digits: List<Digit>? = null

    /** Data morph: per titik (x kecil, y kecil, x tinggi, y tinggi), dinormalkan ke kotak angka. */
    private fun load(c: Context): List<Digit> = digits ?: DataInputStream(c.assets.open("clock_morph.bin").buffered()).use { s ->
        List(10) {
            val rs = s.readFloat(); val rt = s.readFloat(); val ws = s.readFloat(); val wt = s.readFloat()
            Digit(rs, rt, ws, wt, List(s.readInt()) { FloatArray(s.readInt() * 4) { s.readFloat() } })
        }
    }.also { digits = it }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    fun smallInk(): Pair<Float, Float> = BOX_W to H_MIN

    /** Path di kotak (0,0,boxW,boxH). boxW/boxH <= 0 = ukuran kecil alami. */
    fun outline(c: Context, text: String, weight: Float, boxW: Float, boxH: Float): Pair<Path, RectF> {
        val bw = if (boxW > 0f) boxW else BOX_W
        val bh = if (boxH > 0f) boxH else bw * H_MIN / BOX_W
        val gap = ClockGlassParams.gap
        val key = "$text|$weight|${bw.roundToInt()}|${bh.roundToInt()}|$gap"
        cache.get(key)?.let { return it }
        val unit = bw / BOX_W
        val h = (bh / unit).coerceIn(H0, H1)
        val capH = h - 2f * PAD_Y
        val all = load(c)
        val values = text.mapNotNull { ch -> Character.digit(ch, 10).takeIf { it >= 0 } }
        val colons = text.count { it == ':' }
        val extra = gap * 3f
        /** Lebar total dalam satuan "lebar angka 0". */
        fun units(list: List<Int>, tall: Boolean) =
            list.sumOf { (if (tall) all[it].wt else all[it].ws).toDouble() }.toFloat() + colons * 0.28f + (list.size + colons - 1).coerceAtLeast(0) * 0.11f
        // Lebar 0 dipilih supaya jam mepet pinggir; angka sempit (11:11) dibatasi agar ukurannya tidak melonjak.
        fun zero(tall: Boolean): Float {
            val ref = units(List(values.size) { 0 }, tall)
            return (520f - extra * (values.size + colons - 1).coerceAtLeast(0)) / maxOf(units(values, tall), ref * 0.88f, 0.01f)
        }
        val zs = zero(false)
        val zt = zero(true)
        val from = zs * all[0].rs
        val to = maxOf(from + 1f, zt * 3.9f)
        val u = ((capH - from) / (to - from)).coerceIn(0f, 1f)
        val m = u * u * (3f - 2f * u)
        val z = lerp(zs, zt, m)
        // Jam pendek: perkecil rata (bentuk tetap) kalau tinggi kotak kurang.
        val shrink = minOf(1f, capH / from)
        val space = 0.11f * z + extra
        val colon = 0.28f * z
        val out = Path()
        var x = 0f
        for (ch in text) {
            val d = Character.digit(ch, 10)
            if (d >= 0) {
                val g = all[d]
                val ws = g.ws * zs
                val wt = g.wt * zt
                val adv = lerp(ws, wt, m)
                val natural = zt * g.rt
                val cap = 0.72f * zt
                // Memanjang: ujung lengkung tetap, hanya bagian tengah yang diperpanjang.
                fun tallY(v: Float): Float {
                    val y = v * natural
                    return when {
                        y < cap -> y
                        y > natural - cap -> capH - (natural - y)
                        else -> cap + (y - cap) * (capH - 2f * cap) / (natural - 2f * cap)
                    }
                }
                for (p in g.contours) {
                    var i = 0
                    while (i < p.size) {
                        val px = x + lerp(p[i] * ws, p[i + 2] * wt, m)
                        val sy = p[i + 1] * capH
                        val py = if (m <= 0f) sy else lerp(sy, tallY(p[i + 3]), m)
                        if (i == 0) out.moveTo(px, py) else out.lineTo(px, py)
                        i += 4
                    }
                    out.close()
                }
                x += adv + space
            } else if (ch == ':') {
                for (f in floatArrayOf(0.3f, 0.7f)) out.addCircle(x + colon / 2f, capH * f, colon * lerp(0.48f, 0.4f, m), Path.Direction.CW)
                x += colon + space
            }
        }
        val total = (x - space).coerceAtLeast(1f)
        thicken(out, weight)
        val fit = minOf(shrink, 524f / total)
        out.transform(Matrix().apply {
            setScale(fit * unit, unit * bh / (h * unit))
            postTranslate((bw - total * fit * unit) / 2f, PAD_Y * bh / h)
        })
        return (out to RectF(0f, 0f, bw, bh)).also { cache.put(key, it) }
    }

    /** Slider ketebalan: tepi dilebarkan atau dikikis, bentuk font tetap. */
    private fun thicken(path: Path, weight: Float) {
        val width = if (weight >= DEFAULT_CLOCK_WEIGHT)
            8f * ((weight - DEFAULT_CLOCK_WEIGHT) / (MAX_CLOCK_WEIGHT - DEFAULT_CLOCK_WEIGHT)).coerceIn(0f, 1f)
        else -5f * ((DEFAULT_CLOCK_WEIGHT - weight) / (DEFAULT_CLOCK_WEIGHT - MIN_CLOCK_WEIGHT)).coerceIn(0f, 1f)
        if (kotlin.math.abs(width) < 0.2f) return
        val ring = Path()
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = kotlin.math.abs(width)
            strokeJoin = Paint.Join.ROUND
        }.getFillPath(path, ring)
        path.op(ring, if (width > 0f) Path.Op.UNION else Path.Op.DIFFERENCE)
    }

    private fun limits(screenW: Float, maxH: Float): Triple<Float, Float, Float> {
        val w = screenW * BOX_W / 556f
        val small = w * H_MIN / BOX_W // batas terkecil jam
        return Triple(w, small, maxOf(small, minOf(maxH, w * H1 / BOX_W)))
    }

    fun boxSize(screenW: Float, maxH: Float, stretchY: Float): Pair<Float, Float> {
        val (w, small, tall) = limits(screenW, maxH)
        return w to small + (tall - small) * ((stretchY - 1f) / PULL).coerceIn(0f, 1f)
    }

    fun stretchFor(screenW: Float, maxH: Float, height: Float): Float {
        val (_, small, tall) = limits(screenW, maxH)
        return if (tall <= small) 1f else 1f + PULL * ((height - small) / (tall - small)).coerceIn(0f, 1f)
    }
}
