package com.hoisly.launcher.lockscreen

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import com.hoisly.launcher.ui.glass.LocalGlassLight
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.glass.LocalGlassWindowOrigin
import com.hoisly.launcher.ui.glass.isLiquidGlassReady

/** Liquid glass yang bentuknya mengikuti ikon itu sendiri: tanpa kotak, hanya ikon yang terlihat. */
@Composable
internal fun GlassMark(mark: Bitmap, color: Color?, modifier: Modifier) {
    val source = LocalClockGlassSource.current ?: LocalGlassSource.current
    val windowOrigin = LocalGlassWindowOrigin.current
    val motion = LocalClockGlassMotion.current
    val light = LocalGlassLight.current
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var placed by remember { mutableStateOf(0) }
    val params = remember { HoislyGlyphGlass.Params() }
    // [ukuran] -> (topeng ikon seukuran kotak, shader kaca)
    val cache = remember(mark) { HashMap<Long, Pair<Bitmap, HoislyGlyphGlass?>>() }
    val liquid = Build.VERSION.SDK_INT >= 33 && isLiquidGlassReady()

    Canvas(modifier.onGloballyPositioned { coords[0] = it; placed++ }) {
        motion()
        placed
        val w = size.width.toInt().coerceAtLeast(1)
        val h = size.height.toInt().coerceAtLeast(1)
        val (mask, glass) = cache.getOrPut(w.toLong() shl 32 or h.toLong()) {
            val box = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val inset = w * 0.06f
            val k = minOf((w - 2 * inset) / mark.width, (h - 2 * inset) / mark.height)
            val dw = mark.width * k
            val dh = mark.height * k
            AndroidCanvas(box).drawBitmap(
                mark, null, RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
            )
            val shader = if (liquid && Build.VERSION.SDK_INT >= 33) runCatching {
                HoislyGlyphGlass(buildGlassHeight(android.graphics.Path(), w, h, 0.05f, 3, 1f, box))
            }.getOrNull() else null
            box to shader
        }
        val position = (coords[0]?.takeIf { it.isAttached }?.positionInWindow() ?: Offset.Zero) + windowOrigin
        val tint = color ?: Color.White
        var drawn = false
        if (glass != null && Build.VERSION.SDK_INT >= 33 && source?.sharp != null && source.body != null) {
            // Mengikuti slider; lapisan putih di bawah menjaga ikon tetap terbaca.
            params.level = ClockGlassLevel.entries[LockWidgetLook.level.coerceIn(0, ClockGlassLevel.entries.size - 1)]
            params.style = 1
            params.blur = 0f
            params.origin = position
            params.refractionPx = 4f * density
            params.tintR = tint.red; params.tintG = tint.green; params.tintB = tint.blue
            params.tintA = if (color == null) 0f else 0.4f
            params.rimStrength = 1f
            params.lightAngle = light.angle
            drawIntoCanvas { c ->
                val canvas = c.nativeCanvas
                canvas.saveLayer(0f, 0f, size.width, size.height, null)
                drawn = glass.draw(this, source, params)
                canvas.drawBitmap(mask, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
                canvas.restore()
            }
        }
        // Lapisan putih tipis di atas kaca; tanpa kaca (Android < 13 / tanpa wallpaper) ikon tembus pandang.
        drawIntoCanvas {
            it.nativeCanvas.drawBitmap(mask, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = PorterDuffColorFilter(tint.copy(alpha = if (drawn) 0.22f else 0.6f).toArgb(), PorterDuff.Mode.SRC_IN)
            })
        }
    }
}
