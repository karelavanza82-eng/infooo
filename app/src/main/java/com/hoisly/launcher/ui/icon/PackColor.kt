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
        val amount = color.tintAmount.coerceIn(0f, 1f)
        if (recolorDarkTile(px, w, h, color.tint, amount) || recolorTile(px, w, h, color.tint, amount)) {
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            out.setPixels(px, 0, w, 0, 0, w, h)
            if (out !== bmp) bmp.recycle()
            bmp = out
        }
    }
    return bmp
}

/** Pixels whose colour is this close (0..1, max channel difference) to the tile colour are fully recoloured. */
private const val TILE_NEAR = 0.10f
/** Beyond this distance a pixel is glyph and is left untouched; in between it blends. */
private const val TILE_FAR = 0.26f
/** Alpha from which a pixel counts as part of the icon body (translucent glass tiles included). */
private const val BODY_ALPHA = 90

/**
 * Recolours the TILE of an icon in place (never the glyph) and returns true if the icon has a tile.
 *
 * The tile is the dominant colour cluster of the icon (so it works for opaque and translucent glass tiles, with a
 * glyph over the corners or not). An icon only counts as tiled when its body fills most of its square box and the
 * corners carry the tile colour; bare glyphs, round shapes and full-art icons (clock, camera) are left alone.
 * Everything clearly different from the tile colour is the glyph and keeps its own pixels; the soft edge between
 * the two blends. The tile keeps a little of its own gloss / gradient.
 */
internal fun recolorTile(px: IntArray, w: Int, h: Int, tint: Int, amount: Float): Boolean {
    if (w != h || amount <= 0f) return false
    val box = opaqueBounds(px, w, BODY_ALPHA) ?: return false
    val bw = box.right - box.left; val bh = box.bottom - box.top
    if (bw < w / 2 || bh < h / 2) return false
    val aspect = bw.toFloat() / bh
    if (aspect < 0.85f || aspect > 1.18f) return false

    // 3-bit-per-channel histogram of the body; the dominant cell (with its neighbours) is the tile colour.
    val cnt = IntArray(512); val sr = LongArray(512); val sg = LongArray(512); val sb = LongArray(512)
    var body = 0
    for (p in px) {
        if ((p ushr 24) < BODY_ALPHA) continue
        val r = (p shr 16) and 0xFF; val g = (p shr 8) and 0xFF; val b = p and 0xFF
        val k = ((r shr 5) shl 6) or ((g shr 5) shl 3) or (b shr 5)
        cnt[k]++; sr[k] += r.toLong(); sg[k] += g.toLong(); sb[k] += b.toLong(); body++
    }
    // A tile fills its box (a rounded square covers ~95%, a circle 78%, a glyph far less).
    if (body < bw * bh * 0.85f) return false
    var best = -1; var bestSum = 0
    for (r in 0..7) for (g in 0..7) for (b in 0..7) {
        var sum = 0
        for (dr in -1..1) for (dg in -1..1) for (db in -1..1) {
            val rr = r + dr; val gg = g + dg; val bb = b + db
            if (rr in 0..7 && gg in 0..7 && bb in 0..7) sum += cnt[(rr shl 6) or (gg shl 3) or bb]
        }
        if (sum > bestSum) { bestSum = sum; best = (r shl 6) or (g shl 3) or b }
    }
    if (best < 0 || bestSum < body * 0.35f) return false
    var n = 0L; var tr0 = 0L; var tg0 = 0L; var tb0 = 0L
    val br0 = best shr 6; val bg0 = (best shr 3) and 7; val bb0 = best and 7
    for (dr in -1..1) for (dg in -1..1) for (db in -1..1) {
        val rr = br0 + dr; val gg = bg0 + dg; val bb = bb0 + db
        if (rr in 0..7 && gg in 0..7 && bb in 0..7) {
            val k = (rr shl 6) or (gg shl 3) or bb
            n += cnt[k]; tr0 += sr[k]; tg0 += sg[k]; tb0 += sb[k]
        }
    }
    if (n == 0L) return false
    val br = tr0 / n / 255f; val bg = tg0 / n / 255f; val bb = tb0 / n / 255f

    fun dist(p: Int): Float = maxOf(
        kotlin.math.abs(((p shr 16) and 0xFF) / 255f - br),
        kotlin.math.abs(((p shr 8) and 0xFF) / 255f - bg),
        kotlin.math.abs((p and 0xFF) / 255f - bb),
    )
    // The corners of the box must carry the tile colour (otherwise the art runs to the edge: not a plain tile).
    var cornerHits = 0
    for ((fx, fy) in listOf(0.13f to 0.13f, 0.87f to 0.13f, 0.13f to 0.87f, 0.87f to 0.87f)) {
        val x = (box.left + fx * (bw - 1)).toInt().coerceIn(0, w - 1)
        val y = (box.top + fy * (bh - 1)).toInt().coerceIn(0, h - 1)
        val p = px[y * w + x]
        if ((p ushr 24) >= BODY_ALPHA && dist(p) < TILE_FAR) cornerHits++
    }
    if (cornerHits < 3) return false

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
        val t = ((TILE_FAR - dist(p)) / (TILE_FAR - TILE_NEAR)).coerceIn(0f, 1f)
        val weight = t * t * (3f - 2f * t) * amount
        if (weight <= 0f) continue
        val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
        val shade = (1f + (lum - baseLum) * 0.8f).coerceIn(0.8f, 1.25f)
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


// region Studio recolor (black icon packs)

/** Tile pixels at or below this luma are fully recoloured; above [DARK_FAR] a pixel is glyph and stays. */
private const val DARK_NEAR = 0.22f
private const val DARK_FAR = 0.40f
/** Pixels this saturated are coloured art (not black tile / white glyph) and are protected. */
private const val CHROMA_NEAR = 0.28f
private const val CHROMA_FAR = 0.55f
/** Alpha from which a corner probe counts (clear / glass black packs have a see-through tile). */
private const val PROBE_ALPHA = 36
/** Share of [amount] by which the white glyph picks up the tile colour, like the glass glyphs of Icon Studio. */
private const val GLYPH_TINT = 0f

private fun smooth(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Icon-Studio style recolour of a BLACK (dark) tile: the black / near-black body of the icon is replaced by [tint]
 * while its own gloss, gradient and rim light survive (a lighter black becomes a lighter tint, a darker black a
 * darker tint), so the new colour never "loses" to the black underneath. Bright glyph pixels are kept.
 *
 * It works per pixel on luminance, not on one detected tile colour, so gradient glass tiles, clear packs and
 * icons whose glyph covers a lot of the tile (clock, calendar, notes) are all handled. Returns false when the
 * icon does not have a dark tile (the caller then tries [recolorTile]).
 */
internal fun recolorDarkTile(px: IntArray, w: Int, h: Int, tint: Int, amount: Float): Boolean {
    if (w != h || amount <= 0f) return false
    val box = opaqueBounds(px, w, PROBE_ALPHA) ?: return false
    val bw = box.right - box.left; val bh = box.bottom - box.top
    if (bw < w / 2 || bh < h / 2) return false
    val aspect = bw.toFloat() / bh
    if (aspect < 0.85f || aspect > 1.18f) return false

    fun lumaAt(fx: Float, fy: Float): Float {
        val x = (box.left + fx * (bw - 1)).toInt().coerceIn(0, w - 1)
        val y = (box.top + fy * (bh - 1)).toInt().coerceIn(0, h - 1)
        val p = px[y * w + x]
        return if ((p ushr 24) < PROBE_ALPHA) -1f else luma(p)
    }
    // Corners and edge middles of the tile: a dark tile is dark at (almost) all of them.
    val probes = listOf(0.13f to 0.13f, 0.87f to 0.13f, 0.13f to 0.87f, 0.87f to 0.87f,
        0.5f to 0.08f, 0.5f to 0.92f, 0.08f to 0.5f, 0.92f to 0.5f)
    val samples = probes.map { (fx, fy) -> lumaAt(fx, fy) }.filter { it >= 0f }
    if (samples.size < 5) return false
    val dark = samples.count { it < DARK_NEAR + 0.04f }
    if (dark < samples.size - 1) return false
    val baseL = samples.sorted()[samples.size / 2]

    val tr = ((tint shr 16) and 0xFF) / 255f
    val tg = ((tint shr 8) and 0xFF) / 255f
    val tb = (tint and 0xFF) / 255f
    for (i in px.indices) {
        val p = px[i]
        val a = p ushr 24
        if (a == 0) continue
        val r = ((p shr 16) and 0xFF) / 255f
        val g = ((p shr 8) and 0xFF) / 255f
        val b = (p and 0xFF) / 255f
        val l = 0.2126f * r + 0.7152f * g + 0.0722f * b
        val chroma = maxOf(r, g, b) - minOf(r, g, b)
        val tile = (1f - smooth(DARK_NEAR, DARK_FAR, l)) * (1f - smooth(CHROMA_NEAR, CHROMA_FAR, chroma))
        val weight = tile * amount
        // Gloss of the old black is kept: lighter black -> lighter tint, darker black -> darker tint.
        val shade = (0.66f + (l - baseL) * 2.4f).coerceIn(0.40f, 1.40f)
        val nr = (tr * shade).coerceIn(0f, 1f)
        val ng = (tg * shade).coerceIn(0f, 1f)
        val nb = (tb * shade).coerceIn(0f, 1f)
        if (weight <= 0.001f) {
            // Bright glyph: only a whisper of the tile colour, so it sits in the tile like glass.
            if (GLYPH_TINT > 0f && a >= BODY_ALPHA && l > DARK_FAR) {
                val k = GLYPH_TINT * amount * (1f - l * 0.5f)
                val or = ((r + (tr * 1.15f - r) * k).coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                val og = ((g + (tg * 1.15f - g) * k).coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                val ob = ((b + (tb * 1.15f - b) * k).coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                px[i] = (a shl 24) or (or.coerceIn(0, 255) shl 16) or (og.coerceIn(0, 255) shl 8) or ob.coerceIn(0, 255)
            }
            continue
        }
        val or = ((r + (nr - r) * weight) * 255f + 0.5f).toInt().coerceIn(0, 255)
        val og = ((g + (ng - g) * weight) * 255f + 0.5f).toInt().coerceIn(0, 255)
        val ob = ((b + (nb - b) * weight) * 255f + 0.5f).toInt().coerceIn(0, 255)
        // Clear / glass black tiles would let the wallpaper wash the new colour out: the tile body turns solid.
        val na = if (a > 40) (a + ((255 - a) * weight)).toInt().coerceIn(0, 255) else a
        px[i] = (na shl 24) or (or shl 16) or (og shl 8) or ob
    }
    return true
}

// endregion
