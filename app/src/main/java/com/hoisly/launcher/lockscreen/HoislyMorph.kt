package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import org.json.JSONObject
import kotlin.math.abs

/**
 * Jam Hoisly: kecil = SF UI Text Bold, ditarik ke bawah = angka tinggi Hoisly (versi fixed).
 * assets/hoisly_morph.json berisi titik kedua font yang sudah dipasangkan sudut ke sudut,
 * jadi di sini tinggal interpolasi (tidak ada takik di tengah transisi).
 */
internal object HoislyMorph {
    private class Glyph(val smallAdv: Float, val tallAdv: Float, val contours: List<Pair<FloatArray, FloatArray>>, val tall: List<FloatArray>)
    private class Table(val smallAspect: Float, val tallAspect: Float, val glyphs: Map<Char, Glyph>)

    @Volatile private var table: Table? = null

    private fun load(context: Context): Table? = table ?: runCatching {
        val json = JSONObject(context.assets.open("hoisly_morph.json").bufferedReader().use { it.readText() })
        val d = json.getJSONObject("d")
        val glyphs = d.keys().asSequence().associate { key ->
            val g = d.getJSONObject(key)
            val w = g.getJSONArray("w")
            val c = g.getJSONArray("c")
            val x = g.getJSONArray("x")
            val tall = List(x.length()) { i -> x.getJSONArray(i).let { p -> FloatArray(p.length()) { p.getInt(it) / 10000f } } }
            key[0] to Glyph(w.getDouble(0).toFloat(), w.getDouble(1).toFloat(), List(c.length()) { i ->
                val pair = c.getJSONArray(i)
                val (a, b) = List(2) { f ->
                    val p = pair.getJSONArray(f)
                    FloatArray(p.length()) { p.getInt(it) / 10000f }
                }
                a to b
            }, tall)
        }
        Table(json.getDouble("ra").toFloat(), json.getDouble("rb").toFloat(), glyphs).also { table = it }
    }.onFailure { android.util.Log.e("HoislyMorph", "tabel jam gagal dibaca", it) }.getOrNull()

    /** Tinggi/lebar tempat morph selesai: di bawah ini bentuknya masih campuran dua font. */
    fun morphEnd(context: Context): Float = load(context)?.let { endAspect(it) } ?: 0f

    private fun endAspect(t: Table) = t.tallAspect.coerceIn(t.smallAspect * 1.6f, t.smallAspect * 4f)

    /** Cadangan kalau tabel gagal dibaca: huruf tebal bawaan, jadi lockscreen tidak pernah crash. */
    private fun fallback(text: String, boxW: Float, boxH: Float): Pair<Path, RectF> {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 1000f; typeface = android.graphics.Typeface.DEFAULT_BOLD }
        val path = Path().also { p.getTextPath(text, 0, text.length, 0f, 0f, it) }
        val r = RectF().also { path.computeBounds(it, true) }
        val w = if (boxW > 0f) boxW else r.width()
        val h = if (boxH > 0f) boxH else r.height()
        path.transform(Matrix().apply { setTranslate(-r.left, -r.top); postScale(w / r.width().coerceAtLeast(1f), h / r.height().coerceAtLeast(1f)) })
        return path to RectF(0f, 0f, w, h)
    }

    /** Ukuran mode kecil (SF UI Bold), satuan 1000. */
    fun smallInk(context: Context): Pair<Float, Float> = 1000f to 1000f * (load(context)?.smallAspect ?: 0.25f)

    /** Path pas di kotak (0,0,w,h). w/h <= 0 = mode kecil ukuran alaminya. */
    fun outline(context: Context, text: String, weight: Float, boxW: Float, boxH: Float): Pair<Path, RectF> {
        val t = load(context) ?: return fallback(text, boxW, boxH)
        val w = if (boxW > 0f) boxW else 1000f
        val h = if (boxH > 0f) boxH else w * t.smallAspect
        // Morph selesai di proporsi asli angka Hoisly, jadi angka tinggi tidak pernah tampil gepeng.
        val end = endAspect(t)
        val u = ((h / w - t.smallAspect) / (end - t.smallAspect)).coerceIn(0f, 1f)
        val m = u * u * (3f - 2f * u)
        val out = Path().apply { fillType = Path.FillType.EVEN_ODD }
        var smallX = 0f
        var tallX = 0f
        for (ch in text) {
            // Angka dari bahasa lain (Arab, Bengali, dll) dipetakan ke 0-9 supaya jam tidak kosong.
            val digit = Character.digit(ch, 10)
            val g = t.glyphs[if (digit >= 0) '0' + digit else ch] ?: continue
            // Panjang penuh: garis luar asli font Hoisly (hanya geriginya dirapikan).
            val shapes = if (m >= 0.999f) g.tall.map { it to it } else g.contours
            val fromX = if (m >= 0.999f) tallX else smallX
            for ((a, b) in shapes) {
                var i = 0
                while (i < a.size) {
                    val x = (a[i] + fromX) * (1f - m) + (b[i] + tallX) * m
                    val y = a[i + 1] * (1f - m) + b[i + 1] * m
                    if (i == 0) out.moveTo(x, y) else out.lineTo(x, y)
                    i += 2
                }
                out.close()
            }
            smallX += g.smallAdv
            tallX += g.tallAdv
        }
        out.transform(Matrix().apply { setScale(w, h) })
        if (weight != 0f) {
            val stroke = Paint().apply {
                style = Paint.Style.STROKE; strokeWidth = abs(weight) * w * 0.012f; strokeJoin = Paint.Join.ROUND
            }
            val edge = Path()
            stroke.getFillPath(out, edge)
            out.op(edge, if (weight > 0f) Path.Op.UNION else Path.Op.DIFFERENCE)
        }
        return out to RectF(0f, 0f, w, h)
    }
}
