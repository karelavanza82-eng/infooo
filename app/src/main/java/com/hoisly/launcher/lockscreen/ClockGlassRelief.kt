package com.hoisly.launcher.lockscreen

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader

/**
 * Jam terbaru (source HoislyLockScreen): digit dari glyph path sendiri ([ClockGlyph]) dengan material kaca silver
 * (gradien permukaan, cahaya sudut kiri atas kehijauan, refleksi miring, garis tepi, kilau atas/bawah).
 *
 * Pembiasan wallpaper tetap dikerjakan lensa Prismal di GlassClock; objek ini hanya membuat bentuk digit
 * dan lapisan relief kaca (bitmap transparan) yang digambar di atasnya.
 */
internal object ClockGlassRelief {
    // GlassStyle.CLOCK dari HoislyLockScreen
    private const val TINT_TOP = 215
    private const val TINT_MID = 122
    private const val TINT_BOTTOM = 52
    private const val RIM_TOP = 170
    private const val RIM_MID = 75
    private const val RIM_BOTTOM = 120
    private const val REFLECTION = 38
    private const val DROP_SHADOW = 80
    private const val CORNER_LIGHT = 225

    // Tata letak glyph (satuan desain): lebar digit 119, jarak antar digit 26, titik dua di tengah celah 84.
    private const val DIGIT_GAP = 26f
    private const val COLON_HALF_GAP = 42f
    private const val COLON_R = 22f
    private val COLON_Y = floatArrayOf(185f, 451f)

    // Ketebalan weight: dikali ukuran stroke baru (36.5) terhadap stroke font lama (~22).
    private const val BOLD_HALF_STROKE = 21.5f
    private const val THIN_HALF_STROKE = 13f

    private fun white(a: Int) = Color.argb(a.coerceIn(0, 255), 255, 255, 255)
    private fun black(a: Int) = Color.argb(a.coerceIn(0, 255), 0, 0, 0)

    /** Bentuk jam dari [text] ("01:55", "01", "55", ...) dalam satuan desain, plus batas tintanya. */
    fun outline(text: String, weight: Float): Pair<Path, RectF> {
        val all = Path()
        var x = 0f
        val chars = text.filter { it.isDigit() || it == ':' }
        chars.forEachIndexed { i, ch ->
            if (ch == ':') {
                x += COLON_HALF_GAP
                COLON_Y.forEach { all.addCircle(x, it, COLON_R, Path.Direction.CW) }
                x += COLON_HALF_GAP
            } else {
                val g = ClockGlyph.outline(ch)
                g.offset(x, 0f)
                all.op(g, Path.Op.UNION)
                x += ClockGlyph.DIGIT_WIDTH
                if (i + 1 < chars.length && chars[i + 1].isDigit()) x += DIGIT_GAP
            }
        }
        val w = weight.coerceIn(-1f, 1f)
        if (kotlin.math.abs(w) > 0.01f) {
            val half = if (w > 0f) w * BOLD_HALF_STROKE else -w * THIN_HALF_STROKE
            val stroker = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = half * 2f
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
            }
            val ring = Path()
            stroker.getFillPath(all, ring)
            all.op(ring, if (w > 0f) Path.Op.UNION else Path.Op.DIFFERENCE)
        }
        val bounds = RectF()
        @Suppress("DEPRECATION")
        all.computeBounds(bounds, true)
        return all to bounds
    }

    private fun vertical(b: RectF, top: Int, mid: Int, bottom: Int) = LinearGradient(
        0f, b.top, 0f, b.bottom, intArrayOf(white(top), white(mid), white(bottom)),
        floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP,
    )

    /**
     * Gaya "Kaca": kaca bening yang sedikit buram seperti referensi iOS 26. Wallpaper (sudah diburamkan dan dibiaskan lensa
     * di GlassClock) terlihat tembus; lapisan ini hanya memberi kabut putih tipis di atas, bayangan lembut di bagian bawah,
     * pantulan miring yang samar dan kilau dalam yang sangat lembut. TIDAK ada garis tepi / outline.
     */
    fun renderGlass(glyph: Path, w: Int, h: Int, pad: Int, u: Float): Bitmap {
        val bmp = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.translate(pad.toFloat(), pad.toFloat())
        val b = RectF().also { glyph.computeBounds(it, true) }
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. bayangan jatuh yang sangat tipis, hanya di luar kaca
        c.save(); c.clipOutPath(glyph); c.translate(0f, 4f * u)
        p.color = black(46); p.maskFilter = BlurMaskFilter((8f * u).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        c.drawPath(glyph, p); c.restore(); p.maskFilter = null

        // 2. kabut kaca: lebih terang di atas, makin bening ke bawah
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            0f, b.top, 0f, b.bottom, intArrayOf(white(78), white(42), white(30)),
            floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawPath(glyph, p)

        // 3. ketebalan kaca: bagian bawah sedikit lebih gelap
        p.shader = LinearGradient(
            0f, b.top, 0f, b.bottom, intArrayOf(black(0), black(0), black(40)),
            floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawPath(glyph, p)

        // 4. pantulan miring yang samar
        p.shader = LinearGradient(
            b.left, b.top, b.right, b.bottom,
            intArrayOf(white(0), white(40), white(0), white(0), white(22), white(0)),
            floatArrayOf(.10f, .22f, .36f, .66f, .80f, .92f), Shader.TileMode.CLAMP,
        )
        c.drawPath(glyph, p)
        p.shader = null

        // 5. kilau dalam yang sangat lembut (diburamkan, bukan garis): memberi kesan ketebalan kaca tanpa outline
        c.save(); c.clipPath(glyph)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 5f * u
        p.color = white(64)
        p.maskFilter = BlurMaskFilter((3f * u).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        c.drawPath(glyph, p)
        c.restore()
        p.maskFilter = null
        return bmp
    }

    /**
     * Lapisan relief kaca, [pad] px lebih besar di semua sisi supaya bayangan tidak terpotong.
     * @param glyph bentuk jam dalam px, relatif terhadap kotak jam
     * @param u px per satuan desain
     */
    fun render(glyph: Path, w: Int, h: Int, pad: Int, u: Float): Bitmap {
        val bmp = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.translate(pad.toFloat(), pad.toFloat())
        val b = RectF().also { glyph.computeBounds(it, true) }
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. bayangan ambient, hanya di luar kaca
        c.save(); c.clipOutPath(glyph); c.translate(0f, 7f * u)
        p.color = black(DROP_SHADOW); p.maskFilter = BlurMaskFilter((9f * u).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        c.drawPath(glyph, p); c.restore(); p.maskFilter = null

        // 2. gradien permukaan silver
        p.shader = vertical(b, TINT_TOP, TINT_MID, TINT_BOTTOM)
        c.drawPath(glyph, p)

        // 3. cahaya sudut kiri atas, sedikit kehijauan seperti pantulan wallpaper
        p.shader = RadialGradient(
            b.left + 60f * u, b.top + 30f * u, 250f * u,
            intArrayOf(white(CORNER_LIGHT), white(CORNER_LIGHT * 2 / 3), Color.argb(0, 190, 255, 248)),
            floatArrayOf(0f, .35f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawPath(glyph, p)
        p.shader = RadialGradient(
            b.left, b.top + 90f * u, 200f * u,
            intArrayOf(Color.argb(150, 90, 215, 200), Color.argb(0, 90, 215, 200)),
            floatArrayOf(0f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawPath(glyph, p)

        // 4. refleksi lingkungan miring
        p.shader = LinearGradient(
            b.left, b.top, b.right, b.bottom,
            intArrayOf(white(0), white(REFLECTION), white(0), white(0), white(REFLECTION / 2), white(0)),
            floatArrayOf(.14f, .24f, .36f, .68f, .80f, .90f), Shader.TileMode.CLAMP,
        )
        c.drawPath(glyph, p)
        p.shader = null

        // 5. garis tepi terang
        p.style = Paint.Style.STROKE
        p.color = Color.WHITE; p.strokeWidth = 1.2f * u
        p.shader = vertical(b, RIM_TOP, RIM_MID, RIM_BOTTOM)
        c.drawPath(glyph, p)

        // 6. kilau lembut di tepi atas dan bawah
        p.style = Paint.Style.FILL
        p.color = Color.WHITE
        p.shader = vertical(b, 105, 120, 60) // bagian bawah lebih redup
        p.maskFilter = BlurMaskFilter((1.6f * u).coerceAtLeast(0.5f), BlurMaskFilter.Blur.NORMAL)
        c.save(); c.clipPath(glyph)
        for (dy in floatArrayOf(2f * u, -2f * u)) {
            val shifted = Path(glyph).apply { offset(0f, dy) }
            val glint = Path().apply { op(glyph, shifted, Path.Op.DIFFERENCE) }
            c.drawPath(glint, p)
        }
        c.restore()
        p.maskFilter = null
        p.shader = null
        return bmp
    }
}
