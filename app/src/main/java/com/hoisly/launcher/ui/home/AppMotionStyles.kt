package com.hoisly.launcher.ui.home

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.util.lerp
import com.hoisly.launcher.ui.theme.Motion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * App open / close styles. Only three motions are left:
 *
 * Open styles : 0 Hoisly Signature, 1 Flagship Glide.
 * Close styles: 0 Hoisly Signature, 1 Dynamic Island, 2 Flagship Glide.
 *
 * Hoisly Signature ([drawHoislySignature]) and the Dynamic Island suck ([drawIslandSuck]) live in AppTransition.kt
 * and are untouched. "Flagship Glide" is measured frame by frame from the reference recording (window grows out of
 * the icon, height leading width, home blurred; closing shrinks toward the icon while leaning into the direction
 * of travel).
 *
 * Flagship stability: every curve is a monotone cubic (no overshoot, so the window can never wobble past its
 * end position), the first segment starts at the real icon so there is no velocity jump after the "pop", and
 * pictures are drawn with a float transform instead of rounded integer rectangles (no sub-pixel shimmer).
 */
object AppMotion {
    val openNames = listOf("Hoisly Signature", "Flagship Glide")
    val closeNames = listOf("Hoisly Signature", "Dynamic Island", "Flagship Glide")

    const val OPEN_STYLE_MAX = 1
    const val CLOSE_STYLE_MAX = 2

    /** 1 for the Flagship open style, 0 for Signature. */
    fun openLookId(style: Int): Int = if (style == 1) 1 else 0

    /** 1 for the Flagship close style (close style 2), 0 otherwise. */
    fun closeLookId(style: Int): Int = if (style == 2) 1 else 0

    /** Close style that flies into the Dynamic Island. */
    fun isIslandClose(style: Int): Boolean = style == 1

    const val FLAGSHIP_OPEN_MS = 560
    const val FLAGSHIP_CLOSE_MS = 780
    private const val FLAGSHIP_HOME_SHRINK = 0.075f
    private const val FLAGSHIP_TILT_DEG = 9.5f

    fun openBaseMs(style: Int): Int = if (style == 1) FLAGSHIP_OPEN_MS else SignatureMotion.OPEN_MS
    fun closeBaseMs(style: Int): Int = when (style) {
        0 -> SignatureMotion.CLOSE_MS
        1 -> SignatureMotion.CLOSE_ISLAND_MS
        else -> FLAGSHIP_CLOSE_MS
    }

    /** How much the home screen shrinks while an app is up (0 = not at all). */
    fun homeShrink(lookId: Int): Float = if (lookId == 1) FLAGSHIP_HOME_SHRINK else Motion.APP_HOME_SHRINK

    /** 0..1 blur of the home screen for the flagship look, driven by the surface progress (1 = app up). */
    fun homeBlur(lookId: Int, progress: Float): Float =
        if (lookId == 1) smoothStep(progress / 0.85f).coerceIn(0f, 1f) else 0f

    internal const val TILT_DEG = FLAGSHIP_TILT_DEG

    // ---- measured tables -------------------------------------------------------------------------------------
    // Open, u = 0 on the icon, 1 = full screen. Values are fractions of the screen. The table starts at the first
    // measured window frame (u = OPEN_POP_U); the curve is extended back to u = 0 with the real icon values.
    internal val OPEN_W = curveOf(0.135f to 0.46f, 0.19f to 0.58f, 0.385f to 0.82f, 0.46f to 0.87f, 0.52f to 0.91f, 0.58f to 0.94f, 0.71f to 0.96f, 0.85f to 0.98f, 1f to 1f)
    internal val OPEN_H = curveOf(0.135f to 0.38f, 0.19f to 0.52f, 0.385f to 0.70f, 0.46f to 0.80f, 0.52f to 0.90f, 0.60f to 0.97f, 0.72f to 1f, 1f to 1f)
    internal val OPEN_CX = curveOf(0.135f to 0.42f, 0.19f to 0.50f, 0.385f to 0.84f, 0.52f to 1f, 1f to 1f)
    internal val OPEN_TOP = curveOf(0.135f to 0f, 0.385f to 0.35f, 0.52f to 0.70f, 0.72f to 1f, 1f to 1f)

    // Close, v = 0 at full screen, 1 = icon size: one progress value moves, sizes and tilts everything.
    internal val CLOSE_F = curveOf(0f to 0f, 0.09f to 0.03f, 0.21f to 0.14f, 0.30f to 0.27f, 0.39f to 0.42f, 0.51f to 0.54f, 0.61f to 0.64f, 0.70f to 0.72f, 0.85f to 0.87f, 1f to 1f)

    /** Share of the closing timeline spent moving the window; the rest is the icon settling while home clears. */
    internal const val CLOSE_WINDOW_SHARE = 0.42f
}

/**
 * Monotone cubic (Fritsch-Carlson / PCHIP) curve through the given points. Unlike a plain finite-difference
 * Hermite it never overshoots between points, which is what made the flagship window wobble near its end.
 *
 * With [at]'s `y0` given, a virtual first point (0, y0) is put in front of the table so the curve starts
 * exactly at that value and stays C1 across the first measured point. No allocation per call.
 */
internal class Curve(private val xs: FloatArray, private val ys: FloatArray) {
    private fun px(i: Int, virt: Int): Float = if (virt == 1 && i == 0) 0f else xs[i - virt]
    private fun py(i: Int, virt: Int, y0: Float): Float = if (virt == 1 && i == 0) y0 else ys[i - virt]
    private fun slope(i: Int, j: Int, virt: Int, y0: Float): Float =
        (py(j, virt, y0) - py(i, virt, y0)) / (px(j, virt) - px(i, virt))

    private fun sgn(v: Float): Int = if (v > 0f) 1 else if (v < 0f) -1 else 0

    /** Three-point end tangent, clamped so the curve stays monotone. */
    private fun endTangent(hA: Float, hB: Float, dA: Float, dB: Float): Float {
        if (dA == 0f) return 0f
        val m = ((2f * hA + hB) * dA - hA * dB) / (hA + hB)
        return when {
            sgn(m) != sgn(dA) -> 0f
            sgn(dA) != sgn(dB) && abs(m) > 3f * abs(dA) -> 3f * dA
            else -> m
        }
    }

    private fun tangent(i: Int, n: Int, virt: Int, y0: Float): Float {
        if (n < 2) return 0f
        if (n == 2) return slope(0, 1, virt, y0)
        if (i == 0) {
            val h0 = px(1, virt) - px(0, virt)
            val h1 = px(2, virt) - px(1, virt)
            return endTangent(h0, h1, slope(0, 1, virt, y0), slope(1, 2, virt, y0))
        }
        if (i == n - 1) {
            val hA = px(n - 1, virt) - px(n - 2, virt)
            val hB = px(n - 2, virt) - px(n - 3, virt)
            return endTangent(hA, hB, slope(n - 2, n - 1, virt, y0), slope(n - 3, n - 2, virt, y0))
        }
        val dPrev = slope(i - 1, i, virt, y0)
        val dNext = slope(i, i + 1, virt, y0)
        if (dPrev * dNext <= 0f) return 0f
        val hPrev = px(i, virt) - px(i - 1, virt)
        val hNext = px(i + 1, virt) - px(i, virt)
        val w1 = 2f * hNext + hPrev
        val w2 = hNext + 2f * hPrev
        return (w1 + w2) / (w1 / dPrev + w2 / dNext)
    }

    fun at(x: Float, y0: Float = Float.NaN): Float {
        val virt = if (y0.isNaN()) 0 else 1
        val n = xs.size + virt
        if (x <= px(0, virt)) return py(0, virt, y0)
        if (x >= px(n - 1, virt)) return py(n - 1, virt, y0)
        var i = 0
        while (x > px(i + 1, virt)) i++
        val x0 = px(i, virt)
        val h = px(i + 1, virt) - x0
        val t = (x - x0) / h
        val t2 = t * t
        val t3 = t2 * t
        val ya = py(i, virt, y0)
        val yb = py(i + 1, virt, y0)
        val ma = tangent(i, n, virt, y0)
        val mb = tangent(i + 1, n, virt, y0)
        return (2f * t3 - 3f * t2 + 1f) * ya + (t3 - 2f * t2 + t) * h * ma +
            (-2f * t3 + 3f * t2) * yb + (t3 - t2) * h * mb
    }
}

internal fun curveOf(vararg points: Pair<Float, Float>): Curve =
    Curve(FloatArray(points.size) { points[it].first }, FloatArray(points.size) { points[it].second })

internal fun smoothStep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Draws [img] stretched into the exact float rectangle (no rounding to whole pixels, so nothing shimmers). */
private fun DrawScope.drawBitmapExact(img: ImageBitmap, left: Float, top: Float, w: Float, h: Float, alpha: Float) {
    if (alpha <= 0f || w < 1f || h < 1f || img.width <= 0 || img.height <= 0) return
    withTransform({
        translate(left, top)
        scale(w / img.width, h / img.height, pivot = Offset.Zero)
    }) {
        drawImage(img, alpha = alpha.coerceIn(0f, 1f), filterQuality = FilterQuality.Medium)
    }
}

/** Draws the tapped app's icon, clipped to its rounded square. */
private fun DrawScope.drawIconSquare(icon: ImageBitmap, cx: Float, cy: Float, side: Float, alpha: Float) {
    if (alpha <= 0f || side < 1f) return
    val il = cx - side / 2f
    val ti = cy - side / 2f
    val clip = Path().apply { addRoundRect(RoundRect(Rect(il, ti, il + side, ti + side), CornerRadius(side * 0.2237f))) }
    clipPath(clip) { drawBitmapExact(icon, il, ti, side, side, alpha) }
}

/** Dispatches to the chosen open style. [style] 0 is the Signature. */
fun DrawScope.drawAppOpen(
    style: Int,
    bounds: Rect,
    icon: ImageBitmap?,
    color: Color,
    progress: Float,
    origin: Offset = Offset.Zero,
) {
    if (AppMotion.openLookId(style) == 0) drawHoislySignature(bounds, icon, color, progress, origin, 0f)
    else drawFlagshipOpen(bounds, icon, color, progress, origin)
}

/** Dispatches to the chosen close style (see [AppMotion]). [island] is the Dynamic Island rect, in this draw area. */
fun DrawScope.drawAppClose(
    style: Int,
    bounds: Rect,
    icon: ImageBitmap?,
    color: Color,
    progress: Float,
    origin: Offset,
    turnDeg: Float,
    snapshot: ImageBitmap?,
    island: Rect,
) {
    when (style) {
        0 -> drawHoislySignature(bounds, icon, color, progress, origin, turnDeg)
        1 -> drawIslandSuck(icon, color, progress, island, turnDeg, snapshot)
        else -> drawFlagshipClose(bounds, icon, color, progress, origin, turnDeg, snapshot)
    }
}

private fun DrawScope.drawFlagshipOpen(
    bounds: Rect,
    icon: ImageBitmap?,
    color: Color,
    progress: Float,
    origin: Offset,
) {
    val sw = size.width
    val sh = size.height
    val w0 = bounds.width
    val h0 = bounds.height
    if (w0 <= 0f || h0 <= 0f) return
    val icx = bounds.center.x - origin.x
    val icy = bounds.center.y - origin.y
    val u = progress.coerceIn(0f, 1f)

    // One continuous, overshoot-free path from the real icon (u = 0) to the full screen (u = 1).
    val wF = AppMotion.OPEN_W.at(u, w0 / sw)
    val hF = AppMotion.OPEN_H.at(u, h0 / sh)
    val mv = AppMotion.OPEN_CX.at(u, 0f).coerceIn(0f, 1f)
    val tv = AppMotion.OPEN_TOP.at(u, 0f).coerceIn(0f, 1f)
    val w = (wF * sw).coerceIn(minOf(w0, sw), sw)
    val h = (hF * sh).coerceIn(minOf(h0, sh), sh)
    val cx = lerp(icx, sw / 2f, mv)
    // Grows away from the icon: top-anchored for icons in the upper half, bottom-anchored for the rest.
    val topAnchored = icy < sh / 2f
    val top = if (topAnchored) lerp(bounds.top - origin.y, 0f, tv) else lerp(bounds.bottom - origin.y, sh, tv) - h
    val left = cx - w / 2f
    val minSide = minOf(w, h)
    val full = smoothStep(((w / sw) - 0.5f) / 0.5f)
    val corner = lerp(minSide * 0.2237f, Motion.APP_WINDOW_CORNER_DP * density, full).coerceAtMost(minSide / 2f)

    val body = androidx.compose.ui.graphics.lerp(color, Color.Black, 0.85f)
    val cardAlpha = smoothStep(u / 0.10f)
    if (cardAlpha > 0f) {
        drawRoundRect(body.copy(alpha = cardAlpha), Offset(left, top), Size(w, h), CornerRadius(corner))
    }
    val iconAlpha = 1f - smoothStep(u / 0.18f)
    if (icon != null && iconAlpha > 0f) {
        val side = minOf(w0, h0) * (1f + 0.25f * smoothStep(u / 0.12f))
        drawIconSquare(icon, cx, top + h / 2f, side, iconAlpha)
    }
}

private fun DrawScope.drawFlagshipClose(
    bounds: Rect,
    icon: ImageBitmap?,
    color: Color,
    progress: Float,
    origin: Offset,
    turnDeg: Float,
    snapshot: ImageBitmap?,
) {
    val sw = size.width
    val sh = size.height
    val w0 = bounds.width
    val h0 = bounds.height
    if (w0 <= 0f || h0 <= 0f) return
    val icx = bounds.center.x - origin.x
    val icy = bounds.center.y - origin.y
    val tt = (1f - progress).coerceIn(0f, 1f)
    val share = AppMotion.CLOSE_WINDOW_SHARE
    val v = (tt / share).coerceIn(0f, 1f)
    val tail = ((tt - share) / (1f - share)).coerceIn(0f, 1f)
    val f = AppMotion.CLOSE_F.at(v).coerceIn(0f, 1f)

    // An app that was in landscape swings upright together with the shrink.
    val turnT = 1f - smoothStep(f)
    val turn = turnDeg * turnT
    val swap = abs(turnDeg) / 90f * turnT
    val fullW = lerp(sw, sh, swap)
    val fullH = lerp(sh, sw, swap)
    val fH = Math.pow(f.toDouble(), 0.9).toFloat()
    val w = lerp(fullW, w0, f)
    val h = lerp(fullH, h0, fH)
    val cx = lerp(sw / 2f, icx, f)
    val cy = lerp(sh / 2f, icy, f)

    val side = if (icx >= sw / 2f) 1f else -1f
    val reach = (abs(icx - sw / 2f) / (sw / 2f)).coerceIn(0f, 1f)
    val tiltK = if (tt < share) f else 1f - smoothStep(tail / 0.4f)
    val angle = side * AppMotion.TILT_DEG * (0.4f + 0.6f * reach) * tiltK

    val minSide = minOf(w, h)
    val corner = lerp(Motion.APP_WINDOW_CORNER_DP * density, minSide * 0.2237f, smoothStep(f)).coerceAtMost(minSide / 2f)
    val left = cx - w / 2f
    val top = cy - h / 2f
    val windowAlpha = 1f - smoothStep((v - 0.78f) / 0.22f)
    val iconAlpha = if (tt < share) smoothStep((v - 0.6f) / 0.4f) else 1f

    rotate(angle + turn, Offset(cx, cy)) {
        if (windowAlpha > 0f) {
            val shape = Path().apply { addRoundRect(RoundRect(Rect(left, top, left + w, top + h), CornerRadius(corner))) }
            clipPath(shape) {
                if (snapshot != null) {
                    drawBitmapExact(snapshot, left, top, w, h, windowAlpha)
                } else {
                    drawRect(androidx.compose.ui.graphics.lerp(color, Color.Black, 0.85f).copy(alpha = windowAlpha), Offset(left, top), Size(w, h))
                }
            }
        }
        if (icon != null && iconAlpha > 0f) {
            val settle = 1f + 0.10f * sin(PI * tail).toFloat() * (1f - tail)
            drawIconSquare(icon, cx, cy, minOf(minSide, w0 * 1.15f) * settle, iconAlpha)
        }
    }
}
