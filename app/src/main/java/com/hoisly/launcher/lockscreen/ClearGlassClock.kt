package com.hoisly.launcher.lockscreen

import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.glass.LocalGlassWindowOrigin

/**
 * Jam kaca bening ala iOS: isi angka = wallpaper di belakangnya (dibiaskan di tepi) + garis pantulan tipis.
 * Hanya digambar GPU (klip + bitmap), tanpa height map di CPU, jadi ringan.
 * Slider: 0 = bening total, penuh = kaca buram abu-abu.
 */
@Composable
internal fun ClearGlassClock(
    text: String,
    custom: Color?,
    modifier: Modifier,
    fontRes: Int,
    weight: Float,
    stretch: Boolean,
    squash: () -> Float,
) {
    val source = LocalClockGlassSource.current ?: LocalGlassSource.current
    val windowOrigin = LocalGlassWindowOrigin.current
    var position by remember { mutableStateOf(Offset.Zero) }
    val bitmapPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val fill = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val rim = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE } }
    val matrix = remember { Matrix() }
    // [glyph, lebar tepi] -> pita tepi; dihitung ulang hanya saat bentuk angka berubah.
    val edge = remember { Path() }
    val edgeFor = remember { arrayOfNulls<Path>(1) }

    Box(modifier.onGloballyPositioned { position = it.positionInWindow() + windowOrigin }) {
        HoislySolidClock(text, Color.White, Modifier.matchParentSize(), fontRes, weight, stretch, paintGlyph = { glyph ->
            val frost = (1f - ClockGlassParams.clarity).coerceIn(0f, 1f)
            val bevel = 7f * density
            if (edgeFor[0] !== glyph) {
                edge.reset()
                Paint().apply { style = Paint.Style.STROKE; strokeWidth = bevel * 2 }.getFillPath(glyph, edge)
                edgeFor[0] = glyph
            }
            drawIntoCanvas { c ->
                val canvas = c.nativeCanvas
                fun wallpaper(bitmap: Bitmap?, down: Int, zoom: Float, alpha: Float) {
                    if (bitmap == null) return
                    matrix.setScale(down.toFloat(), down.toFloat())
                    matrix.postTranslate(-position.x, -position.y)
                    matrix.postScale(zoom, zoom, size.width / 2f, size.height / 2f)
                    bitmapPaint.alpha = (alpha * 255).toInt()
                    canvas.drawBitmap(bitmap, matrix, bitmapPaint)
                }
                val sharp = source?.sharp?.asAndroidBitmap()
                canvas.save()
                canvas.clipPath(glyph)
                if (source != null && sharp != null) {
                    wallpaper(sharp, source.sharpDownscale, 1.03f, 1f)
                    canvas.save()
                    canvas.clipPath(edge)
                    wallpaper(sharp, source.sharpDownscale, 1.14f, 1f)
                    canvas.restore()
                    if (frost > 0f) wallpaper(source.body?.asAndroidBitmap(), source.downscale, 1.03f, frost)
                }
                // Abu-abu susu mengikuti slider; tanpa slider hanya selubung sangat tipis.
                fill.color = Color(0xFFB8B8BE).copy(alpha = 0.04f + 0.38f * frost).toArgb()
                canvas.drawPaint(fill)
                if (custom != null) {
                    fill.color = custom.copy(alpha = 0.35f).toArgb()
                    canvas.drawPaint(fill)
                }
                rim.shader = null
                rim.color = Color.White.copy(alpha = 0.14f).toArgb()
                rim.strokeWidth = bevel
                canvas.drawPath(glyph, rim)
                canvas.restore()
                // Pantulan tipis di tepi: terang di kiri atas dan kanan bawah. Juga menghaluskan tepi klip.
                rim.color = android.graphics.Color.WHITE
                rim.shader = LinearGradient(
                    0f, 0f, size.width, size.height,
                    intArrayOf(0xF2FFFFFF.toInt(), 0x40FFFFFF, 0xB3FFFFFF.toInt()), null, Shader.TileMode.CLAMP,
                )
                rim.strokeWidth = 1.3f * density
                canvas.drawPath(glyph, rim)
            }
        }, squash = squash)
    }
}
