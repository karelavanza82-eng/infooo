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
 * [tintAmount] recolours ONLY the tile (the square / rounded background) of the icon with [tint]; the glyph on top
 * keeps the pack's own colours (e.g. the grey symbol). The tile is found per icon: its colour is sampled near the
 * corners and edges, and every pixel close to that colour becomes the tint, so soft edges around the glyph stay
 * smooth. [hue], [saturation] and [brightness] act on the whole icon first and suit colourful packs.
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
        get() = if (isNone) "" else "t2c${hue.roundToInt()}_${(saturation * 100).roundToInt()}_" +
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
    return m
}

/** True when [matrix] changes anything (hue / saturation / brightness); the tile tint is applied separately. */
internal fun PackColor.hasMatrixAdjustment(): Boolean = hue != 0f || saturation != 1f || brightness != 0f

/** Returns [src] recoloured by [color]. [src] may be recycled; use the returned bitmap. */
internal fun applyPackColor(src: Bitmap, color: PackColor): Bitmap {
    if (color.isNone) return src
    var bmp = src
    if (color.hasMatrixAdjustment()) {
        val out = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(color.matrix()) }
        Canvas(out).drawBitmap(bmp, 0f, 0f, paint)
        if (out !== bmp) bmp.recycle()
        bmp = out
    }
    if (color.tintAmount > 0f) {
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        if (recolorTile(px, w, h, color.tint, color.tintAmount.coerceIn(0f, 1f))) {
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            out.setPixels(px, 0, w, 0, 0, w, h)
            if (out !== bmp) bmp.recycle()
            bmp = out
        }
    }
    return bmp
}

/** Pixels whose colour is this close (0..1, max channel difference) to the tile colour are fully recoloured. */
private const val TILE_NEAR = 0.16f
/** Beyond this distance a pixel is glyph and is left untouched; in between it blends. */
private const val TILE_FAR = 0.38f

/**
 * Recolours the tile of an icon in place and returns true if the icon has a tile. The tile colour is the per-channel
 * median of up to 12 samples taken just inside the corners and edges of the icon's opaque box. The glyph (anything
 * clearly different from that colour) keeps its pixels. The tile keeps a little of its own light and shade
 * (gloss, gradient) so it does not turn into a flat sticker.
 */
internal fun recolorTile(px: IntArray, w: Int, h: Int, tint: Int, amount: Float): Boolean {
    if (w != h) return false
    val box = opaqueBounds(px, w) ?: return false
    val bw = box.right - box.left; val bh = box.bottom - box.top
    if (bw < w / 2 || bh < h / 2) return false
    fun at(fx: Float, fy: Float): Int {
        val x = (box.left + fx * (bw - 1)).toInt().coerceIn(0, w - 1)
        val y = (box.top + fy * (bh - 1)).toInt().coerceIn(0, h - 1)
        return px[y * w + x]
    }
    val probes = listOf(
        0.14f to 0.14f, 0.86f to 0.14f, 0.14f to 0.86f, 0.86f to 0.86f,
        0.5f to 0.05f, 0.5f to 0.95f, 0.05f to 0.5f, 0.95f to 0.5f,
        0.3f to 0.08f, 0.7f to 0.92f, 0.08f to 0.7f, 0.92f to 0.3f,
    )
    val samples = probes.map { (fx, fy) -> at(fx, fy) }.filter { (it ushr 24) >= TILE_ALPHA }
    // A tile fills the corners. A bare glyph or a round shape has transparent corners: leave it alone.
    val corners = listOf(0.12f to 0.12f, 0.88f to 0.12f, 0.12f to 0.88f, 0.88f to 0.88f)
        .count { (fx, fy) -> (at(fx, fy) ushr 24) >= TILE_ALPHA }
    if (corners < 3 || samples.size < 6) return false
    fun median(sel: (Int) -> Int): Float = samples.map(sel).sorted()[samples.size / 2] / 255f
    val br = median { (it shr 16) and 0xFF }
    val bg = median { (it shr 8) and 0xFF }
    val bb = median { it and 0xFF }
    val tr = ((tint shr 16) and 0xFF) / 255f
    val tg = ((tint shr 8) and 0xFF) / 255f
    val tb = (tint and 0xFF) / 255f
    val baseLum = 0.2126f * br + 0.7152f * bg + 0.0722f * bb
    for (i in px.indices) {
        val p = px[i]
        val a = p ushr 24
        if (a == 0) continue
        val r = ((p shr 16) and 0xFF) / 255f
        val g = ((p shr 8) and 0xFF) / 255f
        val b = (p and 0xFF) / 255f
        val dist = maxOf(kotlin.math.abs(r - br), kotlin.math.abs(g - bg), kotlin.math.abs(b - bb))
        val t = ((TILE_FAR - dist) / (TILE_FAR - TILE_NEAR)).coerceIn(0f, 1f)
        val weight = t * t * (3f - 2f * t) * amount
        if (weight <= 0f) continue
        // Keep the tile's own gloss / gradient: lighter-than-base pixels lighten the tint, darker ones darken it.
        val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
        val shade = (1f + (lum - baseLum) * 1.1f).coerceIn(0.7f, 1.35f)
        val nr = (tr * shade).coerceIn(0f, 1f)
        val ng = (tg * shade).coerceIn(0f, 1f)
        val nb = (tb * shade).coerceIn(0f, 1f)
        val or = ((r + (nr - r) * weight) * 255f + 0.5f).toInt().coerceIn(0, 255)
        val og = ((g + (ng - g) * weight) * 255f + 0.5f).toInt().coerceIn(0, 255)
        val ob = ((b + (nb - b) * weight) * 255f + 0.5f).toInt().coerceIn(0, 255)
        // A translucent glass tile would let the wallpaper wash the colour out: make the tile body solid.
        val na = if (a > 40) (a + ((255 - a) * weight)).toInt().coerceIn(0, 255) else a
        px[i] = (na shl 24) or (or shl 16) or (og shl 8) or ob
    }
    return true
}

private const val TILE_ALPHA = 200
