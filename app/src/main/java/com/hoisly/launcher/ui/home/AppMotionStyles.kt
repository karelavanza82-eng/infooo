package com.hoisly.launcher.ui.home

import android.graphics.BitmapShader
import android.graphics.Paint as AndroidPaint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.animation.core.Easing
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
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * App open / close styles. Only three motions are left:
 *
 * Open styles : 0 Hoisly Signature, 1 Flagship Glide.
 * Close styles: 0 Hoisly Signature, 1 Dynamic Island, 2 Flagship Glide.
 *
 * Hoisly Signature ([drawHoislySignature]) and the Dynamic Island suck ([drawIslandSuck]) live in AppTransition.kt
 * and are untouched.
 *
 * FLAGSHIP GLIDE (rebuilt from the interactive preview, 1001340387.mp4)
 * ---------------------------------------------------------------------
 * The icon itself grows into the app window and shrinks back into the icon again:
 *
 *  - One progress value g (0 = exactly on the icon, 1 = full screen) drives everything. Position, width, height
 *    and corner radius are straight lines of g (icon -> screen), so the window is always a plain rounded
 *    rectangle: no tilt, no perspective, nothing that can look warped or "strained".
 *  - The smoothness comes from the TIME easing: a critically damped spring ([SpringEasing]). It leaves the
 *    icon quickly, glides, and settles softly on the screen edges (the same feel as the preview). Opening and
 *    closing use the same curve, closing is simply g running back to 0.
 *  - OPENING shows only the animation and the app's logo: an icon-coloured card with the logo in the middle. The
 *    app's saved picture is NOT used when opening, and the app is started only after the card is full
 *    ([AppTransition] -> appSurfaceNearFull), so the animation is never competing with the app's start. The logo
 *    card stays up while the app loads and the overlay fade at the end hands over to the real app.
 *  - CLOSING keeps showing the real app picture (if there is one) shrinking back into the icon.
 *  - The card starts translucent (the blurred home shows through) and becomes solid by about half way.
 *  - Home (the screen behind): blurs and shrinks like in the other Hoisly animations, both following g.
 *
 * Stability: closed-form maths of g, no per-frame allocation of paths or curves, no rounding of pictures to whole
 * pixels. The frame the user sees is a pure function of time.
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

    const val FLAGSHIP_OPEN_MS = 520
    const val FLAGSHIP_CLOSE_MS = 460
    /** The home screen shrinks while the app is up, exactly as much as in the other Hoisly animations. */
    private val FLAGSHIP_HOME_SHRINK = Motion.APP_HOME_SHRINK

    /** The curve never leaves 0..1, the drawing clamps to exactly that. */
    internal const val FLAGSHIP_G_MIN = 0f
    internal const val FLAGSHIP_G_MAX = 1f

    fun openBaseMs(style: Int): Int = if (style == 1) FLAGSHIP_OPEN_MS else SignatureMotion.OPEN_MS
    fun closeBaseMs(style: Int): Int = when (style) {
        0 -> SignatureMotion.CLOSE_MS
        1 -> SignatureMotion.CLOSE_ISLAND_MS
        else -> FLAGSHIP_CLOSE_MS
    }

    /**
     * Time easing of the Flagship open: a critically damped spring, settled after [FLAGSHIP_OPEN_MS].
     * Fast out of the icon, soft landing, never past full screen (no overshoot, so nothing wobbles).
     */
    val flagshipOpenEasing: Easing = SpringEasing(omega = 12.5f, settleSec = 0.52f)

    /** Time easing of the Flagship close: the same spring, played into the icon. */
    val flagshipCloseEasing: Easing = SpringEasing(omega = 12.5f, settleSec = 0.52f)

    fun openEase(style: Int): Easing = if (openLookId(style) == 0) SignatureMotion.openEasing else flagshipOpenEasing
    fun closeEase(style: Int): Easing = when (style) {
        0 -> SignatureMotion.closeEasing
        1 -> SignatureMotion.islandCloseEasing
        else -> flagshipCloseEasing
    }

    /** How much the home screen shrinks while an app is up (0 = not at all). */
    fun homeShrink(lookId: Int): Float = if (lookId == 1) FLAGSHIP_HOME_SHRINK else Motion.APP_HOME_SHRINK

    /**
     * 0..1 blur of the home screen for the flagship look, following the surface progress (1 = app up).
     * Fully blurred by 65 % of the motion, so the screen behind the window visibly moves from the first frames.
     */
    fun homeBlur(lookId: Int, progress: Float): Float =
        if (lookId == 1) smoothStep(progress / 0.65f) else 0f

    // ---- Flagship helpers (pure functions of g, unit-tested) -------------------------------------------------

    /**
     * Opacity of the card: it appears over the first 12 % of g and stays a little see-through (the blurred home
     * shows through) until about half way, then it is solid.
     */
    internal fun flagshipCardAlpha(g: Float): Float =
        smoothStep(g / 0.12f) * (0.62f + 0.38f * smoothStep(g / 0.5f))

    /** The logo grows from the icon's own size to 1.45x while the card takes over. */
    internal fun flagshipLogoScale(g: Float): Float = 1f + 0.45f * smoothStep(g / 0.45f)

    /** Closing with a picture of an app that was in landscape: the icon dissolves between g = 0.03 and 0.25. */
    internal fun flagshipIconAlpha(g: Float): Float = 1f - smoothStep((g - 0.03f) / 0.22f)
}

/**
 * Step response of a critically damped spring (rest 0 -> target 1) used as a time easing. It starts with zero
 * speed, is quick early, and glides into the end WITHOUT EVER passing 1 (no overshoot, no wobble, never goes back):
 * the curve is strictly rising, so everything driven by it (window, home blur, home shrink) moves one way only.
 * [settleSec] is the time at which the spring is practically at rest; the tiny leftover is blended away so the
 * value is exactly 1 at fraction 1.
 */
internal class SpringEasing(private val omega: Float, private val settleSec: Float) : Easing {
    private val endValue = response(settleSec)

    private fun response(t: Float): Float {
        val x = omega * t
        return 1f - exp(-x) * (1f + x)
    }

    override fun transform(fraction: Float): Float {
        val f = fraction.coerceIn(0f, 1f)
        // The blended leftover is below 1.5 % and rises with f, so the curve stays strictly rising and ends on 1.
        return (response(f * settleSec) + (1f - endValue) * f * f * f).coerceIn(0f, 1f)
    }
}

internal fun smoothStep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Reused by every picture drawn here so nothing is allocated while drawing (UI thread only). */
private object FlagshipScratch {
    val rect = RectF()
    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG)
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
    if (AppMotion.openLookId(style) == 0) drawHoislySignature(bounds, icon, color, progress, origin, 0f, snapshot)
    // Flagship opens with the animation and the logo only: the app's saved picture is not used.
    else drawFlagship(bounds, icon, color, progress, origin, 0f, null)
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
    val g = progress.coerceIn(AppMotion.FLAGSHIP_G_MIN, AppMotion.FLAGSHIP_G_MAX)
    val gc = g.coerceIn(0f, 1f)

    // Landscape app: the full-size window is the landscape rectangle, turned; it swings upright as g falls.
    val turnT = smoothStep(gc)
    val turn = turnDeg * turnT
    val swap = abs(turnDeg) / 90f * turnT
    val fullW = lerp(sw, sh, swap)
    val fullH = lerp(sh, sw, swap)

    // Straight lines from the icon to the screen: the window is the icon, growing.
    val w = lerp(w0, fullW, g).coerceAtLeast(1f)
    val h = lerp(h0, fullH, g).coerceAtLeast(1f)
    val cx = lerp(icx, sw / 2f, g)
    val cy = lerp(icy, sh / 2f, g)
    val left = cx - w / 2f
    val top = cy - h / 2f

    val minSide = minOf(w, h)
    val cornerFull = Motion.APP_WINDOW_CORNER_DP * density
    val corner = lerp(minOf(w0, h0) * 0.2237f, cornerFull, gc).coerceAtMost(minSide / 2f)

    // Closing with the real app picture ("instant"): the window is the app from the first moment, no icon on top.
    val instant = snapshot != null && (turnDeg == 0f)
    val cardAlpha = if (instant) smoothStep(g / 0.04f) else AppMotion.flagshipCardAlpha(g)
    // No picture (every opening): the logo stays on the card for the whole motion, also at full screen while the
    // app loads. With a picture of a landscape app the icon dissolves.
    val iconAlpha = if (instant) 1f - smoothStep(g / 0.04f) else if (snapshot == null) 1f else AppMotion.flagshipIconAlpha(g)

    rotate(turn, Offset(cx, cy)) {
        if (cardAlpha > 0f) {
            if (snapshot != null) {
                drawBitmapRounded(snapshot, left, top, w, h, corner, cardAlpha)
            } else {
                // Icon-coloured card (the colour is already the icon's average), solid once the window is half open.
                drawRoundRect(color.copy(alpha = cardAlpha), Offset(left, top), Size(w, h), CornerRadius(corner))
            }
        }
        if (icon != null && iconAlpha > 0f) {
            val side = (minOf(w0, h0) * AppMotion.flagshipLogoScale(gc)).coerceAtMost(minSide)
            drawBitmapRounded(icon, cx - side / 2f, cy - side / 2f, side, side, side * 0.2237f, iconAlpha)
        }
    }
}
