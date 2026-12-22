package com.hoisly.launcher.lockscreen

import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/** Glyph jam 0-9 sebagai path sendiri. Satuan desain (kanvas acuan 736 x 1599). */
internal object ClockGlyph {
    const val STROKE = 36.5f
    const val DIGIT_WIDTH = 119f
    const val DIGIT_HEIGHT = 637f
    private const val CORNER = 3f
    private const val W = DIGIT_WIDTH - STROKE   // lebar garis tengah
    private const val H = DIGIT_HEIGHT - STROKE  // tinggi garis tengah
    private const val R = W / 2f

    private fun Path.arc(cy: Float, start: Float, sweep: Float) =
        arcTo(RectF(0f, cy - R, W, cy + R), start, sweep, false)

    private fun Path.capsule(top: Float, bottom: Float) {
        moveTo(0f, top + R); arc(top + R, 180f, 180f)
        lineTo(W, bottom - R); arc(bottom - R, 0f, 180f); close()
    }

    private fun centerLine(d: Char): Path = Path().apply {
        when (d) {
            '0' -> capsule(0f, H)
            '1' -> {
                moveTo(W * .72f, CORNER - STROKE / 2f); lineTo(W * .72f, H + STROKE / 2f - CORNER)
                moveTo(6f, 95f); lineTo(W * .72f, 10f)
            }
            '2' -> {
                moveTo(0f, 150f); lineTo(0f, R); arc(R, 180f, 180f); lineTo(W, 170f)
                cubicTo(W, 290f, 0f, 390f, 0f, 540f); lineTo(0f, H); lineTo(W + 18f, H)
            }
            '3' -> {
                moveTo(0f, 150f); lineTo(0f, R); arc(R, 180f, 180f)
                lineTo(W, 278f - R); arc(278f - R, 0f, 90f); arc(278f + R, 270f, 90f)
                lineTo(W, H - R); arc(H - R, 0f, 180f); lineTo(0f, 450f)
            }
            '4' -> {
                moveTo(W * .72f, 0f); lineTo(0f, 430f); lineTo(W + 18f, 430f)
                moveTo(W * .72f, CORNER - STROKE / 2f); lineTo(W * .72f, H + STROKE / 2f - CORNER)
            }
            '5' -> {
                moveTo(W + 12f, 0f); lineTo(CORNER - STROKE / 2f, 0f)
                moveTo(0f, 0f); lineTo(0f, 365f)
                moveTo(0f, 278f); arc(278f, 180f, 180f)
                lineTo(W, H - R); arc(H - R, 0f, 180f); lineTo(0f, 430f)
            }
            '6' -> {
                moveTo(W, 170f); lineTo(W, R); arc(R, 0f, -180f)
                lineTo(0f, H - R); arc(H - R, 180f, -180f)
                lineTo(W, 240f + R); arc(240f + R, 0f, -180f)
            }
            '7' -> { moveTo(-18f, 0f); lineTo(W, 0f); lineTo(W, 40f); lineTo(W * .3f, H + 18f) }
            '8' -> { capsule(0f, 282f); capsule(282f, H) }
            '9' -> {
                capsule(0f, 360f)
                moveTo(W, 180f); lineTo(W, H - R); arc(H - R, 0f, 180f); lineTo(0f, 430f)
            }
        }
        offset(STROKE / 2f, STROKE / 2f)
    }

    /** Bentuk terisi dari satu digit, sudut ujungnya dibulatkan halus. */
    fun outline(d: Char): Path {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = STROKE - CORNER * 2
            strokeCap = Paint.Cap.BUTT
            strokeJoin = Paint.Join.MITER
        }
        val core = Path()
        p.getFillPath(centerLine(d), core)
        p.strokeWidth = CORNER * 2
        p.strokeJoin = Paint.Join.ROUND
        val rounded = Path()
        p.getFillPath(core, rounded)
        rounded.op(core, Path.Op.UNION)
        return rounded
    }
}
