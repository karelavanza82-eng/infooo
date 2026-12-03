package com.hoisly.launcher.lockscreen

import android.graphics.Bitmap
import androidx.compose.foundation.border
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass as hoislyGlass
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * A blurred copy of the lock-screen wallpaper, shared by every glass surface of the lock screen
 * (notification cards, music widget, battery widget, round buttons). Each surface draws the part
 * of this blurred image that lies exactly behind it, so the card shows the *wallpaper* blurred
 * behind it — on every Android version, without RenderEffect.
 */
@Stable
class LockBackdropState {
    var blurred: ImageBitmap? by mutableStateOf(null)
    var rootSize: IntSize by mutableStateOf(IntSize.Zero)
}

val LocalLockBackdrop = staticCompositionLocalOf { LockBackdropState() }

private val GlassSaturation = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.08f) })

/**
 * Frosted glass made from the blurred wallpaper behind this element, a [tint] on top and a hairline
 * [border]. The element must not be scaled relative to the screen for the alignment to be exact
 * (small graphicsLayer animations are fine).
 */
fun Modifier.wallpaperGlass(
    shape: Shape,
    tint: Color = Color.Black.copy(alpha = 0.11f),
    border: Color = Color.White.copy(alpha = 0.16f),
): Modifier = composed {
    val backdrop = LocalLockBackdrop.current
    val style = LocalGlassStyle.current
    if (style.mode == GlassMode.Liquid) {
        return@composed this.hoislyGlass(shape = shape, tint = tint, profile = GlassProfile.Panel)
    }
    val position = remember { PositionHolder() }
    this
        .onGloballyPositioned { position.value = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            val image = backdrop.blurred
            val root = backdrop.rootSize
            if (image != null && root.width > 0 && root.height > 0) {
                // Same mapping as ContentScale.Crop used for the sharp wallpaper.
                val scale = max(root.width.toFloat() / image.width, root.height.toFloat() / image.height)
                val srcW = (root.width / scale).roundToInt().coerceIn(1, image.width)
                val srcH = (root.height / scale).roundToInt().coerceIn(1, image.height)
                val srcX = ((image.width - srcW) / 2).coerceAtLeast(0)
                val srcY = ((image.height - srcH) / 2).coerceAtLeast(0)
                val p = position.value
                drawImage(
                    image = image,
                    srcOffset = IntOffset(srcX, srcY),
                    srcSize = IntSize(srcW, srcH),
                    dstOffset = IntOffset(-p.x.roundToInt(), -p.y.roundToInt()),
                    dstSize = root,
                    filterQuality = FilterQuality.Low,
                    colorFilter = GlassSaturation,
                )
            } else {
                drawRect(Color(0xFF65727A).copy(alpha = 0.10f))
                drawRect(Color.White.copy(alpha = 0.045f))
            }
            drawRect(tint)
        }
        .border(0.7.dp, border, shape)
}

/** Holds the last on-screen position; read in draw only, so moving does not recompose. */
private class PositionHolder {
    var value: Offset by mutableStateOf(Offset.Zero)
}

/** Small, heavily blurred copy of [source] for [wallpaperGlass]. Call off the main thread. */
fun blurForGlass(source: ImageBitmap): ImageBitmap? = runCatching {
    val src = source.asAndroidBitmap().let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
    val targetW = 140
    val targetH = (src.height * targetW / src.width.toFloat()).roundToInt().coerceAtLeast(1)
    val small = Bitmap.createScaledBitmap(src, targetW, targetH, true).copy(Bitmap.Config.ARGB_8888, true)
    val w = small.width
    val h = small.height
    var a = IntArray(w * h)
    var b = IntArray(w * h)
    small.getPixels(a, 0, w, 0, 0, w, h)
    repeat(3) {
        boxPass(a, b, w, h, RADIUS, horizontal = true)
        boxPass(b, a, w, h, RADIUS, horizontal = false)
    }
    small.setPixels(a, 0, w, 0, 0, w, h)
    small.asImageBitmap()
}.getOrNull()

private const val RADIUS = 5

private fun boxPass(input: IntArray, output: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
    val lines = if (horizontal) h else w
    val length = if (horizontal) w else h
    val window = 2 * r + 1
    for (line in 0 until lines) {
        fun idx(i: Int): Int {
            val c = i.coerceIn(0, length - 1)
            return if (horizontal) line * w + c else c * w + line
        }
        var sa = 0; var sr = 0; var sg = 0; var sb = 0
        for (i in -r..r) {
            val p = input[idx(i)]
            sa += p ushr 24; sr += (p shr 16) and 0xFF; sg += (p shr 8) and 0xFF; sb += p and 0xFF
        }
        for (i in 0 until length) {
            output[idx(i)] = ((sa / window) shl 24) or ((sr / window) shl 16) or ((sg / window) shl 8) or (sb / window)
            val out = input[idx(i - r)]
            val inn = input[idx(i + r + 1)]
            sa += (inn ushr 24) - (out ushr 24)
            sr += ((inn shr 16) and 0xFF) - ((out shr 16) and 0xFF)
            sg += ((inn shr 8) and 0xFF) - ((out shr 8) and 0xFF)
            sb += (inn and 0xFF) - (out and 0xFF)
        }
    }
}
