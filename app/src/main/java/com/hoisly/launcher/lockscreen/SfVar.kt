package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RectF
import android.util.LruCache
import org.json.JSONObject
import kotlin.math.pow
import kotlin.math.roundToInt

/** Jam SF Pro variable, rumus sama dengan jam-tarik-sfpro.html (kotak 528 lebar, tinggi 130..700). */
internal object SfVar {
    private const val W = 528f
    private const val H0 = 130f
    private const val HTML_H1 = 480f // sampai sini kurva tebal persis HTML
    private const val H1 = 700f // lebih panjang dari HTML, tebalnya tetap 280
    private const val CAP = 1443f / 2048f
    private const val PULL = 2f // sama dengan CLOCK_PULL_RANGE

    private const val INK_W = 500f
    /** Tinggi terkecil jam (kotak selebar [W]): titik bentuk angka sudah berganti jadi ramping untuk semua menit. */
    internal const val H_MIN = 236f

    /** Titik angka SF Pro pada master font (assets/jam_sf.json): tinggal interpolasi, tanpa membuat Typeface saat ditarik. */
    private class Glyph(val ends: IntArray, val on: String, val masters: List<FloatArray>)
    private class Table(val glyphs: Map<Char, Glyph>, val kern: List<Map<String, Float>>)

    private val WGHT = floatArrayOf(1f, 400f, 1000f)
    private val WDTH = floatArrayOf(30f, 59f, 60f, 100f, 150f)

    @Volatile private var table: Table? = null
    private val cache = LruCache<String, Pair<Path, RectF>>(96)

    private fun load(c: Context): Table = table ?: run {
        val json = JSONObject(c.assets.open("jam_sf.json").bufferedReader().use { it.readText() })
        val g = json.getJSONObject("g")
        val glyphs = g.keys().asSequence().associate { key ->
            val o = g.getJSONObject(key)
            val e = o.getJSONArray("e")
            val m = o.getJSONArray("p")
            key[0] to Glyph(
                IntArray(e.length()) { e.getInt(it) }, o.getString("f"),
                List(m.length()) { i -> m.getJSONArray(i).let { a -> FloatArray(a.length()) { a.getDouble(it).toFloat() } } },
            )
        }
        val k = json.getJSONArray("k")
        val kern = List(k.length()) { i -> k.getJSONObject(i).let { o -> o.keys().asSequence().associateWith { o.getDouble(it).toFloat() } } }
        Table(glyphs, kern).also { table = it }
    }

    /** 4 master terdekat beserta bobotnya (bilinear, sama dengan cara font variable menghitung). */
    private fun mix(wght: Float, wdth: Float): List<Pair<Int, Float>> {
        val i = if (wght < WGHT[1]) 0 else 1
        var j = 0
        while (j < WDTH.size - 2 && wdth > WDTH[j + 1]) j++
        val a = ((wght - WGHT[i]) / (WGHT[i + 1] - WGHT[i])).coerceIn(0f, 1f)
        val b = ((wdth - WDTH[j]) / (WDTH[j + 1] - WDTH[j])).coerceIn(0f, 1f)
        val n = WDTH.size
        return listOf(
            i * n + j to (1f - a) * (1f - b), i * n + j + 1 to (1f - a) * b,
            (i + 1) * n + j to a * (1f - b), (i + 1) * n + j + 1 to a * b,
        )
    }

    /** Angka bahasa lain dipetakan ke 0-9; titik dua di antara angka memakai versi terangkat (fitur calt font). */
    private fun keys(text: String): List<Char> = text.mapIndexed { i, ch ->
        val d = Character.digit(ch, 10)
        when {
            d >= 0 -> '0' + d
            ch == ':' && text.getOrNull(i - 1)?.isDigit() == true && text.getOrNull(i + 1)?.isDigit() == true -> '^'
            else -> ch
        }
    }

    private fun value(g: Glyph, m: List<Pair<Int, Float>>, i: Int): Float {
        var v = 0f
        for ((k, w) in m) v += g.masters[k][i] * w
        return v
    }

    private fun advance(t: Table, chars: List<Char>, m: List<Pair<Int, Float>>): Float {
        var x = 0f
        chars.forEachIndexed { i, ch ->
            val g = t.glyphs[ch] ?: return@forEachIndexed
            x += value(g, m, 0)
            if (i + 1 < chars.size) x += HoislyClockTune.gap * 260f
            if (i + 1 < chars.size) for ((k, w) in m) x += (t.kern[k]["$ch${chars[i + 1]}"] ?: 0f) * w
        }
        return x
    }

    private fun fitWdth(t: Table, chars: List<Char>, wght: Float, target: Float): Float {
        var lo = 30f
        var hi = 150f
        repeat(12) {
            val mid = (lo + hi) / 2f
            if (advance(t, chars, mix(wght, mid)) > target) hi = mid else lo = mid
        }
        return lo
    }

    /** Kontur TrueType (kurva kuadratik) ke Path. Satuan font, sumbu y ke bawah. */
    private fun addGlyph(out: Path, g: Glyph, m: List<Pair<Int, Float>>, penX: Float) {
        var start = 0
        for (end in g.ends) {
            val n = end - start + 1
            val xs = FloatArray(n) { penX + value(g, m, 1 + 2 * (start + it)) }
            val ys = FloatArray(n) { -value(g, m, 2 + 2 * (start + it)) }
            val on = BooleanArray(n) { g.on[start + it] == '1' }
            val first = on.indexOfFirst { it }
            if (first >= 0) {
                out.moveTo(xs[first], ys[first])
                var ctrl = -1
                for (s in 1..n) {
                    val i = (first + s) % n
                    if (on[i]) {
                        if (ctrl < 0) out.lineTo(xs[i], ys[i]) else out.quadTo(xs[ctrl], ys[ctrl], xs[i], ys[i])
                        ctrl = -1
                    } else {
                        if (ctrl >= 0) out.quadTo(xs[ctrl], ys[ctrl], (xs[ctrl] + xs[i]) / 2f, (ys[ctrl] + ys[i]) / 2f)
                        ctrl = i
                    }
                }
                out.close()
            }
            start = end + 1
        }
    }

    fun smallInk(): Pair<Float, Float> = W to H_MIN

    /** Path di kotak (0,0,boxW,boxH). boxW/boxH <= 0 = ukuran kecil alami. weight -1..1 = slider tebal (0 = persis HTML). */
    fun outline(c: Context, text: String, weight: Float, boxW: Float, boxH: Float): Pair<Path, RectF> {
        val bw = if (boxW > 0f) boxW else W
        val bh = if (boxH > 0f) boxH else bw * H_MIN / W
        val key = "$text|${weight}|${bw.roundToInt()}|${bh.roundToInt()}|${HoislyClockTune.gap}"
        cache.get(key)?.let { return it }
        val t = load(c)
        val unit = bw / W
        val h = (bh / unit).coerceIn(H0, H1)
        val pull = ((h - H0) / (HTML_H1 - H0)).coerceIn(0f, 1f)
        val wght = (760f - 480f * pull.pow(0.8f) + weight * 240f).coerceIn(40f, 1000f)
        val size = (h - 8f) / CAP
        val chars = keys(text)
        val m = mix(wght, fitWdth(t, chars, wght, (W - 8f) * 2048f / size))
        val out = Path().apply { fillType = Path.FillType.EVEN_ODD } // lubang angka 9/6/8/0 tidak tertutup
        var x = 0f
        chars.forEachIndexed { i, ch ->
            val g = t.glyphs[ch] ?: return@forEachIndexed
            val one = Path().also { addGlyph(it, g, m, x) }
            // Kontur yang tumpang tindih digabung supaya tepi kaca tidak bergaris di dalam angka.
            out.addPath(Path().apply { if (!op(one, Path(), Path.Op.UNION)) set(one) })
            x += value(g, m, 0)
            if (i + 1 < chars.size) x += HoislyClockTune.gap * 260f
            if (i + 1 < chars.size) for ((k, w) in m) x += (t.kern[k]["$ch${chars[i + 1]}"] ?: 0f) * w
        }
        val ink = RectF().also { out.computeBounds(it, true) }
        val sy = bh / h
        // Lebar tinta SELALU sama di semua tinggi dan semua menit, jadi jarak ke bezel tidak berubah.
        out.transform(Matrix().apply {
            setTranslate(-ink.left, 0f)
            postScale(INK_W * unit / ink.width().coerceAtLeast(1f), size / 2048f * sy)
            postTranslate((W - INK_W) / 2f * unit, (h - 4f) * sy)
        })
        return (out to RectF(0f, 0f, bw, bh)).also { cache.put(key, it) }
    }

    private fun limits(screenW: Float, maxH: Float): Triple<Float, Float, Float> {
        val w = screenW * W / 604f
        val small = w * H_MIN / W // batas terkecil jam
        return Triple(w, small, maxOf(small, minOf(maxH, w * H1 / W)))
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
