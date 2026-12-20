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
    val openNames = listOf("Hoisly Signature", "Flagship Glide", "Hoisly Elastic")
    val closeNames = listOf("Hoisly Signature", "Dynamic Island", "Flagship Glide", "Hoisly Elastic")

    const val OPEN_STYLE_MAX = 2
    const val CLOSE_STYLE_MAX = 3

    /** 1 for the Flagship open style, 0 for Signature. */
    fun openLookId(style: Int): Int = when (style) { 1 -> 1; 2 -> 2; else -> 0 }

    /** 1 for the Flagship close style (close style 2), 0 otherwise. */
    fun closeLookId(style: Int): Int = when (style) { 2 -> 1; 3 -> 2; else -> 0 }

    /** Close style that flies into the Dynamic Island. */
    fun isIslandClose(style: Int): Boolean = style == 1

    /** Time (ms) at 1x (= the 80 % animation scale) for the spring below to be at rest. */
    const val FLAGSHIP_OPEN_MS = 600
    const val FLAGSHIP_CLOSE_MS = 600
    /** The home screen shrinks 5 % while the app is up (same as IosLaunchAnimator.applyHome). */
    private const val FLAGSHIP_HOME_SHRINK = 0.05f

    /** The window may overshoot full screen a little on opening (spring bounce), never below the icon. */
    internal const val FLAGSHIP_G_MIN = 0f
    internal const val FLAGSHIP_G_MAX = 1.12f

    /** IosLaunchAnimator spring: omega = 17 rad/s (stiffness 289). Opening bounces (zeta 0.78), closing is critically damped. */
    private const val FLAGSHIP_OMEGA = 17f
    private const val FLAGSHIP_OPEN_ZETA = 0.78f
    private const val FLAGSHIP_CLOSE_ZETA = 1f
    private const val FLAGSHIP_SETTLE_SEC = 0.6f

    fun openBaseMs(style: Int): Int = when (style) {
        1 -> FLAGSHIP_OPEN_MS
        2 -> ElasticMotion.totalMs(true)
        else -> SignatureMotion.OPEN_MS
    }
    fun closeBaseMs(style: Int): Int = when (style) {
        0 -> SignatureMotion.CLOSE_MS
        1 -> SignatureMotion.CLOSE_ISLAND_MS
        3 -> ElasticMotion.totalMs(false)
        else -> FLAGSHIP_CLOSE_MS
    }

    /** True for Hoisly Elastic: its length comes from its own curves, not from the speed slider. */
    fun isElasticOpen(style: Int): Boolean = style == 2
    fun isElasticClose(style: Int): Boolean = style == 3

    /** Real duration of the open animation: Elastic uses its curves (per-target speed), the others the speed slider. */
    fun openMs(style: Int, speedPercent: Int): Int =
        if (style == 2) ElasticMotion.totalMs(true) else SignatureMotion.durationMs(openBaseMs(style), speedPercent)
    fun closeMs(style: Int, speedPercent: Int): Int =
        if (style == 3) ElasticMotion.totalMs(false) else SignatureMotion.durationMs(closeBaseMs(style), speedPercent)

    /** Home blur 0..1 while an app is up. [closing] picks the Elastic curve set. */
    fun homeBlurFor(lookId: Int, closing: Boolean, progress: Float): Float =
        if (lookId == 2) ElasticMotion.frame(!closing, progress).homeBlur.coerceIn(0f, 1f) else homeBlur(lookId, progress)

    /** Scale factor of Home behind the app (1 = normal). */
    fun homeScaleFor(lookId: Int, closing: Boolean, progress: Float): Float =
        if (lookId == 2) (1f - ElasticMotion.frame(!closing, progress).homeScale).coerceIn(0.5f, 1.2f)
        else 1f - homeShrink(lookId) * progress

    /** Opening: the exact step response of the user's SpringAnimation (zeta 0.78, a ~2 % overshoot past full screen). */
    val flagshipOpenEasing: Easing = SpringEasing(FLAGSHIP_OMEGA, FLAGSHIP_OPEN_ZETA, FLAGSHIP_SETTLE_SEC)

    /** Closing: critically damped, glides back into the icon without wobble. */
    val flagshipCloseEasing: Easing = SpringEasing(FLAGSHIP_OMEGA, FLAGSHIP_CLOSE_ZETA, FLAGSHIP_SETTLE_SEC)

    fun openEase(style: Int): Easing = when (openLookId(style)) {
        0 -> SignatureMotion.openEasing
        2 -> androidx.compose.animation.core.LinearEasing
        else -> flagshipOpenEasing
    }
    fun closeEase(style: Int): Easing = when (style) {
        0 -> SignatureMotion.closeEasing
        1 -> SignatureMotion.islandCloseEasing
        3 -> androidx.compose.animation.core.LinearEasing
        else -> flagshipCloseEasing
    }

    /** How much the home screen shrinks while an app is up (0 = not at all). */
    fun homeShrink(lookId: Int): Float = if (lookId == 1) FLAGSHIP_HOME_SHRINK else Motion.APP_HOME_SHRINK

    /** 0..1 blur of the home screen for the flagship look: linear in the window progress (12 dp * progress in the original). */
    fun homeBlur(lookId: Int, progress: Float): Float =
        if (lookId == 1) progress.coerceIn(0f, 1f) else 0f

    // ---- Flagship helpers (pure functions of g, unit-tested) -------------------------------------------------

    /** Scrim over the home: black, 22 % at full screen (MorphWindowView.onDraw). */
    internal fun flagshipScrimAlpha(g: Float): Float = 0.22f * g.coerceIn(0f, 1f)

    /** The corner starts as a very round 0.28 x icon width and grows quickly to the screen corner (q^0.55). */
    internal fun flagshipCornerT(g: Float): Float = Math.pow(g.coerceIn(0f, 1f).toDouble(), 0.55).toFloat()

    /** The app picture (closing) fades in between g = 0.04 and 0.36. */
    internal fun flagshipPreviewAlpha(g: Float): Float = ((g - 0.04f) / 0.32f).coerceIn(0f, 1f)

    /** The icon (stretched to the window) fades out over the first 20 % of g. */
    internal fun flagshipIconAlpha(g: Float): Float = 1f - (g / 0.2f).coerceIn(0f, 1f)
}

/**
 * Step response of a damped spring (rest 0 -> target 1) used as a time easing; the same curve as Android's
 * SpringAnimation with stiffness = omega^2 and damping ratio [zeta]. With zeta < 1 it overshoots 1 a little and
 * comes back (the bounce); with zeta = 1 it never passes 1. [settleSec] is the time at which the spring is at rest;
 * the tiny leftover is blended away so the value is exactly 1 at fraction 1.
 */
internal class SpringEasing(private val omega: Float, private val zeta: Float, private val settleSec: Float) : Easing {
    private val endValue = response(settleSec)

    private fun response(t: Float): Float {
        if (zeta >= 1f) {
            val x = omega * t
            return 1f - exp(-x) * (1f + x)
        }
        val wd = omega * sqrt(1f - zeta * zeta)
        val k = zeta * omega
        return 1f - exp(-k * t) * (cos(wd * t) + (k / wd) * sin(wd * t))
    }

    override fun transform(fraction: Float): Float {
        val f = fraction.coerceIn(0f, 1f)
        return response(f * settleSec) + (1f - endValue) * f * f * f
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
    if (style == 2) drawElastic(true, bounds, icon, color, progress, origin, 0f, snapshot)
    else if (AppMotion.openLookId(style) == 0) drawHoislySignature(bounds, icon, color, progress, origin, 0f, snapshot)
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
        3 -> drawElastic(false, bounds, icon, color, progress, origin, turnDeg, snapshot)
        else -> drawFlagship(bounds, icon, color, progress, origin, turnDeg, snapshot)
    }
}

/**
 * Flagship Glide at [progress] (0 = exactly on the icon, 1 = full screen; opening may overshoot a little), for opening AND
 * closing. Port of IosLaunchAnimator's MorphWindowView: a dark scrim, then a window that is the icon rectangle
 * stretched linearly to the full screen, with the icon (stretched with it) fading out in the first 20 % and, when
 * closing, the real app picture ([snapshot]) fading in. An app that was in landscape ([turnDeg] != 0) swings upright.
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
    val q = g.coerceIn(0f, 1f)

    // Scrim: the home gets a little darker (0.22 at full screen).
    val scrim = AppMotion.flagshipScrimAlpha(q)
    if (scrim > 0f) drawRect(Color.Black.copy(alpha = scrim))

    val turnT = smoothStep(q)
    val turn = turnDeg * turnT
    val swap = abs(turnDeg) / 90f * turnT
    val fullW = lerp(sw, sh, swap)
    val fullH = lerp(sh, sw, swap)

    // Straight lines from the icon to the screen (g is NOT clamped to 1 here: that is the bounce).
    val w = lerp(w0, fullW, g).coerceAtLeast(1f)
    val h = lerp(h0, fullH, g).coerceAtLeast(1f)
    val cx = lerp(icx, sw / 2f, g)
    val cy = lerp(icy, sh / 2f, g)
    val left = cx - w / 2f
    val top = cy - h / 2f

    val cornerFull = Motion.APP_WINDOW_CORNER_DP * density
    val corner = lerp(0.28f * w0, cornerFull, AppMotion.flagshipCornerT(q)).coerceAtMost(minOf(w, h) / 2f)

    rotate(turn, Offset(cx, cy)) {
        drawRoundRect(color, Offset(left, top), Size(w, h), CornerRadius(corner))
        if (snapshot != null) {
            val a = AppMotion.flagshipPreviewAlpha(q)
            if (a > 0f) drawBitmapRounded(snapshot, left, top, w, h, corner, a)
        }
        if (icon != null) {
            val a = AppMotion.flagshipIconAlpha(q)
            // The icon is stretched over the whole window, like MorphWindowView does, and dissolves quickly.
            if (a > 0f) drawBitmapRounded(icon, left, top, w, h, corner, a)
        }
    }
}
