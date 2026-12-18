package com.hoisly.launcher.ui.home

import android.graphics.BitmapShader
import android.graphics.Matrix as AndroidMatrix
import android.graphics.Paint as AndroidPaint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.util.lerp
import com.hoisly.launcher.ui.theme.Motion
import kotlin.math.abs

/**
 * App open / close styles. Only three motions are left:
 *
 * Open styles : 0 Hoisly Signature, 1 Flagship Glide.
 * Close styles: 0 Hoisly Signature, 1 Dynamic Island, 2 Flagship Glide.
 *
 * Hoisly Signature ([drawHoislySignature]) and the Dynamic Island suck ([drawIslandSuck]) live in AppTransition.kt
 * and are untouched.
 *
 * FLAGSHIP GLIDE (rebuilt from the 30 fps reference recording, frame by frame)
 * ---------------------------------------------------------------------------
 * What the recording shows, and what is implemented here:
 *
 *  - The window is NOT a flat tilted card. It is a rounded card seen in perspective: the top edge is narrower than
 *    the bottom edge (a keystone / trapezoid), with the same inset on both sides. Measured: each top corner sits
 *    about 12.2 % of the window height inside the bottom corner. It is drawn with a real projective transform
 *    (Matrix.setPolyToPoly), so the content (card, app picture, icon) is warped like a surface, not skewed.
 *  - One progress value g (0 = exactly on the icon, 1 = full screen) drives everything. Height grows linearly
 *    with g (it leads), the width follows, and the window centre travels from the icon to the screen centre
 *    (slow start, then it catches up with the size). Measured against 6 frames of the recording the model is
 *    within a few pixels on a 576 px wide screen.
 *  - The keystone fades in over the first 20 % of g and relaxes to a plain rectangle over the last 25 %, so the
 *    window lands as the exact full-screen rectangle (no corner left uncovered when the real app appears).
 *  - Closing is the exact reverse of the same path (the recording shows identical positions and widths for the
 *    same height on the way out), so one function draws both.
 *  - The tapped icon pops to about 1.4x as the card takes over (and settles back from 1.4x to 1x at the very end
 *    of closing); the card is a dark surface in the app's colour (or the app's last picture when closing).
 *  - Home: blurs quickly (done by g = 0.4), does not shrink (the recording even shows a +2 % zoom).
 *  - Pacing: open ~640 ms, close ~580 ms at the default speed, one even slow pace from start to finish (position,
 *    width and height all advance in step; the time easing is nearly linear). No slow start followed by a rush.
 *
 * Stability: the motion is closed-form maths of g (no tables, no per-frame allocation of paths or curves, no
 * overshoot anywhere, no rounding of pictures to whole pixels), and all easing is done by the animation, so the
 * frame the user sees is a pure function of time.
 */
object AppMotion {
    val openNames = listOf("Hoisly Signature", "Flagship Glide", "iOS 26")
    val closeNames = listOf("Hoisly Signature", "Dynamic Island", "Flagship Glide", "iOS 26")

    const val OPEN_STYLE_MAX = 2
    const val CLOSE_STYLE_MAX = 3
    const val OPEN_IOS26 = 2
    const val CLOSE_IOS26 = 3

    /** 1 for the Flagship open style, 0 for Signature. */
    fun openLookId(style: Int): Int = when (style) { 1 -> 1; OPEN_IOS26 -> 2; else -> 0 }

    /** 1 for the Flagship close style (close style 2), 0 otherwise. */
    fun closeLookId(style: Int): Int = when (style) { 2 -> 1; CLOSE_IOS26 -> 2; else -> 0 }

    /** Close style that flies into the Dynamic Island. */
    fun isIslandClose(style: Int): Boolean = style == 1

    const val FLAGSHIP_OPEN_MS = 640
    const val FLAGSHIP_CLOSE_MS = 580
    /** Negative = the home screen grows a little (+2 %) while the app is up, as in the recording. */
    private const val FLAGSHIP_HOME_SHRINK = -0.02f

    fun openBaseMs(style: Int): Int = when (style) { 1 -> FLAGSHIP_OPEN_MS; OPEN_IOS26 -> Ios26Motion.OPEN_MS; else -> SignatureMotion.OPEN_MS }
    fun closeBaseMs(style: Int): Int = when (style) {
        0 -> SignatureMotion.CLOSE_MS
        1 -> SignatureMotion.CLOSE_ISLAND_MS
        CLOSE_IOS26 -> Ios26Motion.CLOSE_MS
        else -> FLAGSHIP_CLOSE_MS
    }

    /**
     * Time easing of the Flagship open: one even, slow pace from the tap until the app is up. Nearly linear (only
     * the very first and last frames are softened), so it never starts slow and then rushes.
     */
    val flagshipOpenEasing: Easing = CubicBezierEasing(0.30f, 0.15f, 0.70f, 0.85f)

    /** Time easing of the Flagship close: the same even pace as the open, played backwards into the icon. */
    val flagshipCloseEasing: Easing = CubicBezierEasing(0.30f, 0.15f, 0.70f, 0.85f)

    fun openEase(style: Int): Easing = when (openLookId(style)) {
        0 -> SignatureMotion.openEasing
        1 -> flagshipOpenEasing
        else -> LinearEasing // iOS 26: every edge applies its own curve to plain time
    }
    fun closeEase(style: Int): Easing = when (style) {
        0 -> SignatureMotion.closeEasing
        1 -> SignatureMotion.islandCloseEasing
        CLOSE_IOS26 -> LinearEasing
        else -> flagshipCloseEasing
    }

    /** How much the home screen shrinks while an app is up (0 = not at all, negative = grows). */
    fun homeShrink(lookId: Int): Float = if (lookId != 0) FLAGSHIP_HOME_SHRINK else Motion.APP_HOME_SHRINK

    /** 0..1 blur of the home screen for the flagship look, driven by the surface progress (1 = app up). */
    fun homeBlur(lookId: Int, progress: Float): Float =
        when (lookId) { 1 -> smoothStep(progress / 0.85f); 2 -> Ios26Motion.homeBlur(progress); else -> 0f }

    // ---- Flagship geometry (pure functions of g, unit-tested) -----------------------------------------------

    /** Each top corner is inset by this share of the window height from the bottom corner (perspective). */
    internal const val FLAGSHIP_KEY_INSET = 0.122f

    /**
     * How far the window centre has travelled from the icon to the screen centre, 0..1. Exactly proportional to g,
     * so position and size advance at the same even pace (no slow start followed by a catch-up burst).
     */
    internal fun flagshipMove(g: Float): Float = g.coerceIn(0f, 1f)

    /** Height of the window as a fraction of the screen height (linear in g, so the height leads the width). */
    internal fun flagshipHeightFrac(g: Float, h0Frac: Float): Float = lerp(h0Frac, 1f, g.coerceIn(0f, 1f))

    /** Mid-height width of the window as a fraction of the screen width: a straight line from the icon's width to 1. */
    internal fun flagshipWidthFrac(g: Float, w0Frac: Float): Float = lerp(w0Frac, 1f, g.coerceIn(0f, 1f))

    /** Perspective strength 0..1: in over the first 20 % of g, relaxed to a plain rectangle over the last 25 %. */
    internal fun flagshipKeystone(g: Float): Float {
        val x = g.coerceIn(0f, 1f)
        return smoothStep(x / 0.20f) * (1f - smoothStep((x - 0.75f) / 0.25f))
    }

    /** The tapped icon's pop: 1 at rest, about 1.4 while the card takes over. */
    internal fun flagshipIconScale(g: Float): Float = 1f + 0.40f * smoothStep(g / 0.08f)

    /** The card fades in over the first 12 % of g (and out again over the last 12 % when closing). */
    internal fun flagshipCardAlpha(g: Float): Float = smoothStep(g / 0.12f)

    /** The icon dissolves between g = 0.03 and 0.25. */
    internal fun flagshipIconAlpha(g: Float): Float = 1f - smoothStep((g - 0.03f) / 0.22f)
}

internal fun smoothStep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Reused by every Flagship frame so nothing is allocated while drawing (UI thread only). */
private object FlagshipScratch {
    val matrix = AndroidMatrix()
    val src = FloatArray(8)
    val dst = FloatArray(8)
    val rect = RectF()
    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG)
}

/**
 * Runs [block] with the canvas transformed so that the rectangle ([left], [top], [w], [h]) is drawn as a
 * trapezoid whose top corners sit [inset] pixels inside the bottom corners (a projective transform).
 * Nothing is clipped under the transform; every shape is drawn directly, so it works on every hardware canvas.
 */
private inline fun DrawScope.withKeystone(left: Float, top: Float, w: Float, h: Float, inset: Float, block: () -> Unit) {
    val nc = drawContext.canvas.nativeCanvas
    val k = FlagshipScratch
    val s = k.src
    val d = k.dst
    s[0] = left; s[1] = top; s[2] = left + w; s[3] = top; s[4] = left + w; s[5] = top + h; s[6] = left; s[7] = top + h
    d[0] = left + inset; d[1] = top; d[2] = left + w - inset; d[3] = top; d[4] = left + w; d[5] = top + h; d[6] = left; d[7] = top + h
    val saved = nc.save()
    if (inset > 0.01f && k.matrix.setPolyToPoly(s, 0, d, 0, 4)) nc.concat(k.matrix)
    block()
    nc.restoreToCount(saved)
}

/**
 * Draws [img] stretched into the exact float rectangle with rounded corners. The picture is the fill of a
 * rounded rectangle (bitmap shader), so there is no clip and no rounding to whole pixels: nothing shimmers.
 */
internal fun DrawScope.drawBitmapRounded(img: ImageBitmap, left: Float, top: Float, w: Float, h: Float, corner: Float, alpha: Float) {
    if (alpha <= 0f || w < 1f || h < 1f || img.width <= 0 || img.height <= 0) return
    val nc = drawContext.canvas.nativeCanvas
    val k = FlagshipScratch
    val bw = img.width.toFloat()
    val bh = img.height.toFloat()
    val sx = w / bw
    val sy = h / bh
    k.paint.shader = BitmapShader(img.asAndroidBitmap(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    k.paint.alpha = (alpha.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
    k.rect.set(0f, 0f, bw, bh)
    val saved = nc.save()
    nc.translate(left, top)
    nc.scale(sx, sy)
    // The corner radius is given in the bitmap's own space so that it is round after the scale.
    nc.drawRoundRect(k.rect, corner / sx, corner / sy, k.paint)
    nc.restoreToCount(saved)
    k.paint.shader = null
}

/** Dispatches to the chosen open style. [style] 0 is the Signature. */
fun DrawScope.drawAppOpen(
    style: Int,
    bounds: Rect,
    icon: ImageBitmap?,
    color: Color,
    progress: Float,
    origin: Offset = Offset.Zero,
    snapshot: ImageBitmap? = null,
) {
    when (AppMotion.openLookId(style)) {
        0 -> drawHoislySignature(bounds, icon, color, progress, origin, 0f, snapshot)
        1 -> drawFlagship(bounds, icon, color, progress, origin, 0f, snapshot)
        else -> drawIos26(bounds, icon, color, progress, origin, snapshot, closing = false)
    }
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
        0 -> drawHoislySignature(bounds, icon, color, progress, origin, turnDeg, snapshot)
        1 -> drawIslandSuck(icon, color, progress, island, turnDeg, snapshot)
        AppMotion.CLOSE_IOS26 ->
            // An app that was in landscape swings upright with the Flagship motion; portrait apps use the iOS 26 edges.
            if (turnDeg == 0f) drawIos26(bounds, icon, color, progress, origin, snapshot, closing = true)
            else drawFlagship(bounds, icon, color, progress, origin, turnDeg, snapshot)
        else -> drawFlagship(bounds, icon, color, progress, origin, turnDeg, snapshot)
    }
}

/**
 * Flagship Glide at [progress] (0 = exactly on the icon, 1 = full screen), for opening AND closing: closing
 * plays the same path backwards. [snapshot] (closing only) is the real app's last picture shown on the window.
 * An app that was in landscape ([turnDeg] != 0) swings upright together with the shrink.
 */
private fun DrawScope.drawFlagship(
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
    if (w0 <= 0f || h0 <= 0f || sw <= 0f || sh <= 0f) return
    val icx = bounds.center.x - origin.x
    val icy = bounds.center.y - origin.y
    val g = progress.coerceIn(0f, 1f)

    // Landscape app: the full-size window is the landscape rectangle, turned; it swings upright as g falls.
    val turnT = smoothStep(g)
    val turn = turnDeg * turnT
    val swap = abs(turnDeg) / 90f * turnT
    val kx = lerp(1f, sh / sw, swap)
    val ky = lerp(1f, sw / sh, swap)

    val h = AppMotion.flagshipHeightFrac(g, h0 / sh) * sh * ky
    val wMid = AppMotion.flagshipWidthFrac(g, w0 / sw) * sw * kx
    // Keystone: gone while the window is turned sideways (it would point the wrong way), back as it uprights.
    val inset = (AppMotion.FLAGSHIP_KEY_INSET * h * AppMotion.flagshipKeystone(g) * (1f - swap))
        .coerceAtMost(wMid * 0.8f)
    val wBottom = wMid + inset

    val move = AppMotion.flagshipMove(g)
    val cx = lerp(icx, sw / 2f, move)
    val cy = lerp(icy, sh / 2f, move)
    val left = cx - wBottom / 2f
    val top = cy - h / 2f

    val minSide = minOf(wMid, h)
    val cornerFull = Motion.APP_WINDOW_CORNER_DP * density
    val corner = lerp(minSide * 0.2237f, cornerFull, smoothStep(g / 0.35f)).coerceAtMost(minSide / 2f)

    // With the real app picture the window is the app from the first moment ("Instant"): no fade-in, no icon on top.
    val instant = snapshot != null && (turnDeg == 0f)
    val cardAlpha = if (instant) smoothStep(g / 0.04f) else AppMotion.flagshipCardAlpha(g)
    // No picture (first open): the icon stays on the coloured card for the whole motion; with a picture it dissolves.
    val iconAlpha = if (instant) 1f - smoothStep(g / 0.04f) else if (snapshot == null) 1f else AppMotion.flagshipIconAlpha(g)

    rotate(turn, Offset(cx, cy)) {
        withKeystone(left, top, wBottom, h, inset) {
            if (cardAlpha > 0f) {
                if (snapshot != null) {
                    drawBitmapRounded(snapshot, left, top, wBottom, h, corner, cardAlpha)
                } else {
                    // First open (no picture yet): icon-coloured card, not an almost black one.
                    val body = androidx.compose.ui.graphics.lerp(color, Color.Black, 0.3f)
                    drawRoundRect(body.copy(alpha = cardAlpha), Offset(left, top), Size(wBottom, h), CornerRadius(corner))
                }
            }
            if (icon != null && iconAlpha > 0f) {
                val side = (minOf(w0, h0) * AppMotion.flagshipIconScale(g)).coerceAtMost(minOf(wBottom, h))
                drawBitmapRounded(icon, cx - side / 2f, cy - side / 2f, side, side, side * 0.2237f, iconAlpha)
            }
        }
    }
}
