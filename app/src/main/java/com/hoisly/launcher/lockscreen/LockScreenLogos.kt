package com.hoisly.launcher.lockscreen

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.glass
import com.hoisly.launcher.ui.glass.isLiquidGlassReady
import com.hoisly.launcher.ui.glass.resolveGlassMode

/** Room around a glass logo for its shadow, in dp (the layer must be big enough to hold it). */
private val LOGO_PAD = 6.dp

/**
 * One app logo of the lock screen (Spotify, TikTok) the way iOS draws it: just the logo, NOT inside a
 * circle. In Liquid glass mode the logo itself is a piece of liquid glass (the wallpaper shows through
 * its shape, with a bevel, rim and shadow); in Frosted mode it is a plain white logo.
 *
 * @param glyph white-on-transparent logo drawable; its alpha is the shape of the glass.
 * @param height visible height of the logo; the width follows the drawable's aspect ratio.
 */
@Composable
fun LockAppLogo(glyph: Int, height: Dp, onClick: () -> Unit, modifier: Modifier = Modifier, tintColor: androidx.compose.ui.graphics.Color? = null) {
    val context = LocalContext.current
    val style = LocalGlassStyle.current
    val liquid = resolveGlassMode(style.mode, Build.VERSION.SDK_INT, isLiquidGlassReady()) == GlassMode.Liquid
    val source = remember(glyph) {
        runCatching {
            BitmapFactory.decodeResource(context.resources, glyph, BitmapFactory.Options().apply { inScaled = false })
        }.getOrNull()
    }
    val aspect = if (source != null && source.height > 0) source.width / source.height.toFloat() else 1f
    val width = height * aspect
    // The touch target keeps its old size, but nothing is drawn behind the logo.
    Box(
        modifier.size(52.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (liquid && source != null && tintColor == null) {
            GlassLogo(source, width, height)
        } else {
            Image(
                painterResource(glyph), null,
                Modifier.requiredSize(width, height).alpha(0.96f),
                contentScale = ContentScale.Fit,
                colorFilter = tintColor?.let { androidx.compose.ui.graphics.ColorFilter.tint(it) },
            )
        }
    }
}

/** The logo as glass: the global glass body cut to the logo's shape, plus a crisp bevel / rim / shadow. */
@Composable
private fun GlassLogo(source: Bitmap, width: Dp, height: Dp) {
    val style = LocalGlassStyle.current
    // Same trick as the clock digits: the glass renderer's own rim belongs to the BOX, so it is switched
    // off here and the relief below follows the real outline of the logo instead.
    CompositionLocalProvider(LocalGlassStyle provides style.copy(edge = false, refraction = 0f)) {
        Spacer(
            Modifier
                .requiredSize(width + LOGO_PAD * 2, height + LOGO_PAD * 2)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithCache {
                    val pad = LOGO_PAD.toPx()
                    val boxW = size.width.toInt().coerceAtLeast(1)
                    val boxH = size.height.toInt().coerceAtLeast(1)
                    val logoW = (boxW - 2 * pad).toInt().coerceAtLeast(1)
                    val logoH = (boxH - 2 * pad).toInt().coerceAtLeast(1)
                    // Mask: the logo centred in a transparent bitmap as big as the whole box, so the DstIn
                    // below also clears the glass around it.
                    val mask = Bitmap.createBitmap(boxW, boxH, Bitmap.Config.ARGB_8888)
                    Canvas(mask).drawBitmap(
                        Bitmap.createScaledBitmap(source, logoW, logoH, true),
                        (boxW - logoW) / 2f, (boxH - logoH) / 2f,
                        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
                    )
                    val maskImage = mask.asImageBitmap()
                    val relief = logoRelief(mask, 1.3.dp.toPx()).asImageBitmap()
                    onDrawWithContent {
                        drawContent() // the glass body of the whole box
                        drawImage(maskImage, topLeft = Offset.Zero, blendMode = BlendMode.DstIn)
                        // Same colour as the flashlight / camera glyphs: bright white glass, never black. The glass body
                        // alone read as black on a dark wallpaper, so the logo is filled white (slightly see-through).
                        drawImage(
                            maskImage, topLeft = Offset.Zero, alpha = 0.92f,
                            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color.White, BlendMode.SrcIn),
                        )
                        drawImage(relief, topLeft = Offset.Zero)
                    }
                }
                .glass(RoundedCornerShape(1.dp), tint = Color.White.copy(alpha = 0.55f)),
        )
    }
}

/**
 * Relief of a logo mask as one transparent bitmap of the same size: a soft shadow OUTSIDE the logo, then on its
 * inside a light edge on the top-left, a shade on the bottom-right and a thin bright rim.
 */
private fun logoRelief(mask: Bitmap, bw: Float): Bitmap {
    val w = mask.width
    val h = mask.height
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val erase = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    // 1) Shadow: the blurred shape, a little lower, with the logo itself cut out of it.
    val blur = Paint().apply { maskFilter = BlurMaskFilter(bw * 1.6f, BlurMaskFilter.Blur.NORMAL) }
    val offset = IntArray(2)
    val shadow = mask.extractAlpha(blur, offset)
    paint.color = android.graphics.Color.argb(45, 0, 0, 0)
    c.drawBitmap(shadow, offset[0] + bw * 0.2f, offset[1] + bw * 0.8f, paint)
    c.drawBitmap(mask, 0f, 0f, erase)
    paint.color = android.graphics.Color.BLACK

    // 2) Edges: the mask minus a copy of itself shifted by (dx, dy) leaves only the edge facing away from it.
    fun edge(dx: Float, dy: Float, color: Int, alpha: Int) {
        val e = mask.copy(Bitmap.Config.ARGB_8888, true)
        Canvas(e).drawBitmap(mask, dx, dy, erase)
        val tinted = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(tinted).apply {
            drawBitmap(e, 0f, 0f, null)
            drawColor(color, PorterDuff.Mode.SRC_IN)
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.alpha = alpha }
        c.drawBitmap(tinted, 0f, 0f, p)
        e.recycle()
        tinted.recycle()
    }
    edge(bw * 1.4f, bw * 1.4f, android.graphics.Color.WHITE, 230)        // lit top-left bevel
    edge(-bw * 1.4f, -bw * 1.4f, android.graphics.Color.rgb(150, 156, 168), 110) // soft grey-blue shade bottom-right (not black)
    edge(bw * 0.6f, bw * 0.6f, android.graphics.Color.WHITE, 255)        // thin crisp rim on the lit side
    shadow.recycle()
    return out
}
