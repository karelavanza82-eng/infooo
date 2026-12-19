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
 * Raised clear/silver glass clock material.
 *
 * The digit silhouette is kept separate from the material: the same glyph path is used for
 * the fill, the offset body, the inner bevel and the specular rim. This avoids the "hollow
 * outline" appearance produced when only a transparent stroke is drawn around the digits.
 */
internal object ClockGlassRelief {
    private const val DIGIT_GAP = 26f
    private const val COLON_HALF_GAP = 42f
    private const val COLON_R = 22f
    private val COLON_Y = floatArrayOf(185f, 451f)
    private const val BOLD_HALF_STROKE = 21.5f
    private const val THIN_HALF_STROKE = 13f

    private fun white(a: Int) = Color.argb(a.coerceIn(0, 255), 255, 255, 255)
    private fun black(a: Int) = Color.argb(a.coerceIn(0, 255), 0, 0, 0)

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
        0f, b.top, 0f, b.bottom,
        intArrayOf(white(top), white(mid), white(bottom)),
        floatArrayOf(0f, .48f, 1f), Shader.TileMode.CLAMP,
    )

    /**
     * Multi-layer glass relief. [glyph] is already transformed into screen pixels.
     * The offset silhouette supplies physical thickness; opposing bevel strips provide
     * top-left light and bottom-right shade; the body remains translucent rather than hollow.
     */
    fun render(glyph: Path, w: Int, h: Int, pad: Int, u: Float): Bitmap {
        val bmp = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.translate(pad.toFloat(), pad.toFloat())
        val b = RectF().also { glyph.computeBounds(it, true) }
        val unit = u.coerceAtLeast(0.35f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }

        // 1. Soft cast shadow, kept outside the actual glass silhouette.
        c.save()
        c.clipOutPath(glyph)
        c.save()
        c.translate(0f, 3.4f * unit)
        p.style = Paint.Style.FILL
        p.color = black(118)
        p.maskFilter = BlurMaskFilter((7.5f * unit).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        c.drawPath(glyph, p)
        c.restore()
        c.restore()
        p.maskFilter = null

        // 2. Visible glass thickness: a small darkened extrusion on the lower-right edge.
        val extruded = Path(glyph).apply { offset(2.2f * unit, 3.0f * unit) }
        val thickness = Path().apply {
            op(extruded, glyph, Path.Op.DIFFERENCE)
        }
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            b.left, b.top, b.right, b.bottom,
            intArrayOf(Color.argb(178, 30, 38, 48), Color.argb(112, 78, 88, 102), Color.argb(28, 255, 255, 255)),
            floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawPath(thickness, p)
        p.shader = null

        // 3. Actual translucent body. More than a faint outline: the centre of each digit
        // carries a restrained silver veil while the wallpaper remains visible underneath.
        p.style = Paint.Style.FILL
        p.shader = vertical(b, 218, 164, 105)
        c.drawPath(glyph, p)

        // 4. Broad reflected sky/light, clipped to the glass surface.
        c.save()
        c.clipPath(glyph)
        p.shader = LinearGradient(
            b.left, b.top, b.right * .82f, b.bottom * .72f,
            intArrayOf(
                Color.argb(112, 255, 255, 255),
                Color.argb(48, 226, 241, 255),
                Color.argb(12, 255, 255, 255),
                Color.argb(58, 255, 255, 255),
                Color.argb(8, 255, 255, 255),
            ),
            floatArrayOf(0f, .20f, .43f, .72f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawRect(b, p)
        p.shader = RadialGradient(
            b.left + b.width() * .19f, b.top + b.height() * .12f,
            (b.width() * .48f).coerceAtLeast(1f),
            intArrayOf(Color.argb(105, 255, 255, 255), Color.argb(24, 235, 247, 255), Color.TRANSPARENT),
            floatArrayOf(0f, .48f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawRect(b, p)
        c.restore()
        p.shader = null

        // 5. Bevel strips: one bright upper/left edge and one shaded lower/right edge.
        val shift = 2.0f * unit
        val downRight = Path(glyph).apply { offset(shift, shift) }
        val upLeft = Path(glyph).apply { offset(-shift, -shift) }
        val lightRim = Path().apply { op(glyph, downRight, Path.Op.DIFFERENCE) }
        val darkRim = Path().apply { op(glyph, upLeft, Path.Op.DIFFERENCE) }

        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            b.left, b.top, b.right, b.bottom,
            intArrayOf(Color.argb(235, 255, 255, 255), Color.argb(100, 236, 247, 255), Color.argb(12, 255, 255, 255)),
            floatArrayOf(0f, .56f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawPath(lightRim, p)
        p.shader = LinearGradient(
            b.left, b.top, b.right, b.bottom,
            intArrayOf(Color.argb(12, 15, 22, 32), Color.argb(82, 36, 46, 60), Color.argb(172, 20, 27, 38)),
            floatArrayOf(0f, .48f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawPath(darkRim, p)
        p.shader = null

        // 6. Crisp outer contour plus a softer inner highlight, not a uniform cartoon outline.
        p.style = Paint.Style.STROKE
        p.strokeWidth = (1.05f * unit).coerceAtLeast(.7f)
        p.shader = LinearGradient(
            b.left, b.top, b.right, b.bottom,
            intArrayOf(Color.argb(220, 255, 255, 255), Color.argb(82, 238, 246, 255), Color.argb(145, 255, 255, 255)),
            floatArrayOf(0f, .52f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawPath(glyph, p)
        p.shader = null

        p.strokeWidth = (2.6f * unit).coerceAtLeast(1f)
        p.color = Color.argb(74, 255, 255, 255)
        p.maskFilter = BlurMaskFilter((1.0f * unit).coerceAtLeast(.5f), BlurMaskFilter.Blur.NORMAL)
        c.drawPath(glyph, p)
        p.maskFilter = null

        // 7. Small specular catches on the top-left and bottom-right, creating a rounded lens edge.
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            b.left, b.top, b.right, b.bottom,
            intArrayOf(Color.argb(190, 255, 255, 255), Color.argb(24, 255, 255, 255), Color.argb(135, 255, 255, 255)),
            floatArrayOf(0f, .52f, 1f), Shader.TileMode.CLAMP,
        )
        val inner = Path().apply {
            val inset = Path(glyph).apply { offset(0f, 1.0f * unit) }
            op(glyph, inset, Path.Op.DIFFERENCE)
        }
        c.drawPath(inner, p)
        p.shader = null
        return bmp
    }
}
