package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.LruCache
import org.json.JSONObject
import kotlin.math.roundToInt

/** Jam lock screen dari titik vektor SF Pro (kotak 528 lebar, tinggi 138..775). */
internal object SfVar {
    private const val W = 528f
    /** Lebar kotak gambar. */
    internal const val BOX_W = 528f
    /** Ruang aman atas/bawah: lengkung angka + tepi kaca tidak boleh menyentuh batas kotak. */
    private const val PAD_Y = 16f
    private const val H1 = 799f // tinggi kotak terbesar (satuan desain)
    private const val PULL = 2f // sama dengan CLOCK_PULL_RANGE
    private const val CAP_UNITS = 1443f // tinggi angka pada font
    private const val SIDE = 60f
    private const val COLON_D = 290f
    /** Lebar kotak font tinggi di layar, sudah termasuk slider "Lebar samping". */
    fun tallWidth(screenW: Float): Float = screenW * BOX_W / 604f + 2f * ClockGlassParams.widen * screenW / 1080f
    private const val FIT = 464f // lebar maju "00:00"; 18:24 jadi selebar acuan iOS
    /** Tinggi terkecil jam = proporsi acuan iOS (angka 159 : jam 534). */
    internal const val H_MIN = 162f
    private const val H0 = H_MIN
    /** Tinggi terkecil font tinggi (kotak 528 lebar). */
    private const val H_TALL = 410f
    /** Jarak tinta antar angka pada font tinggi (satuan desain). */
    private const val TALL_GAP = 28f

    fun minHeight(isTall: Boolean): Float = if (isTall) H_TALL else H_MIN

    /** Lebar jam tinggi "00:00" (satuan kotak). */
    private const val TALL_W = 520f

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
            if (i + 1 < chars.size) for ((k, w) in m) x += (t.kern[k]["$ch${chars[i + 1]}"] ?: 0f) * w
        }
        return x
    }

    /** Titik dua digambar sebagai titik yang tetap bulat walaupun angka dipanjangkan ([ratio] = skala x / skala y). */
    private fun addColon(out: Path, g: Glyph, m: List<Pair<Int, Float>>, penX: Float, ratio: Float) {
        var start = 0
        for (end in g.ends) {
            val xs = (start..end).map { penX + value(g, m, 1 + 2 * it) }
            val ys = (start..end).map { -value(g, m, 2 + 2 * it) }
            val x0 = xs.min()
            val x1 = xs.max()
            val cy = (ys.min() + ys.max()) / 2f
            val ry = (x1 - x0) / 2f * ratio
            out.addOval(x0, cy - ry, x1, cy + ry, Path.Direction.CW)
            start = end + 1
        }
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

    /** Tebal batang jam kecil (satuan kotak) di posisi slider paling tipis; jam tinggi disamakan dengan ini. */
    private const val THIN_STEM = 17f

    fun smallInk(isTall: Boolean = false): Pair<Float, Float> = BOX_W to minHeight(isTall)

    /** Path di kotak (0,0,boxW,boxH). boxW/boxH <= 0 = ukuran kecil alami. weight -1..1 = slider tebal (0 = persis acuan). */
    fun outline(c: Context, text: String, weight: Float, boxW: Float, boxH: Float, isTall: Boolean = false): Pair<Path, RectF> {
        val bw = if (boxW > 0f) boxW else BOX_W
        val bh = if (boxH > 0f) boxH else bw * minHeight(isTall) / BOX_W
        val gap = ClockGlassParams.gap
        val key = "$isTall|$text|${weight}|${bw.roundToInt()}|${bh.roundToInt()}" + "|" + gap
        cache.get(key)?.let { return it }
        val t = load(c)
        val unit = bw / BOX_W
        val h = if (isTall) (bh / unit).coerceIn(H_TALL, H1) else H0
        val capH = h - 2f * PAD_Y
        val vy = if (isTall) bh / h else minOf(bh / h, unit) // font pendek tidak pernah dimelarkan
        val out = Path().apply { fillType = Path.FillType.EVEN_ODD } // lubang angka 9/6/8/0 tidak tertutup
        fun small(): List<Path> {
            // Angka acuan pengguna (RefDigits). Skala x = y, jadi bentuknya persis.
            val k = CAP_UNITS / RefDigits.CAP
            val space = gap * 3f
            fun adv(ch: Char) = if (ch in '0'..'9') RefDigits.width(ch - '0') * k + 2f * SIDE else COLON_D + 2f * SIDE
            val chars = keys(text)
            // Skala dihitung dari "00:00" supaya ukuran tidak berubah saat menit berganti.
            val stable = keys(stableClockText(text))
            val total = stable.sumOf { adv(it).toDouble() }.toFloat() + space * (stable.size - 1)
            val scale = minOf(capH / CAP_UNITS, FIT / total.coerceAtLeast(1f))
            var x = 0f
            val parts = chars.map { ch ->
                val part = Path().apply { fillType = Path.FillType.EVEN_ODD }
                if (ch in '0'..'9') {
                    RefDigits.add(part, ch - '0', x + SIDE, k)
                } else if (ch == ':' || ch == '^') {
                    val cx = x + SIDE + COLON_D / 2f
                    part.addCircle(cx, -CAP_UNITS * 0.22f, COLON_D / 2f, Path.Direction.CW)
                    part.addCircle(cx, -CAP_UNITS * 0.68f, COLON_D / 2f, Path.Direction.CW)
                }
                x += adv(ch) + space
                part
            }
            val all = Path().apply { parts.forEach { addPath(it) } }
            val ink = RectF().also { all.computeBounds(it, true) }
            val fit = Matrix().apply {
                setTranslate(-ink.centerX(), CAP_UNITS / 2f)
                postScale(scale * unit, scale * vy)
                postTranslate(bw / 2f, h / 2f * vy)
            }
            parts.forEach { it.transform(fit) }
            // Tebal bawaan (0 .. 0.2) tidak diubah sama sekali; slider hanya menebalkan / menipiskan di luar itu.
            val extra = if (weight > 0.2f) (weight - 0.2f) * 8f else if (weight < 0f) weight * 5f else 0f
            if (extra < 0f) thin(parts, -extra * unit) else if (extra > 0f) parts.forEach { part ->
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = extra * unit; strokeJoin = Paint.Join.ROUND }
                val ring = Path()
                stroke.getFillPath(part, ring)
                part.op(ring, Path.Op.UNION)
            }
            return parts
        }
        if (isTall) tall(keys(text), weight, capH, unit, vy, bw).forEach { out.addPath(it) }
        else small().forEach { out.addPath(it) }
        // Tengahkan tinta asli (angka "1" lebih sempit dari selnya), supaya jarak kiri = kanan di semua ukuran.
        val inkNow = RectF().also { out.computeBounds(it, true) }
        if (!inkNow.isEmpty) out.offset(bw / 2f - inkNow.centerX(), 0f)
        return (out to RectF(0f, 0f, bw, bh)).also { cache.put(key, it) }
    }

    /** Angka tinggi: lebar tetap, hanya bagian lurus yang memanjang. */
    private fun tall(chars: List<Char>, weight: Float, capH: Float, unit: Float, vy: Float, bw: Float): List<Path> {
                val design = maxOf(TallClockGlyph.MIN_H, capH * TallClockGlyph.TOTAL / TALL_W)
        // Lebar dan jarak tidak pernah dihitung dari tebal di bawah 0: kalau angka disempitkan lalu dibesarkan lagi, batang tetap gemuk.
        val bold = maxOf(weight, 0f)
        var x = 0f
        val space = TALL_GAP
        val parts = mutableListOf<Path>()
        // Tebal batang di layar = (44 + extra) * sx; garis mendatar diskalakan sy, jadi dikonversi dulu.
        val width = chars.sumOf { ch ->
            when {
                ch == ':' || ch == '^' -> (TallClockGlyph.COLON + space).toDouble()
                ch in '0'..'9' -> (TallClockGlyph.CELL + 2f * TallClockGlyph.extra(bold) + space).toDouble()
                else -> 0.0
            }
        }.toFloat() - space
        val bar = (44f + TallClockGlyph.extra(bold)) * (minOf(TALL_W, 524f) * unit / width) / (capH * vy / design)
        for (ch in chars) {
            val out = Path().apply { fillType = Path.FillType.EVEN_ODD }.also { parts += it }
            if (ch == ':' || ch == '^') {
                val cx = x + TallClockGlyph.COLON / 2f
                out.addCircle(cx, design * 0.34f, TallClockGlyph.COLON / 2f, Path.Direction.CW)
                out.addCircle(cx, design * 0.66f, TallClockGlyph.COLON / 2f, Path.Direction.CW)
                x += TallClockGlyph.COLON + space
            } else if (ch in '0'..'9') {
                out.addPath(TallClockGlyph.digit(ch - '0', design, x, bold, bar))
                x += TallClockGlyph.CELL + 2f * TallClockGlyph.extra(bold) + space
            }
        }
        // Jarak antar tinta (bukan antar sel) dibuat sama: 1-4, 4-titik dua, titik dua-0, 0-5.
        var edge = 0f
        for (part in parts) {
            val ink = RectF().also { part.computeBounds(it, true) }
            if (ink.isEmpty) continue
            part.offset(edge - ink.left, 0f)
            edge += ink.width() + space
        }
        val total = x - space // skala tetap dari lebar sel, supaya tebal angka tidak berubah tiap menit
        val packed = edge - space
        // Jarak lebar: angka dikecilkan secukupnya supaya tidak keluar kotak.
        val sx = minOf(TALL_W, 524f) * unit / total
        val fit = Matrix().apply {
            setTranslate(-packed / 2f, 0f)
            postScale(sx, capH * vy / design)
            postTranslate(bw / 2f, PAD_Y * vy)
        }
        parts.forEach { it.transform(fit) }
        // Di bawah tebal bawaan (0.6), batang dikikis bertahap sampai setipis jam kecil di posisi paling tipis.
        val t = ((DEFAULT_CLOCK_WEIGHT - weight) / (DEFAULT_CLOCK_WEIGHT - MIN_CLOCK_WEIGHT)).coerceIn(0f, 1f)
        val cut = ((44f + TallClockGlyph.extra(bold)) * sx - THIN_STEM * unit) * t
        if (cut > 0.5f) thin(parts, cut)
        return parts
    }

    /** Mengikis tepi setiap angka: [cut] px hilang dari tebal tiap batang, posisi dan jarak angka tetap. */
    private fun thin(parts: List<Path>, cut: Float) {
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = cut
            strokeJoin = Paint.Join.ROUND
        }
        for (part in parts) {
            val edge = Path()
            stroke.getFillPath(part, edge)
            val out = Path()
            if (out.op(part, edge, Path.Op.DIFFERENCE)) part.set(out)
        }
    }

    private fun limits(screenW: Float, maxH: Float, isTall: Boolean): Triple<Float, Float, Float> {
        val base = screenW * BOX_W / 604f
        val w = if (isTall) tallWidth(screenW) else base
        val small = base * minHeight(isTall) / BOX_W // batas terkecil jam
        val tallest = if (isTall) maxOf(small, minOf(maxH, w * H1 / BOX_W)) else small
        return Triple(w, small, tallest)
    }

    fun boxSize(screenW: Float, maxH: Float, stretchY: Float, isTall: Boolean): Pair<Float, Float> {
        val (w, small, tall) = limits(screenW, maxH, isTall)
        return w to small + (tall - small) * ((stretchY - 1f) / PULL).coerceIn(0f, 1f)
    }

    fun stretchFor(screenW: Float, maxH: Float, height: Float, isTall: Boolean): Float {
        val (_, small, tall) = limits(screenW, maxH, isTall)
        return if (tall <= small) 1f else 1f + PULL * ((height - small) / (tall - small)).coerceIn(0f, 1f)
    }
}
