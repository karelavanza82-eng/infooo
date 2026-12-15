package com.hoisly.launcher.ui.icon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Colour adjustment for icons that come from an installed icon pack (APK).
 *
 * A pack's art is fixed (often a black tile with a white glyph), so hue / saturation alone cannot recolour
 * it. [tintAmount] therefore maps the icon like a duotone: black becomes a deep shade of [tint], white stays
 * white. At 100% every icon becomes a tinted glass tile with a white glyph; in between it is a blend with the
 * original art. [hue], [saturation] and [brightness] act first and suit colourful packs.
 */
data class PackColor(
    /** Hue rotation in degrees, -180..180. */
    val hue: Float = 0f,
    /** 0 = grey, 1 = original, 2 = very vivid. */
    val saturation: Float = 1f,
    /** -0.5 (darker) .. 0.5 (lighter). */
    val brightness: Float = 0f,
    /** Opaque ARGB tint colour of the duotone. */
    val tint: Int = DEFAULT_PACK_TINT,
    /** 0 = no tint .. 1 = full duotone. */
    val tintAmount: Float = 0f,
) {
    val isNone: Boolean
        get() = hue == 0f && saturation == 1f && brightness == 0f && tintAmount <= 0f

    /** Part of the icon cache key: a different adjustment must never reuse an old bitmap. */
    val key: String
        get() = if (isNone) "" else "c${hue.roundToInt()}_${(saturation * 100).roundToInt()}_" +
            "${(brightness * 100).roundToInt()}_${Integer.toHexString(tint)}_${(tintAmount * 100).roundToInt()}"

    companion object {
        val None = PackColor()
    }
}

const val DEFAULT_PACK_TINT: Int = 0xFF4C9BFF.toInt()

/** Colour matrix of this adjustment (alpha is never touched, so the icon keeps its shape). */
internal fun PackColor.matrix(): ColorMatrix {
    val m = ColorMatrix()
    m.setSaturation(saturation.coerceIn(0f, 2f))
    if (hue != 0f) {
        val r = Math.toRadians(hue.toDouble())
        val c = cos(r).toFloat(); val s = sin(r).toFloat()
        m.postConcat(ColorMatrix(floatArrayOf(
            0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f, 0f, 0f,
            0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f, 0f, 0f,
            0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )))
    }
    if (brightness != 0f) {
        val o = brightness.coerceIn(-0.5f, 0.5f) * 255f
        m.postConcat(ColorMatrix(floatArrayOf(
            1f, 0f, 0f, 0f, o,
            0f, 1f, 0f, 0f, o,
            0f, 0f, 1f, 0f, o,
            0f, 0f, 0f, 1f, 0f,
        )))
    }
    val a = tintAmount.coerceIn(0f, 1f)
    if (a > 0f) m.postConcat(duotone(tint, a))
    return m
}

/** Luminance -> [shadow .. white], blended with the identity by [amount]. */
private fun duotone(tint: Int, amount: Float): ColorMatrix {
    // The darkest tone is a deep shade of the tint, so a black tile turns into dark glass of that colour.
    val sr = ((tint shr 16) and 0xFF) / 255f * SHADOW
    val sg = ((tint shr 8) and 0xFF) / 255f * SHADOW
    val sb = (tint and 0xFF) / 255f * SHADOW
    val lr = 0.2126f; val lg = 0.7152f; val lb = 0.0722f
    fun row(shadow: Float, row: Int): FloatArray {
        val k = 1f - shadow
        return floatArrayOf(lr * k, lg * k, lb * k, 0f, shadow * 255f)
    }
    val d = row(sr, 0) + row(sg, 1) + row(sb, 2) + floatArrayOf(0f, 0f, 0f, 1f, 0f)
    val identity = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
    return ColorMatrix(FloatArray(20) { identity[it] * (1f - amount) + d[it] * amount })
}

private const val SHADOW = 0.12f

/** Returns [src] recoloured by [color]. [src] may be recycled; use the returned bitmap. */
internal fun applyPackColor(src: Bitmap, color: PackColor): Bitmap {
    if (color.isNone) return src
    val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(color.matrix()) }
    Canvas(out).drawBitmap(src, 0f, 0f, paint)
    if (out !== src) src.recycle()
    return out
}
