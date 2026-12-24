package com.hoisly.launcher.ui.icon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader

/**
 * Ikon Shizuku digambar sendiri: segi enam dan kucing silver langsung di atas kotak [tile],
 * sehingga kotak biru asli aplikasinya tidak ikut terbawa. Koordinat dalam skala 0..100.
 */
internal fun shizukuSilver(size: Int, tile: Int): Bitmap {
    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.scale(size / 100f, size / 100f)

    fun shade(color: Int, k: Float): Int {
        fun ch(shift: Int) = (((color shr shift) and 0xFF) * k).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
    fun gradient(top: Int, bottom: Int, from: Float, to: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, from, 0f, to, top, bottom, Shader.TileMode.CLAMP)
    }

    val background = gradient(shade(tile, 1.12f), shade(tile, 0.86f), 0f, 100f)
    canvas.drawRect(0f, 0f, 100f, 100f, background)

    val hexagon = Path().apply {
        moveTo(26f, 46f); lineTo(41f, 20f); lineTo(71f, 20f); lineTo(86f, 46f); lineTo(71f, 72f); lineTo(41f, 72f); close()
    }
    canvas.drawPath(hexagon, gradient(0xFF969FA7.toInt(), 0xFF677078.toInt(), 20f, 72f))

    val cat = Path().apply {
        moveTo(17f, 81f)
        cubicTo(13f, 70f, 14f, 58f, 19f, 52f)
        cubicTo(19f, 45f, 20f, 40f, 23f, 40f)
        cubicTo(26f, 40f, 30f, 45f, 33f, 47f)
        cubicTo(38f, 46f, 42f, 46f, 47f, 48f)
        cubicTo(51f, 45f, 55f, 41f, 58f, 42f)
        cubicTo(61f, 43f, 61f, 50f, 61f, 55f)
        cubicTo(67f, 63f, 67f, 73f, 63f, 81f)
        close()
    }
    canvas.drawPath(cat, gradient(0xFFFFFFFF.toInt(), 0xFFA6AFB6.toInt(), 40f, 81f))
    // Celah tipis sewarna kotak supaya kucing tidak menyatu dengan segi enam.
    canvas.drawPath(cat, Paint(background).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        strokeJoin = Paint.Join.ROUND
    })

    val face = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF343A40.toInt() }
    canvas.drawCircle(30f, 63f, 2.6f, face)
    canvas.drawCircle(49f, 64f, 2.6f, face)
    canvas.drawCircle(39.5f, 69f, 1.6f, face)
    return out
}
