package com.hoisly.launcher.lockscreen

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import kotlin.math.roundToInt

/** Where the Lock Screen really drew its big clock, so the Notification Center can copy it pixel for pixel. */
internal object LockClockGeometry {
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("hoisly_clock_geometry", Context.MODE_PRIVATE)

    fun save(c: Context, r: Rect) {
        if (r.width <= 0f || r.height <= 0f) return
        prefs(c).edit().putFloat("top", r.top).putFloat("w", r.width).putFloat("h", r.height).apply()
    }

    /** left is unused (the clock is centred). Null until the Lock Screen has been shown once. */
    fun load(c: Context): Rect? {
        val p = prefs(c)
        val h = p.getFloat("h", 0f)
        if (h <= 0f) return null
        val top = p.getFloat("top", 0f)
        return Rect(0f, top, p.getFloat("w", 0f), top + h)
    }
}

/**
 * Depth effect layering: wallpaper < big clock < [layer] < everything composed after this element (music,
 * notifications, buttons). The object stays where it is on screen while the clock moves up by [liftPx].
 */
@Composable
internal fun Modifier.subjectInFront(
    layer: ImageBitmap?,
    liftPx: () -> Float,
    visible: () -> Boolean,
    /** Fades the object together with the clock (e.g. while the full music player opens). */
    alpha: () -> Float = { 1f },
    /** Ikut zoom wallpaper saat layar menyala supaya subjek depth tetap pas. */
    zoom: () -> Float = { 1f },
    /** Never draw the object above this element (keeps the date / status bar uncovered). */
    keepAboveClear: Boolean = false,
): Modifier {
    val view = LocalView.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { if (liftPx() <= 0.5f) origin = it.positionInRoot() }
        .drawWithContent {
            drawContent()
            val a = alpha().coerceIn(0f, 1f)
            if (layer == null || !visible() || a <= 0.003f) return@drawWithContent
            val w = view.width.toFloat()
            val h = view.height.toFloat()
            val scale = max(w / layer.width, h / layer.height)
            val dw = (layer.width * scale).roundToInt()
            val dh = (layer.height * scale).roundToInt()
            translate(-origin.x, -origin.y + liftPx()) {
                val screen = Rect(0f, 0f, w, h)
                drawContext.canvas.save()
                if (keepAboveClear) drawContext.canvas.clipRect(Rect(0f, origin.y, w, h))
                drawIntoCanvas { it.saveLayer(screen, Paint().apply { this.alpha = a }) }
                val z = zoom()
                drawContext.canvas.save()
                drawContext.transform.scale(z, z, Offset(w / 2f, h / 2f))
                drawImage(layer, dstOffset = IntOffset(((w - dw) / 2f).roundToInt(), ((h - dh) / 2f).roundToInt()), dstSize = IntSize(dw, dh))
                drawContext.canvas.restore()
                // Same dimming as over the wallpaper, only where the object has pixels.
                drawRect(
                    Brush.verticalGradient(0f to Color.Black.copy(alpha = .16f), .30f to Color.Transparent, .72f to Color.Transparent, 1f to Color.Black.copy(alpha = .30f), startY = 0f, endY = h),
                    size = androidx.compose.ui.geometry.Size(w, h),
                    blendMode = BlendMode.SrcAtop,
                )
                drawIntoCanvas { it.restore() }
                drawContext.canvas.restore()
            }
        }
}
