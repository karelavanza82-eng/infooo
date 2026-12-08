package com.hoisly.launcher.ui.home

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp
import com.hoisly.launcher.ui.theme.Motion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Extra app open / close styles, mixable: any open style can be paired with any close style.
 *
 * Open styles : 0 Hoisly Signature, 1 Flagship Glide, 2 Glass Zoom, 3 Spring Pop, 4 Cinematic.
 * Close styles: 0 Hoisly Signature, 1 Dynamic Island, 2 Flagship Glide, 3 Glass Zoom, 4 Spring Pop,
 *               5 Cinematic, 6 Island Liquid, 7 Island Bloom.
 *
 * "Flagship Glide" is measured frame by frame from the reference recording (window grows out of the icon,
 * height leading width, home blurred; closing shrinks toward the icon while leaning into the direction of travel).
 * The other three are variations of the same family.
 */
object AppMotion {
    val openNames = listOf("Hoisly Signature", "Flagship Glide", "Glass Zoom", "Spring Pop", "Cinematic")
    val closeNames = listOf(
        "Hoisly Signature", "Dynamic Island", "Flagship Glide", "Glass Zoom", "Spring Pop", "Cinematic",
        "Island Liquid", "Island Bloom",
    )

    /** 1..4 for the flagship open styles, 0 for Signature. */
    fun openLookId(style: Int): Int = if (style in 1..4) style else 0

    /** 1..4 for the flagship close styles (close style 2..5), 0 otherwise. */
    fun closeLookId(style: Int): Int = if (style in 2..5) style - 1 else 0

    /** Close styles that fly into the Dynamic Island. */
    fun isIslandClose(style: Int): Boolean = style == 1 || style >= 6

    internal fun look(id: Int): Look = LOOKS[id.coerceIn(1, 4) - 1]

    fun openBaseMs(style: Int): Int = if (style in 1..4) look(style).openMs else SignatureMotion.OPEN_MS
    fun closeBaseMs(style: Int): Int = when (style) {
        0 -> SignatureMotion.CLOSE_MS
        1 -> SignatureMotion.CLOSE_ISLAND_MS
        in 2..5 -> look(style - 1).closeMs
        6 -> LIQUID_MS
        else -> BLOOM_MS
    }

    /** Fraction of the island timeline after which the card has arrived (the island should widen a little before). */
    fun islandArrival(style: Int): Float = if (style == 7) 0.70f else 0.80f

    /** How much the home screen shrinks while an app is up (0 = not at all). */
    fun homeShrink(lookId: Int): Float = if (lookId in 1..4) look(lookId).homeShrink else Motion.APP_HOME_SHRINK

    /** 0..1 blur of the home screen for the flagship looks, driven by the surface progress (1 = app up). */
    fun homeBlur(lookId: Int, progress: Float): Float =
        if (lookId in 1..4) (look(lookId).blur * smoothStep(progress / 0.85f)).coerceIn(0f, 1f) else 0f

    const val LIQUID_MS = 840
    const val BLOOM_MS = 860

    private val LOOKS = listOf(
        // 1 Flagship Glide: the reference, as measured.
        Look(openMs = 560, closeMs = 780, homeShrink = 0.075f, blur = 1f, tiltDeg = 9.5f, rim = false, scrim = 0f,
            openWarp = { it }, closeWarp = { it }, overshoot = 0f),
        // 2 Glass Zoom: softer ease-out, no tilt, glass rim and sheen.
        Look(openMs = 620, closeMs = 800, homeShrink = 0.10f, blur = 1f, tiltDeg = 0f, rim = true, scrim = 0f,
            openWarp = { 0.55f * it * (2f - it) + 0.45f * it }, closeWarp = { 0.6f * it + 0.4f * smoothStep(it) }, overshoot = 0f),
        // 3 Spring Pop: the window overshoots the screen a little and settles; bigger tilt on closing.
        Look(openMs = 640, closeMs = 740, homeShrink = 0.085f, blur = 1f, tiltDeg = 13f, rim = false, scrim = 0f,
            openWarp = { u -> if (u <= 0f) 0f else 1f - exp(-8.0 * u).toFloat() * cos(7.0 * u).toFloat() },
            closeWarp = { 0.5f * it + 0.5f * smoothStep(it) }, overshoot = 0.55f),
        // 4 Cinematic: slower, deeper home zoom-out, darker backdrop.
        Look(openMs = 780, closeMs = 940, homeShrink = 0.13f, blur = 1f, tiltDeg = 5f, rim = false, scrim = 0.30f,
            openWarp = { it * it * (3f - 2f * it) * 0.7f + it * 0.3f }, closeWarp = { smoothStep(it) }, overshoot = 0f),
    )

    // ---- measured tables -------------------------------------------------------------------------------------
    // Open, u = 0 at the first window frame, 1 = full screen. Values are fractions of the screen.
    internal val OPEN_W = curveOf(0.135f to 0.46f, 0.19f to 0.58f, 0.385f to 0.82f, 0.46f to 0.87f, 0.52f to 0.91f, 0.58f to 0.94f, 0.71f to 0.96f, 0.85f to 0.98f, 1f to 1f)
    internal val OPEN_H = curveOf(0.135f to 0.38f, 0.19f to 0.52f, 0.385f to 0.70f, 0.46f to 0.80f, 0.52f to 0.90f, 0.60f to 0.97f, 0.72f to 1f, 1f to 1f)
    internal val OPEN_CX = curveOf(0.135f to 0.42f, 0.19f to 0.50f, 0.385f to 0.84f, 0.52f to 1f, 1f to 1f)
    internal val OPEN_TOP = curveOf(0.135f to 0f, 0.385f to 0.35f, 0.52f to 0.70f, 0.72f to 1f, 1f to 1f)

    // Close, v = 0 at full screen, 1 = icon size: one progress value moves, sizes and tilts everything.
    internal val CLOSE_F = curveOf(0f to 0f, 0.09f to 0.03f, 0.21f to 0.14f, 0.30f to 0.27f, 0.39f to 0.42f, 0.51f to 0.54f, 0.61f to 0.64f, 0.70f to 0.72f, 0.85f to 0.87f, 1f to 1f)

    /** Share of the closing timeline spent moving the window; the rest is the icon settling while home clears. */
    internal const val CLOSE_WINDOW_SHARE = 0.42f
    internal const val OPEN_POP_U = 0.135f
}

@Immutable
internal class Look(
    val openMs: Int,
    val closeMs: Int,
    val homeShrink: Float,
    val blur: Float,
    val tiltDeg: Float,
    val rim: Boolean,
    val scrim: Float,
    val openWarp: (Float) -> Float,
    val closeWarp: (Float) -> Float,
    val overshoot: Float,
)

/** Smooth monotone-ish curve through the given points (cubic Hermite, finite-difference tangents). */
internal class Curve(private val xs: FloatArray, private val ys: FloatArray) {
    private val m = FloatArray(xs.size) { i ->
        val a = maxOf(i - 1, 0)
        val b = minOf(i + 1, xs.size - 1)
        if (b == a) 0f else (ys[b] - ys[a]) / (xs[b] - xs[a])
    }

    fun at(x: Float): Float {
        if (x <= xs[0]) return ys[0]
        if (x >= xs[xs.size - 1]) return ys[ys.size - 1]
        var i = 0
        while (x > xs[i + 1]) i++
        val h = xs[i + 1] - xs[i]
        val t = (x - xs[i]) / h
        val t2 = t * t
        val t3 = t2 * t
        return (2f * t3 - 3f * t2 + 1f) * ys[i] + (t3 - 2f * t2 + t) * h * m[i] +
            (-2f * t3 + 3f * t2) * ys[i + 1] + (t3 - t2) * h * m[i + 1]
    }
}

internal fun curveOf(vararg points: Pair<Float, Float>): Curve =
    Curve(FloatArray(points.size) { points[it].first }, FloatArray(points.size) { points[it].second })

internal fun smoothStep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Draws the tapped app's icon, clipped to its rounded square. */
private fun DrawScope.drawIconSquare(icon: ImageBitmap, cx: Float, cy: Float, side: Float, alpha: Float) {
    if (alpha <= 0f || side < 1f) return
    val il = cx - side / 2f
    val ti = cy - side / 2f
    val clip = Path().apply { addRoundRect(RoundRect(Rect(il, ti, il + side, ti + side), CornerRadius(side * 0.2237f))) }
    clipPath(clip) {
        drawImage(
            icon,
            dstOffset = IntOffset(il.roundToInt(), ti.roundToInt()),
            dstSize = IntSize(side.roundToInt().coerceAtLeast(1), side.roundToInt().coerceAtLeast(1)),
            alpha = alpha.coerceIn(0f, 1f),
        )
    }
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
    val id = AppMotion.openLookId(style)
    if (id == 0) drawHoislySignature(bounds, icon, color, progress, origin, 0f)
    else drawFlagshipOpen(id, bounds, icon, color, progress, origin)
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
    when {
        style == 0 -> drawHoislySignature(bounds, icon, color, progress, origin, turnDeg)
        style == 1 -> drawIslandSuck(icon, color, progress, island, turnDeg, snapshot)
        style >= 6 -> drawIslandFx(style == 7, icon, color, progress, island, turnDeg, snapshot)
        else -> drawFlagshipClose(AppMotion.closeLookId(style), bounds, icon, color, progress, origin, turnDeg, snapshot)
    }
}

private fun DrawScope.drawFlagshipOpen(
    lookId: Int,
    bounds: Rect,
    icon: ImageBitmap?,
    color: Color,
    progress: Float,
    origin: Offset,
) {
    val look = AppMotion.look(lookId)
    val sw = size.width
    val sh = size.height
    val w0 = bounds.width
    val h0 = bounds.height
    if (w0 <= 0f || h0 <= 0f) return
    val icx = bounds.center.x - origin.x
    val icy = bounds.center.y - origin.y
    val uRaw = look.openWarp(progress.coerceIn(0f, 1f))
    val u = uRaw.coerceIn(0f, 1f)
    val popU = AppMotion.OPEN_POP_U

    if (look.scrim > 0f) drawRect(Color.Black.copy(alpha = look.scrim * smoothStep(u / 0.5f)))

    // Pop phase: the icon swells into the first window shape; after that the measured tables take over.
    val a = smoothStep(u / popU)
    val wF: Float
    val hF: Float
    val mv: Float
    val tv: Float
    if (u < popU) {
        wF = lerp(w0 / sw, AppMotion.OPEN_W.at(popU), a)
        hF = lerp(h0 / sh, AppMotion.OPEN_H.at(popU), a)
        mv = AppMotion.OPEN_CX.at(popU) * a
        tv = 0f
    } else {
        wF = AppMotion.OPEN_W.at(u)
        hF = AppMotion.OPEN_H.at(u)
        mv = AppMotion.OPEN_CX.at(u)
        tv = AppMotion.OPEN_TOP.at(u)
    }
    var w = wF * sw
    var h = hF * sh
    val cx = lerp(icx, sw / 2f, mv)
    // Grows away from the icon: top-anchored for icons in the upper half, bottom-anchored for the rest.
    val topAnchored = icy < sh / 2f
    var top = if (topAnchored) lerp(bounds.top - origin.y, 0f, tv) else lerp(bounds.bottom - origin.y, sh, tv) - h
    if (uRaw > 1f && look.overshoot > 0f) {
        val k = 1f + (uRaw - 1f) * look.overshoot
        val cy0 = top + h / 2f
        w *= k
        h *= k
        top = cy0 - h / 2f
    }
    val left = cx - w / 2f
    val minSide = minOf(w, h)
    val full = smoothStep(((w / sw) - 0.5f) / 0.5f)
    val corner = lerp(minSide * 0.2237f, Motion.APP_WINDOW_CORNER_DP * density, full).coerceAtMost(minSide / 2f)

    val body = androidx.compose.ui.graphics.lerp(color, Color.Black, 0.85f)
    val cardAlpha = smoothStep(u / 0.10f)
    if (cardAlpha > 0f) {
        drawRoundRect(body.copy(alpha = cardAlpha), Offset(left, top), Size(w, h), CornerRadius(corner))
        if (look.rim) {
            val fade = 1f - smoothStep((u - 0.6f) / 0.4f)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.12f * fade), Color.Transparent), startY = top, endY = top + h * 0.5f),
                topLeft = Offset(left, top), size = Size(w, h), cornerRadius = CornerRadius(corner),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.26f * fade * cardAlpha),
                topLeft = Offset(left, top), size = Size(w, h), cornerRadius = CornerRadius(corner),
                style = Stroke(1.5f * density),
            )
        }
    }
    val iconAlpha = 1f - smoothStep(u / 0.18f)
    if (icon != null && iconAlpha > 0f) {
        val side = minOf(w0, h0) * (1f + 0.25f * smoothStep(u / 0.12f))
        drawIconSquare(icon, lerp(icx, cx, a), lerp(icy, top + h / 2f, a), side, iconAlpha)
    }
}

private fun DrawScope.drawFlagshipClose(
    lookId: Int,
    bounds: Rect,
    icon: ImageBitmap?,
    color: Color,
    progress: Float,
    origin: Offset,
    turnDeg: Float,
    snapshot: ImageBitmap?,
) {
    val look = AppMotion.look(lookId)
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
    val f = AppMotion.CLOSE_F.at(look.closeWarp(v)).coerceIn(0f, 1f)

    if (look.scrim > 0f) drawRect(Color.Black.copy(alpha = look.scrim * (1f - f) * (1f - tail)))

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
    val angle = side * look.tiltDeg * (0.4f + 0.6f * reach) * tiltK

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
                    drawImage(
                        snapshot,
                        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                        dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                        alpha = windowAlpha,
                        filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
                    )
                } else {
                    drawRect(androidx.compose.ui.graphics.lerp(color, Color.Black, 0.85f).copy(alpha = windowAlpha), Offset(left, top), Size(w, h))
                }
            }
            if (look.rim) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.22f * windowAlpha * (1f - smoothStep(f / 0.6f)).coerceAtLeast(0.3f)),
                    topLeft = Offset(left, top), size = Size(w, h), cornerRadius = CornerRadius(corner),
                    style = Stroke(1.5f * density),
                )
            }
        }
        if (icon != null && iconAlpha > 0f) {
            val settle = 1f + 0.10f * sin(PI * tail).toFloat() * (1f - tail)
            drawIconSquare(icon, cx, cy, minOf(minSide, w0 * 1.15f) * settle, iconAlpha)
        }
    }
}

/**
 * Closing into the Dynamic Island, two new looks.
 *  - Liquid ([bloom] false): the island stretches a black neck down to the app and pulls it in like a drop of liquid,
 *    the island glows in the app's colour when the app lands.
 *  - Bloom ([bloom] true): the app is sucked straight in; as it lands, soft rings ripple out of the island.
 * [progress] 1 = full screen, 0 = finished. [target] is the island rect in this draw area.
 */
private fun DrawScope.drawIslandFx(
    bloom: Boolean,
    icon: ImageBitmap?,
    color: Color,
    progress: Float,
    target: Rect,
    turnDeg: Float,
    snapshot: ImageBitmap?,
) {
    val t = (1f - progress).coerceIn(0f, 1f)
    val sw = size.width
    val sh = size.height
    val landscape = abs(turnDeg) > 45f
    val arrive = if (bloom) 0.70f else 0.80f
    val tw = (t / arrive).coerceIn(0f, 1f)
    val tx = target.center.x
    val ty = target.center.y
    val glowColor = androidx.compose.ui.graphics.lerp(color, Color.White, 0.35f)

    val posX = smoothStep(Math.pow(tw.toDouble(), 0.95).toFloat())
    val posY = smoothStep(Math.pow(tw.toDouble(), if (bloom) 0.85 else 1.1).toFloat())
    val cx = lerp(sw / 2f, tx, posX)
    val cy = lerp(sh / 2f, ty, posY)
    val w0 = if (landscape) sh else sw
    val h0 = if (landscape) sw else sh
    val sizeW = smoothStep(Math.pow(tw.toDouble(), 0.9).toFloat())
    val sizeH = smoothStep(Math.pow(tw.toDouble(), if (bloom) 0.85 else 0.72).toFloat())
    val w = lerp(w0, target.width * 1.05f, sizeW)
    val h = lerp(h0, target.height * 1.05f, sizeH)
    val turn = if (landscape) turnDeg * (1f - smoothStep(tw / 0.8f)) else 0f
    val sway = if (bloom) 0f else 3f * sin(PI * tw).toFloat() * (if (tx >= sw / 2f) 1f else -1f)
    val half = minOf(w, h) / 2f
    val corner = lerp(Motion.APP_WINDOW_CORNER_DP * density, half, smoothStep(tw / 0.9f)).coerceAtMost(half)
    val wash = smoothStep((tw - 0.70f) / 0.25f)
    val alpha = 1f - smoothStep((tw - 0.94f) / 0.06f)
    val left = cx - w / 2f
    val top = cy - h / 2f

    // Liquid: the black neck between the island and the card.
    if (!bloom && alpha > 0f) {
        val neck = smoothStep(tw / 0.15f) * (1f - smoothStep((tw - 0.8f) / 0.2f))
        val islandBottom = target.bottom
        if (neck > 0f && top > islandBottom + 4f) {
            val a = target.width * 0.30f
            val b = w * 0.22f * (0.4f + 0.6f * (1f - tw))
            val mid = (islandBottom + top) / 2f
            val bridge = Path().apply {
                moveTo(tx - a, islandBottom - 6f)
                cubicTo(tx - a, mid, cx - b, mid, cx - b, top + 10f)
                lineTo(cx + b, top + 10f)
                cubicTo(cx + b, mid, tx + a, mid, tx + a, islandBottom - 6f)
                close()
            }
            drawPath(bridge, Color.Black.copy(alpha = neck * alpha))
        }
    }

    if (alpha > 0f) {
        rotate(turn + sway, Offset(cx, cy)) {
            val shape = Path().apply { addRoundRect(RoundRect(Rect(left, top, left + w, top + h), CornerRadius(corner))) }
            clipPath(shape) {
                if (snapshot != null) {
                    drawImage(
                        snapshot,
                        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                        dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                        alpha = alpha,
                        filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
                    )
                    if (wash > 0f) drawRect(Color.Black.copy(alpha = wash * alpha), Offset(left, top), Size(w, h))
                } else {
                    val body = androidx.compose.ui.graphics.lerp(color, Color.Black, smoothStep((tw - 0.45f) / 0.45f))
                    drawRect(body.copy(alpha = alpha), Offset(left, top), Size(w, h))
                }
            }
        }
        if (snapshot == null && icon != null) {
            val iconAlpha = smoothStep((tw - 0.06f) / 0.22f) * (1f - smoothStep((tw - 0.50f) / 0.30f))
            drawIconSquare(icon, cx, cy, minOf(w, h) * 0.30f, iconAlpha * alpha)
        }
    }

    // Glow in the app's colour around the island when the card lands.
    val glow = smoothStep((t - 0.62f) / 0.25f) * (1f - smoothStep((t - 0.90f) / 0.10f))
    if (glow > 0f) {
        val r = target.width * 1.3f
        drawCircle(
            brush = Brush.radialGradient(listOf(glowColor.copy(alpha = 0.55f * glow), Color.Transparent), center = Offset(tx, ty), radius = r),
            radius = r, center = Offset(tx, ty),
        )
    }

    // Bloom: two soft rings ripple out of the island after the card is gone.
    if (bloom) {
        for (i in 0..1) {
            val s = ((t - (0.64f + 0.10f * i)) / 0.30f).coerceIn(0f, 1f)
            if (s <= 0f || s >= 1f) continue
            val infl = s * 30f * density
            val ringAlpha = Math.pow((1f - s).toDouble(), 1.5).toFloat() * 0.7f
            drawRoundRect(
                color = glowColor.copy(alpha = ringAlpha),
                topLeft = Offset(tx - target.width / 2f - infl, ty - target.height / 2f - infl),
                size = Size(target.width + 2f * infl, target.height + 2f * infl),
                cornerRadius = CornerRadius(target.height / 2f + infl),
                style = Stroke(2f * density),
            )
        }
    }
}
