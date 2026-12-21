package com.hoisly.launcher.lockscreen

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/**
 * Glyph jam 0-9 (v2 BALANCE). Satuan desain: kanvas acuan 736 x 1599.
 * Semua digit: tebal batang SAMA, radius lengkung SAMA (R), tinggi & lebar kotak SAMA.
 * 6 = 9 diputar 180 derajat. Ujung runcing (1,4,7) dipotong rata di kotak.
 */
internal object ClockGlyph {
    const val STROKE = 36.5f
    const val DIGIT_WIDTH = 119f
    const val DIGIT_HEIGHT = 637f
    private const val CORNER = 3f
    private const val W = DIGIT_WIDTH - STROKE   // lebar garis tengah
    private const val H = DIGIT_HEIGHT - STROKE  // tinggi garis tengah
    private const val R = W / 2f                 // radius SEMUA lengkung
    private const val E = STROKE / 2f

    private fun Path.arcC(cx: Float, cy: Float, start: Float, sweep: Float) =
        arcTo(RectF(cx - R, cy - R, cx + R, cy + R), start, sweep, false)

    private fun Path.capsule(top: Float, bottom: Float) {
        moveTo(0f, top + R); arcC(R, top + R, 180f, 180f)
        lineTo(W, bottom - R); arcC(R, bottom - R, 0f, 180f); close()
    }

    private fun centerLine(d: Char): Path = Path().apply {
        when (d) {
            '0' -> capsule(0f, H)
            '1' -> {
                moveTo(0f, H * .17f); lineTo(W * .72f, 0f); lineTo(W * .72f, H + STROKE)
            }
            '2' -> {
                moveTo(0f, R); arcC(R, R, 180f, 180f)
                cubicTo(W, H * .5f, 0f, H * .5f, 0f, H); lineTo(W + E, H)
            }
            '3' -> {
                val m = H * .48f
                moveTo(0f, H * .25f); lineTo(0f, R); arcC(R, R, 180f, 180f)
                lineTo(W, m - R); arcC(R, m - R, 0f, 90f); arcC(R, m + R, 270f, 90f)
                lineTo(W, H - R); arcC(R, H - R, 0f, 180f); lineTo(0f, H * .73f)
            }
            '4' -> {
                moveTo(W * .72f, 0f); lineTo(0f, H * .72f); lineTo(W + E, H * .72f)
                moveTo(W * .72f, -STROKE); lineTo(W * .72f, H + STROKE)
            }
            '5' -> {
                val a = H * .48f + R
                moveTo(W + E, 0f); lineTo(0f, 0f); lineTo(0f, a); arcC(R, a, 180f, 180f)
                lineTo(W, H - R); arcC(R, H - R, 0f, 180f); lineTo(0f, H * .73f)
            }
            '6', '9' -> {
                capsule(0f, H * .6f)
                moveTo(W, H * .3f); lineTo(W, H - R); arcC(R, H - R, 0f, 180f); lineTo(0f, H * .73f)
                if (d == '6') transform(Matrix().apply { postRotate(180f, W / 2f, H / 2f) })
            }
            '7' -> { moveTo(-E, 0f); lineTo(W, 0f); lineTo(W * .35f, H + STROKE) }
            '8' -> { capsule(0f, H * .47f); capsule(H * .47f, H) }
        }
        offset(E, E)
    }

    /** Bentuk terisi dari satu digit, sudut ujungnya dibulatkan halus. */
    fun outline(d: Char): Path {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = STROKE - CORNER * 2
            strokeCap = Paint.Cap.BUTT
            strokeJoin = Paint.Join.MITER
            strokeMiter = 10f
        }
        val core = Path()
        p.getFillPath(centerLine(d), core)
        // potong rata di kotak digit (ujung 1/4/7 jadi rata, semua digit sama tinggi)
        val box = Path().apply {
            addRect(RectF(CORNER, CORNER, DIGIT_WIDTH - CORNER, DIGIT_HEIGHT - CORNER), Path.Direction.CW)
        }
        core.op(box, Path.Op.INTERSECT)
        p.strokeWidth = CORNER * 2
        p.strokeJoin = Paint.Join.ROUND
        val rounded = Path()
        p.getFillPath(core, rounded)
        rounded.op(core, Path.Op.UNION)
        return rounded
    }
}
