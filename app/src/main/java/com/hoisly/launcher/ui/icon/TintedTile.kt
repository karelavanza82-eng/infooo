package com.hoisly.launcher.ui.icon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader

/** Kotak Tinted: warna solid bergradasi halus, lalu glyph putih hasil mesin Clear. Jalan di semua Android. */
internal fun tintedTile(glyph: Bitmap, color: Int): Bitmap {
    val w = glyph.width
    val h = glyph.height
    // Glyph dipadatkan sedikit supaya putihnya solid (mesin Clear berhenti di 94%).
    val px = IntArray(w * h).also { glyph.getPixels(it, 0, w, 0, 0, w, h) }
    val light = 0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color) > 170f
    val ink = if (light) Color.rgb((Color.red(color) * 0.38f).toInt(), (Color.green(color) * 0.3f).toInt(), (Color.blue(color) * 0.34f).toInt()) and 0xFFFFFF else null
    for (i in px.indices) {
        val a = ((px[i] ushr 24) * 1.07f).toInt().coerceAtMost(255)
        px[i] = (a shl 24) or (ink ?: (px[i] and 0xFFFFFF))
    }
    fun scaled(k: Float) = Color.rgb(
        (Color.red(color) * k).toInt().coerceAtMost(255),
        (Color.green(color) * k).toInt().coerceAtMost(255),
        (Color.blue(color) * k).toInt().coerceAtMost(255),
    )
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
        shader = LinearGradient(0f, 0f, 0f, h.toFloat(), scaled(1.12f), scaled(0.86f), Shader.TileMode.CLAMP)
    })
    canvas.drawBitmap(Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888), 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
    return out
}

/**
 * Garis tepi persis Control Center: putih di atas-bawah, hitam di kiri-kanan, 0,9dp terlihat
 * (separuh goresan 1,8dp dipotong masker ikon sesudahnya). [white] dan [black] 0..100; 50 = terang yang sama dengan CC.
 */
internal fun drawTintedEdge(bitmap: Bitmap, outline: Path, white: Int, black: Int, stroke: Float) {
    val w = bitmap.width.toFloat()
    val h = bitmap.height.toFloat()
    val canvas = Canvas(bitmap)
    // 0..50: dari mati sampai takaran CC; 50..100: dari takaran CC sampai penuh.
    fun level(v: Int, cc: Float): Int =
        (255f * if (v <= 50) cc * v / 50f else cc + (1f - cc) * (v - 50) / 50f).toInt().coerceIn(0, 255)
    fun line(alpha: Int, rgb: Int, vertical: Boolean, stops: FloatArray, on: BooleanArray) {
        if (alpha <= 0) return
        val solid = (alpha shl 24) or rgb
        val colors = IntArray(stops.size) { if (on[it]) solid else rgb }
        canvas.drawPath(outline, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            shader = LinearGradient(0f, 0f, if (vertical) 0f else w, if (vertical) h else 0f, colors, stops, Shader.TileMode.CLAMP)
        })
    }
    line(level(white, 0.85f), 0xFFFFFF, true, floatArrayOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f), booleanArrayOf(true, true, false, false, true, true))
    line(level(black, 0.38f), 0x000000, false, floatArrayOf(0f, 0.12f, 0.88f, 1f), booleanArrayOf(true, false, false, true))
}
