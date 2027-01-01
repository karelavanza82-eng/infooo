package com.hoisly.launcher.lockscreen

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.PathParser

/** Angka jam sama dengan contoh HTML: kecil/lebar = gaya iPhone, tinggi = gaya ramping, di antaranya melebur. */
internal object MorphClockPath {
    private const val N = 160
    private val tall = listOf(
        "M0 90 0;C0 37.8 0 30.4 0 0 80 0 0;C129.6 0 0 160 37.8 0 160 90 0;L160 -90 1;C160 -37.8 1 129.6 0 1 80 0 1;C30.4 0 1 0 -37.8 1 0 -90 1;Z|M44 85 0;C44 60.64 0 57.68 43 0 80 43 0;C102.32 43 0 116 60.64 0 116 85 0;L116 -85 1;C116 -60.64 1 102.32 -43 1 80 -43 1;C57.68 -43 1 44 -60.64 1 44 -85 1;Z",
        "M26 58 0;C26 49 0 30 45 0 36 40 0;L74 6 0;C78 2 0 89 0 0 88 0 0;L128 0 0;C131 0 0 133 2 0 133 5 0;L133 -5 1;C133 -2 1 131 0 1 128 0 1;L94 0 1;C91 0 1 89 -2 1 89 -5 1;L89 58 0;L38 99 0;C32 105 0 26 103 0 26 96 0;Z",
        "M0 90 0;C0 37.8 0 30.4 0 0 80 0 0;C129.6 0 0 160 37.8 0 160 90 0;L160 0 0.234568;C160 0 0.333333 153 0 0.358025 143 0 0.425926;L47 -43 1;L155 -43 1;C158 -43 1 160 -45 1 160 -42 1;L160 -5 1;C160 -2 1 158 0 1 155 0 1;L5 0 1;C2 0 1 0 -2 1 0 -5 1;L0 -30 1;L94 0 0.41358;C104 0 0.351852 116 0 0.320988 116 0 0.234568;L116 85 0;C116 60.64 0 102 43 0 80 43 0;C58 43 0 44 60.64 0 44 85 0;L44 -5 0.297531;C44 -2 0.297531 42 0 0.297531 39 0 0.297531;L5 0 0.297531;C2 0 0.297531 0 -2 0.297531 0 -5 0.297531;Z",
        "M0 90 0;C0 37.8 0 30.4 0 0 80 0 0;C129.6 0 0 160 37.8 0 160 90 0;L160 -82 0.491358;C160 -42 0.491358 150 -20 0.491358 134 0 0.491358;C150 17 0.491358 160 42 0.491358 160 88 0.491358;L160 -90 1;C160 -37.8 1 129.6 0 1 80 0 1;C30.4 0 1 0 -37.8 1 0 -90 1;L0 5 0.709877;C0 2 0.709877 2 0 0.709877 5 0 0.709877;L39 0 0.709877;C42 0 0.709877 44 2 0.709877 44 5 0.709877;L44 -85 1;C44 -60.64 1 58 -43 1 80 -43 1;C102 -43 1 116 -60.64 1 116 -85 1;L116 70 0.491358;C116 32 0.491358 94 21 0.491358 68 21 0.491358;L52 21 0.491358;L52 -21 0.491358;L68 -21 0.491358;C96 -21 0.491358 116 -38 0.491358 116 -75 0.491358;L116 85 0;C116 60.64 0 102 43 0 80 43 0;C58 43 0 44 60.64 0 44 85 0;L44 -5 0.302469;C44 -2 0.302469 42 0 0.302469 39 0 0.302469;L5 0 0.302469;C2 0 0.302469 0 -2 0.302469 0 -5 0.302469;Z",
        "M64 0 0;L131 0 0;C134 0 0 136 2 0 136 5 0;L136 0 0.740741;L155 0 0.740741;C158 0 0.740741 160 2 0.740741 160 5 0.740741;L160 38 0.740741;C160 41 0.740741 158 43 0.740741 155 43 0.740741;L136 43 0.740741;L136 -5 1;C136 -2 1 134 0 1 131 0 1;L92 0 1;C89 0 1 92 -2 1 92 -5 1;L92 43 0.740741;L5 43 0.740741;C2 43 0.740741 0 41 0.740741 0 38 0.740741;L0 22 0.740741;C0 0 0.740741 2 -20 0.740741 5 -45 0.740741;L58 6 0;C59 2 0 61 0 0 64 0 0;Z|M92 85 0;L92 0 0.740741;L41 0 0.740741;Z",
        "M0 5 0;C0 2 0 2 0 0 5 0 0;L155 0 0;C158 0 0 160 2 0 160 5 0;L160 42 0;C160 45 0 158 43 0 155 43 0;L44 43 0;L44 14 0.37284;C62 3 0.37284 78 0 0.37284 98 0 0.37284;C138 0 0.37284 160 34 0.37284 160 88 0.37284;L160 -90 1;C160 -37.8 1 129.6 0 1 80 0 1;C30.4 0 1 0 -37.8 1 0 -90 1;L0 55.6 0.64;C0 52.6 0.64 2 50.6 0.64 5 50.6 0.64;L39 50.6 0.64;C42 50.6 0.64 44 52.6 0.64 44 55.6 0.64;L44 -85 1;C44 -60.64 1 58 -43 1 80 -43 1;C102 -43 1 116 -60.64 1 116 -85 1;L116 85 0.37284;C116 60.64 0.37284 102 43 0.37284 80 43 0.37284;C58 43 0.37284 44 60.64 0.37284 44 85 0.37284;L44 50 0.5;C44 53 0.5 42 55 0.5 39 55 0.5;L5 55 0.5;C2 55 0.5 0 53 0.5 0 50 0.5;Z",
        "M0 90 0;C0 37.8 0 30.4 0 0 80 0 0;C129.6 0 0 160 37.8 0 160 90 0;L160 -5 0.3;C160 -2 0.3 158 0 0.3 155 0 0.3;L121 0 0.3;C118 0 0.3 116 -2 0.3 116 -5 0.3;L116 85 0;C116 60.64 0 102 43 0 80 43 0;C58 43 0 44 60.64 0 44 85 0;L44 14 0.37284;C62 3 0.37284 78 0 0.37284 98 0 0.37284;C138 0 0.37284 160 34 0.37284 160 88 0.37284;L160 -90 1;C160 -37.8 1 129.6 0 1 80 0 1;C30.4 0 1 0 -37.8 1 0 -90 1;Z|M44 85 0.37284;C44 60.64 0.37284 57.68 43 0.37284 80 43 0.37284;C102.32 43 0.37284 116 60.64 0.37284 116 85 0.37284;L116 -85 1;C116 -60.64 1 102.32 -43 1 80 -43 1;C57.68 -43 1 44 -60.64 1 44 -85 1;Z",
        "M0 5 0;C0 2 0 2 0 0 5 0 0;L154 0 0;C160 0 0 160 8 0 160 28 0;C160 50 0 156 72 0 152 100 0;L71 -7 1;C70 -2 1 68 0 1 63 0 1;L32 0 1;C27 0 1 25 -3 1 26 -8 1;L110 43 0;L5 43 0;C2 43 0 0 45 0 0 42 0;Z",
        "M0 90 0;C0 37.8 0 30.4 0 0 80 0 0;C129.6 0 0 160 37.8 0 160 90 0;L160 -70 0.471605;C160 -38 0.471605 155 -18 0.471605 142 0 0.471605;C155 19 0.471605 160 43 0.471605 160 88 0.471605;L160 -90 1;C160 -37.8 1 129.6 0 1 80 0 1;C30.4 0 1 0 -37.8 1 0 -90 1;L0 88 0.471605;C0 43 0.471605 5 19 0.471605 18 0 0.471605;C5 -18 0.471605 0 -38 0.471605 0 -70 0.471605;Z|M44 85 0;C44 60.64 0 57.68 43 0 80 43 0;C102.32 43 0 116 60.64 0 116 85 0;L116 -61 0.471605;C116 -38.96 0.471605 102.32 -21 0.471605 80 -21 0.471605;C57.68 -21 0.471605 44 -38.96 0.471605 44 -61 0.471605;Z|M44 62 0.471605;C44 39.96 0.471605 57.68 22 0.471605 80 22 0.471605;C102.32 22 0.471605 116 39.96 0.471605 116 62 0.471605;L116 -85 1;C116 -60.64 1 102.32 -43 1 80 -43 1;C57.68 -43 1 44 -60.64 1 44 -85 1;Z",
        "M0 90 0;C0 37.8 0 30.4 0 0 80 0 0;C129.6 0 0 160 37.8 0 160 90 0;L160 -90 1;C160 -37.8 1 129.6 0 1 80 0 1;C30.4 0 1 0 -37.8 1 0 -90 1;L0 5 0.707407;C0 2 0.707407 2 0 0.707407 5 0 0.707407;L39 0 0.707407;C42 0 0.707407 44 2 0.707407 44 5 0.707407;L44 -85 1;C44 -60.64 1 58 -43 1 80 -43 1;C102 -43 1 116 -60.64 1 116 -85 1;L116 -14 0.634568;C98 -3 0.634568 82 0 0.634568 62 0 0.634568;C22 0 0.634568 0 -34 0.634568 0 -88 0.634568;Z|M44 85 0;C44 60.64 0 57.68 43 0 80 43 0;C102.32 43 0 116 60.64 0 116 85 0;L116 -85 0.634568;C116 -60.64 0.634568 102.32 -43 0.634568 80 -43 0.634568;C57.68 -43 0.634568 44 -60.64 0.634568 44 -85 0.634568;Z"
    )
    private val smallW = floatArrayOf(130.3f, 70.9f, 116.9f, 124.4f, 131.7f, 119.1f, 125.7f, 115.4f, 125.8f, 125.7f)
    private val small = listOf(
        "M65.2 162.1C106.4 162.1 130.3 132.1 130.3 80.1C130.3 28.3 106.2 -2.1 65.2 -2.1C24.1 -2.1 -0.0 28.2 -0.0 80.1C-0.0 132.1 24.0 162.1 65.2 162.1ZM65.2 138.1C42.9 138.1 30.6 117.0 30.6 80.1C30.6 43.2 43.0 21.8 65.2 21.8C87.3 21.8 99.7 43.1 99.7 80.1C99.7 117.0 87.3 138.1 65.2 138.1Z",
        "M70.9 0.0H37.2L0.0 25.1V52.4L39.6 25.6H40.7V160.0H70.9Z",
        "M0.9 160.0H116.9V136.1H43.0V134.9L72.5 106.5C105.6 76.3 114.4 62.0 114.4 44.2C114.4 17.5 91.4 -2.1 57.4 -2.1C23.8 -2.1 -0.0 17.6 -0.0 47.9H29.0C29.0 31.5 40.0 21.3 57.0 21.3C73.1 21.3 85.1 30.6 85.1 45.6C85.1 59.2 76.3 68.8 59.8 84.7L0.9 139.4Z",
        "M61.9 162.1C98.1 162.1 124.4 142.6 124.4 115.7C124.4 95.7 111.3 81.2 87.6 78.1V76.8C106.0 72.9 118.3 60.1 118.3 42.1C118.3 17.8 96.3 -2.1 62.5 -2.1C29.6 -2.1 4.1 16.4 3.5 43.1H32.8C33.2 29.5 46.6 21.3 62.3 21.3C78.2 21.3 88.7 30.3 88.7 43.8C88.7 57.9 76.5 67.2 58.8 67.2H43.8V89.3H58.8C80.4 89.3 93.1 99.5 93.1 114.1C93.1 128.4 80.1 138.1 61.9 138.1C44.7 138.1 31.4 129.7 30.6 116.6H0.0C0.8 143.6 26.3 162.1 61.9 162.1Z",
        "M0.0 130.3H80.7V160.0H109.8V130.3H131.7V106.6H109.8V0.0H72.1L0.0 107.4ZM81.3 106.6H31.1V105.3L79.9 32.6H81.3Z",
        "M58.3 162.1C94.0 162.1 119.1 139.2 119.1 107.5C119.1 76.8 96.3 54.6 65.6 54.6C51.9 54.6 39.6 59.6 33.2 66.6H32.3L37.2 24.1H110.2V0.0H12.0L3.2 82.5L30.7 86.7C36.4 80.8 47.1 76.8 57.5 76.8C76.0 76.8 89.5 89.9 89.5 108.1C89.5 126.2 76.5 138.8 58.3 138.8C42.9 138.8 30.4 129.7 29.5 116.6H0.0C0.8 143.0 25.2 162.1 58.3 162.1Z",
        "M64.7 162.1C101.2 162.1 125.7 138.6 125.7 107.2C125.7 76.8 102.8 55.0 73.1 55.0C54.9 55.0 38.9 63.2 30.8 77.1H29.6C29.6 43.2 42.8 22.7 66.5 22.7C81.2 22.7 91.1 30.8 94.2 43.1H124.1C120.4 17.1 98.1 -2.1 66.5 -2.1C25.8 -2.1 -0.0 30.0 -0.0 84.6C-0.0 143.2 32.3 162.1 64.7 162.1ZM64.5 138.8C46.4 138.8 33.0 124.7 33.0 107.8C33.0 91.2 46.9 77.0 64.9 77.0C83.0 77.0 96.2 90.4 96.2 107.7C96.2 125.2 82.5 138.8 64.5 138.8Z",
        "M11.6 160.0H43.3L115.4 24.7V0.0H0.0V24.1H83.8V25.1Z",
        "M62.8 162.1C99.5 162.1 125.8 143.1 125.8 117.2C125.8 97.2 110.1 80.4 90.4 77.2V76.2C107.6 72.6 119.5 58.0 119.5 40.7C119.5 16.1 95.4 -2.1 62.8 -2.1C30.0 -2.1 6.1 16.1 6.1 40.7C6.1 58.0 17.9 72.6 35.4 76.2V77.2C15.3 80.4 -0.0 97.2 -0.0 117.2C-0.0 143.1 26.0 162.1 62.8 162.1ZM62.8 140.0C43.6 140.0 31.2 129.9 31.2 115.1C31.2 99.8 44.5 88.8 62.8 88.8C80.9 88.8 94.4 99.8 94.4 115.1C94.4 130.0 81.8 140.0 62.8 140.0ZM62.8 67.1C47.0 67.1 35.9 57.4 35.9 43.5C35.9 29.6 46.7 20.4 62.8 20.4C78.8 20.4 89.8 29.6 89.8 43.5C89.8 57.4 78.4 67.1 62.8 67.1Z",
        "M59.4 162.3C99.9 162.3 125.7 130.1 125.7 75.3C125.7 16.6 93.5 -2.0 61.4 -2.3C24.6 -2.7 -0.0 21.3 -0.0 52.8C-0.0 83.0 22.9 104.9 52.7 104.9C71.0 104.9 86.8 96.4 95.0 82.8H96.2C96.2 116.9 82.9 137.4 59.4 137.4C44.5 137.4 34.6 129.1 31.6 116.7H1.6C5.2 142.9 27.5 162.3 59.4 162.3ZM60.8 82.9C42.8 82.9 29.6 69.5 29.6 52.2C29.6 34.8 43.3 21.2 61.2 21.2C79.5 21.2 92.9 35.4 92.9 51.9C92.9 68.6 78.9 82.9 60.8 82.9Z"
    )
    private val cache = android.util.LruCache<Triple<String, RectF, Float>, Path>(8)

    /** null kalau teksnya bukan jam (biar font asli yang dipakai). */
    fun build(text: String, b: RectF, weight: Float): Path? {
        val e2 = TallClockGlyph.extra(weight)
        if (b.width() <= 1f || b.height() <= 1f || text.any { it != ':' && it !in '0'..'9' }) return null
        val key = Triple(text, RectF(b), weight)
        cache.get(key)?.let { return it }
        val t = ((b.height() / b.width() - 0.36f) / 0.39f).coerceIn(0f, 1f)
        val e = t * t * (3f - 2f * t)
        val sTotal = text.fold(-15f) { a, c -> a + 15f + if (c == ':') 33f else smallW[c - '0'] }
        val tTotal = text.fold(-24f) { a, c -> a + 24f + if (c == ':') 52f else 160f + 2f * e2 }
        val d = (tTotal * b.height() / b.width()).coerceIn(330f, 900f)
        val out = Path().apply { fillType = Path.FillType.EVEN_ODD }
        var sx = 0f
        var tx = 0f
        val pieces = mutableListOf<Path>()
        for (c in text) {
            val piece = Path().apply { fillType = Path.FillType.EVEN_ODD }.also { pieces += it }
            val sm = Matrix().apply { setScale(b.width() / sTotal, b.height() / 160f); preTranslate(sx, 0f); postTranslate(b.left, b.top) }
            val tm = Matrix().apply { setScale(b.width() / tTotal, b.height() / d); preTranslate(tx, 0f); postTranslate(b.left, b.top) }
            if (c == ':') {
                for ((sy, f) in listOf(40f to 0.34f, 120f to 0.66f)) {
                    val a = Path().apply { addCircle(16f, sy, 17f, Path.Direction.CW); transform(sm) }
                    val z = Path().apply { addCircle(26f, d * f, 26f, Path.Direction.CW); transform(tm) }
                    morph(piece, a, z, e)
                }
                sx += 48f
                tx += 76f
            } else {
                val i = c - '0'
                val a = smallPath(i, weight).apply { transform(sm) }
                val z = tallPath(i, d, e2).apply { transform(tm) }
                morph(piece, a, z, e)
                sx += smallW[i] + 15f
                tx += 184f + 2f * e2
            }
        }
        centerColon(pieces, text.indexOf(':'))
        pieces.forEach { out.addPath(it) }
        // Tinta hasil lebur dipaskan ke lebar b: tidak bergeser ke samping saat membesar.
        val ink = RectF().also { out.computeBounds(it, true) }
        if (ink.width() > 1f) out.transform(Matrix().apply {
            setTranslate(-ink.left, 0f)
            postScale(b.width() / ink.width(), 1f)
            postTranslate(b.left, 0f)
        })
        cache.put(key, out)
        return out
    }

    /** Angka kecil: tebal ke luar saja, bolongan asli dikembalikan supaya tetap besar. */
    private fun smallPath(i: Int, weight: Float): Path {
        fun parse(s: String) = PathParser().parsePathString(s).toPath().asAndroidPath()
        val p = parse(small[i])
        if (kotlin.math.abs(weight) < 0.01f) return p
        val ring = Path()
        Paint().apply { style = Paint.Style.STROKE; strokeWidth = kotlin.math.abs(weight) * 8f; strokeJoin = Paint.Join.ROUND }.getFillPath(p, ring)
        val out = Path(p)
        out.op(ring, if (weight > 0f) Path.Op.UNION else Path.Op.DIFFERENCE)
        val holes = small[i].substringAfter('Z')
        if (weight > 0f && holes.isNotBlank()) out.op(parse(holes).apply { fillType = Path.FillType.EVEN_ODD }, Path.Op.DIFFERENCE)
        return out
    }

    private fun tallPath(i: Int, d: Float, e: Float): Path {
        val p = Path().apply { fillType = Path.FillType.EVEN_ODD }
        for (contour in tall[i].split('|')) for (s in contour.split(';')) {
            if (s == "Z") { p.close(); continue }
            val n = s.substring(1).trim().split(' ').map { it.toFloat() }
            val v = FloatArray(n.size / 3 * 2) { k -> if (k % 2 == 0) TallClockGlyph.widen(n[k / 2 * 3], e) else n[k / 2 * 3 + 1] + n[k / 2 * 3 + 2] * d }
            when (s[0]) {
                'M' -> p.moveTo(v[0], v[1])
                'L' -> p.lineTo(v[0], v[1])
                'C' -> p.cubicTo(v[0], v[1], v[2], v[3], v[4], v[5])
                'Q' -> p.quadTo(v[0], v[1], v[2], v[3])
            }
        }
        // Tebalkan sedikit, sama seperti HTML.
        val stroke = Path()
        Paint().apply { style = Paint.Style.STROKE; strokeWidth = 10f; strokeJoin = Paint.Join.ROUND }.getFillPath(p, stroke)
        return Path().apply { op(p, stroke, Path.Op.UNION) }
    }

    private class Ring(val p: List<Pair<Float, Float>>) {
        val cx = p.map { it.first }.average().toFloat()
        val cy = p.map { it.second }.average().toFloat()
        val area = p.indices.sumOf { i -> val a = p[i]; val b = p[(i + 1) % p.size]; (a.first * b.second - b.first * a.second).toDouble() }.toFloat()
        fun norm(): List<Pair<Float, Float>> {
            val x0 = p.minOf { it.first }
            val y0 = p.minOf { it.second }
            val w = (p.maxOf { it.first } - x0).coerceAtLeast(1f)
            val h = (p.maxOf { it.second } - y0).coerceAtLeast(1f)
            return p.map { (it.first - x0) / w to (it.second - y0) / h }
        }
    }

    private fun rings(path: Path): List<Ring> {
        val m = PathMeasure(path, true)
        val list = mutableListOf<Ring>()
        val pos = FloatArray(2)
        do {
            val len = m.length
            if (len > 0f) list += Ring(List(N) { i -> m.getPosTan(len * i / N, pos, null); pos[0] to pos[1] })
        } while (m.nextContour())
        val sorted = list.sortedByDescending { kotlin.math.abs(it.area) }
        return sorted.take(1) + sorted.drop(1).sortedBy { it.cy }
    }

    private fun morph(out: Path, small: Path, big: Path, e: Float) {
        if (e <= 0f) { out.addPath(small); return }
        if (e >= 1f) { out.addPath(big); return }
        val a = rings(small)
        val z = rings(big)
        for (c in 0 until maxOf(a.size, z.size)) {
            val ra = a.getOrNull(c) ?: Ring(List(N) { z[c].cx to z[c].cy })
            var rz = z.getOrNull(c) ?: Ring(List(N) { a[c].cx to a[c].cy })
            if (ra.area * rz.area < 0f) rz = Ring(rz.p.reversed())
            val na = ra.norm()
            val nz = rz.norm()
            val off = (0 until N).minByOrNull { o ->
                var s = 0f
                for (i in 0 until N step 4) {
                    val q = nz[(i + o) % N]
                    val dx = na[i].first - q.first
                    val dy = na[i].second - q.second
                    s += dx * dx + dy * dy
                }
                s
            } ?: 0
            for (i in 0 until N) {
                val p = ra.p[i]
                val q = rz.p[(i + off) % N]
                val x = p.first + (q.first - p.first) * e
                val y = p.second + (q.second - p.second) * e
                if (i == 0) out.moveTo(x, y) else out.lineTo(x, y)
            }
            out.close()
        }
    }
}
