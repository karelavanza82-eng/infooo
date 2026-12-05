package com.hoisly.launcher.lockscreen

import android.graphics.Bitmap
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import kotlin.math.max
import kotlin.math.roundToInt

/** Small shared blurred wallpaper used as the body input for the launcher's Liquid/Frosted renderer. */
@Stable
class LockBackdropState {
    var blurred: ImageBitmap? by mutableStateOf(null)
}

/** Routes Lock Screen surfaces through the same global glass renderer as the rest of Hiosly. */
fun Modifier.wallpaperGlass(
    shape: Shape,
    tint: Color = Color.Black.copy(alpha = 0.11f),
    border: Color = Color.White.copy(alpha = 0.16f),
): Modifier = glass(
    shape = shape,
    tint = tint,
    stroke = border,
    profile = GlassProfile.Panel,
)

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
