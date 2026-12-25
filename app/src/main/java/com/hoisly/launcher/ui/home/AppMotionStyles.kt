package com.hoisly.launcher.ui.home

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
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
    const val DEFAULT_STRETCH_PERCENT = 70
    const val MAX_STRETCH_PERCENT = 70

    /** "Melar" 0..0.7. Kept up to date by LauncherSettings. */
    @Volatile var stretch: Float = DEFAULT_STRETCH_PERCENT / 100f
    const val CLOSE_STYLE_MAX = 2

    /** 1 for the Flagship open style, 0 for Signature. */
    fun openLookId(style: Int): Int = if (style == 1) 1 else 0

    /** 1 for the Flagship close style (close style 2), 0 otherwise. */
    fun closeLookId(style: Int): Int = if (style == 2) 1 else 0

    /** Close style that flies into the Dynamic Island. */
    fun isIslandClose(style: Int): Boolean = style == 1

    /** Time (ms) at 1x (= the 80 % animation scale) for the spring below to be at rest. */
    const val FLAGSHIP_OPEN_MS = 600
    const val FLAGSHIP_CLOSE_MS = 600
    /** The home screen shrinks 5 % while the app is up (same as IosLaunchAnimator.applyHome). */
    private const val FLAGSHIP_HOME_SHRINK = 0f

    /** The window may overshoot full screen a little on opening (spring bounce), never below the icon. */
    internal const val FLAGSHIP_G_MIN = 0f
    internal const val FLAGSHIP_G_MAX = 1.12f

    /** IosLaunchAnimator spring: omega = 17 rad/s (stiffness 289). Opening bounces (zeta 0.78), closing is critically damped. */
    private const val FLAGSHIP_OMEGA = 16f
    private const val FLAGSHIP_OPEN_ZETA = 0.82f
    private const val FLAGSHIP_CLOSE_ZETA = 1f
    private const val FLAGSHIP_SETTLE_SEC = 0.6f

    fun openBaseMs(style: Int): Int = when (style) {
        1 -> FLAGSHIP_OPEN_MS
        else -> SignatureMotion.OPEN_MS
    }
    fun closeBaseMs(style: Int): Int = when (style) {
        0 -> SignatureMotion.CLOSE_MS
        1 -> SignatureMotion.CLOSE_ISLAND_MS
        else -> FLAGSHIP_CLOSE_MS
    }

    /** Real duration of the open / close animation: the style's base time scaled by the speed slider. */
    fun openMs(style: Int, speedPercent: Int): Int = SignatureMotion.durationMs(openBaseMs(style), speedPercent)
    fun closeMs(style: Int, speedPercent: Int): Int = SignatureMotion.durationMs(closeBaseMs(style), speedPercent)

    /** Home blur 0..1 while an app is up. */
    fun homeBlurFor(lookId: Int, closing: Boolean, progress: Float): Float = homeBlur(lookId, progress)

    /** Scale factor of Home behind the app (1 = normal). */
    fun homeScaleFor(lookId: Int, closing: Boolean, progress: Float): Float = 1f - homeShrink(lookId) * progress

    /** Opening: the exact step response of the user's SpringAnimation (zeta 0.78, a ~2 % overshoot past full screen). */
    val flagshipOpenEasing: Easing = SpringEasing(FLAGSHIP_OMEGA, FLAGSHIP_OPEN_ZETA, FLAGSHIP_SETTLE_SEC)

    /** Closing: critically damped, glides back into the icon without wobble. */
    val flagshipCloseEasing: Easing = SpringEasing(FLAGSHIP_OMEGA, FLAGSHIP_CLOSE_ZETA, FLAGSHIP_SETTLE_SEC)

    fun openEase(style: Int): Easing = when (openLookId(style)) {
        0 -> SignatureMotion.openEasing
        else -> flagshipOpenEasing
    }
    fun closeEase(style: Int): Easing = when (style) {
        0 -> SignatureMotion.closeEasing
        1 -> SignatureMotion.islandCloseEasing
        else -> flagshipCloseEasing
    }

    /** How much the home screen shrinks while an app is up (0 = not at all). */
    fun homeShrink(lookId: Int): Float = if (lookId == 1) FLAGSHIP_HOME_SHRINK else Motion.APP_HOME_SHRINK

    /** 0..1 blur of the home screen for the flagship look: linear in the window progress (12 dp * progress in the original). */
    fun homeBlur(lookId: Int, progress: Float): Float =
        0f

    // ---- Flagship helpers (pure functions of g, unit-tested) -------------------------------------------------

    /** Scrim over the home: black, 22 % at full screen (MorphWindowView.onDraw). */
    internal fun flagshipScrimAlpha(g: Float): Float = 0.6f * g.coerceIn(0f, 1f)

    /** The corner starts as a very round 0.28 x icon width and grows quickly to the screen corner (q^0.55). */
    internal fun flagshipCornerT(g: Float): Float = Math.pow(g.coerceIn(0f, 1f).toDouble(), 0.55).toFloat()

    /** The app picture (closing) fades in between g = 0.04 and 0.36. */
    internal fun flagshipPreviewAlpha(g: Float): Float = ((g - 0.04f) / 0.32f).coerceIn(0f, 1f)

    /** The icon (stretched to the window) fades out over the first 20 % of g. */
    internal fun flagshipIconAlpha(g: Float): Float = 1f - (g / 0.33f).coerceIn(0f, 1f)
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

/** Reused scratch objects. */
private object FlagshipScratch {
    val rect = RectF()
    val path = Path()
    val matrix = android.graphics.Matrix()
    private val shaders = object : LinkedHashMap<android.graphics.Bitmap, BitmapShader>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<android.graphics.Bitmap, BitmapShader>?) = size > 6
    }
    /** Satu shader per gambar: tidak ada objek baru di tiap frame. */
    fun shader(b: android.graphics.Bitmap): BitmapShader =
        shaders[b] ?: BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also { shaders[b] = it }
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
    k.paint.shader = k.shader(img.asAndroidBitmap()).apply { setLocalMatrix(null) }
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

/** Mengisi [shape] langsung dengan gambar (pengganti clip, lebih ringan untuk GPU). */
private fun DrawScope.fillShape(img: ImageBitmap, shape: Path, left: Float, top: Float, w: Float, h: Float, alpha: Float) {
    if (alpha <= 0f || img.width <= 0 || img.height <= 0) return
    val k = FlagshipScratch
    val shader = k.shader(img.asAndroidBitmap())
    k.matrix.setScale(w / img.width, h / img.height)
    k.matrix.postTranslate(left, top)
    shader.setLocalMatrix(k.matrix)
    k.paint.shader = shader
    k.paint.alpha = (alpha.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
    drawContext.canvas.nativeCanvas.drawPath(shape.asAndroidPath(), k.paint)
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
    else drawFlagship(bounds, icon, color, progress, origin, 0f, null, closing = false)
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
        else -> drawFlagship(bounds, icon, color, progress, origin, turnDeg, snapshot, closing = true)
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
    closing: Boolean,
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

    val scrim = AppMotion.flagshipScrimAlpha(q)
    if (scrim > 0f) drawRect(Color.Black.copy(alpha = scrim))

    val turnT = smoothStep(q)
    val turn = turnDeg * turnT
    val swap = abs(turnDeg) / 90f * turnT
    val fullW = lerp(sw, sh, swap)
    val fullH = lerp(sh, sw, swap)

    // Height and y lag a little behind width and x, so the card stretches like liquid.
    // Like the HTML's two springs: height trails width, both opening and closing.
    val lag = 1.0 + AppMotion.stretch * 1.6
    val gh = when {
        g >= 1f -> g
        closing -> 1f - Math.pow(1.0 - q, lag).toFloat()
        else -> Math.pow(q.toDouble(), lag).toFloat()
    }
    val w = lerp(w0, fullW, g).coerceAtLeast(1f)
    val h = lerp(h0, fullH, gh).coerceAtLeast(1f)
    val left = lerp(icx - w0 / 2f, (sw - fullW) / 2f, g)
    val top = lerp(icy - h0 / 2f, (sh - fullH) / 2f, gh)

    // Liquid shape: the edge that faces the icon is narrower, the sides bulge. Zero at both ends.
    val bend = kotlin.math.sin(Math.PI * q).toFloat()
    val inset = w * AppMotion.stretch * bend / 2f
    val topNarrow = icy < sh / 2f
    val t = if (topNarrow) inset else 0f
    val b = if (topNarrow) 0f else inset
    val r = (lerp(0.23f * w0, Motion.APP_WINDOW_CORNER_DP * density, q) + 0.1f * w * bend)
        .coerceAtMost(minOf(w - 2f * inset, h) / 2.4f)
    val x1 = left + w
    val y1 = top + h
    val bulge = (t + b) * 0.04f
    val shape = FlagshipScratch.path.apply {
        reset()
        moveTo(left + t + r, top)
        lineTo(x1 - t - r, top)
        quadraticTo(x1 - t, top, x1 - t * 0.8f, top + r)
        quadraticTo(x1 + bulge, top + h / 2f, x1 - b * 0.8f, y1 - r)
        quadraticTo(x1 - b, y1, x1 - b - r, y1)
        lineTo(left + b + r, y1)
        quadraticTo(left + b, y1, left + b * 0.8f, y1 - r)
        quadraticTo(left - bulge, top + h / 2f, left + t * 0.8f, top + r)
        quadraticTo(left + t, top, left + t + r, top)
        close()
    }

    rotate(turn, Offset(left + w / 2f, top + h / 2f)) {
        drawPath(shape, color)
        if (snapshot != null) fillShape(snapshot, shape, left, top, w, h, AppMotion.flagshipPreviewAlpha(q))
        // Splash logo in the middle of the card, visible for the whole load.
        if (icon != null) {
            val logoAlpha = (1f - AppMotion.flagshipIconAlpha(q)) *
                (if (snapshot != null) 1f - AppMotion.flagshipPreviewAlpha(q) else 1f)
            val side = w * 0.24f
            drawBitmapRounded(icon, left + (w - side) / 2f, top + h * 0.44f - side / 2f, side, side, side * 0.2237f, logoAlpha)
            fillShape(icon, shape, left, top, w, h, AppMotion.flagshipIconAlpha(q))
        }
    }
}
