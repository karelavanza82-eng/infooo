package com.hoisly.launcher.ui.home

import android.graphics.Matrix as AndroidMatrix
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.util.lerp
import com.hoisly.launcher.ui.theme.Motion

/**
 * iOS 26 app open / close, rebuilt from the slow-motion reference recording (1001339905.mp4, 30 fps).
 *
 * What the recording shows (measured on the dock icons Music and Phone):
 *
 *  - Everything starts AT THE ICON. The window is the icon's rectangle and each of its four edges travels on its
 *    own clock to the matching edge of the screen (left -> screen left, right -> screen right, top -> screen top,
 *    bottom -> screen bottom). There is no separate "centre travels to the middle" step, so the window grows out of
 *    the icon and stays attached to it.
 *  - The edge that moves AWAY from the icon (for a dock icon: the top edge, it rises) is the lead edge. It is the
 *    fastest (about 5 frames to reach 60 %, done in ~0.33 s). The side edges follow (~0.47 s). The edge on the icon's
 *    side (the bottom edge for a dock icon) is the trailing edge and settles last (~0.65 s).
 *  - While the edges are still travelling the window is a keystone: the lead side is narrower than the trailing side
 *    (perspective). It relaxes to a plain rectangle at the end.
 *  - Closing is not the open played backwards: the trailing edge snaps back to the icon first (~0.13 s) while the lead
 *    edge slides back evenly over the whole ~0.33 s.
 *  - Home blurs quickly (done by ~45 % of the motion).
 *
 * ICONS IN THE UPPER HALF OF THE SCREEN are the mirror image: the animation is computed as if the screen were turned
 * upside down, so the lead edge is the BOTTOM edge (the window grows downwards out of the icon), the trailing edge is
 * the top edge and the keystone is narrower at the bottom. Dock / lower-half icons grow upwards.
 *
 * [progress] is plain time (0 = on the icon, 1 = full screen) with linear easing: every edge applies its own curve.
 * Closing animates progress from 1 to 0; cancelling an opening animates it back to 0, so the window retraces
 * exactly the path it came from and lands in the icon.
 */
object Ios26Motion {
    const val OPEN_MS = 650
    const val CLOSE_MS = 340

    // Lead edge reaches its destination at 50 % of the open time, the sides at 72 %, the trailing edge at 100 %.
    internal const val LEAD_SHARE = 0.50f
    internal const val SIDE_SHARE = 0.72f

    // Cubic-bezier easings fitted to the measured edge positions (frame by frame).
    private val openLead = CubicBezierEasing(0.07f, 0.41f, 0.47f, 1f)
    private val openSide = CubicBezierEasing(0.05f, 0.35f, 0.45f, 1f)
    private val openTrail = CubicBezierEasing(0.01f, 0.30f, 0.42f, 1f)
    private val closeLead = CubicBezierEasing(0.21f, 0.04f, 0.71f, 1f)
    private val closeSide = CubicBezierEasing(0.25f, 0.05f, 0.60f, 1f)
    private val closeTrail = CubicBezierEasing(0.13f, 0.99f, 0.125f, 1f)

    /** Each top corner of the keystone sits this share of the window height inside the bottom corner. */
    internal const val KEY_INSET = 0.11f

    /**
     * Writes how far each edge has travelled (0 = on the icon, 1 = on the screen edge) into [out]:
     * out[0] = lead edge, out[1] = side edges, out[2] = trailing edge.
     * [progress] 0..1 is the time of the motion for opening and 1..0 for closing.
     */
    internal fun edgeProgress(progress: Float, closing: Boolean, out: FloatArray) {
        val p = progress.coerceIn(0f, 1f)
        if (!closing) {
            out[0] = openLead.transform((p / LEAD_SHARE).coerceIn(0f, 1f))
            out[1] = openSide.transform((p / SIDE_SHARE).coerceIn(0f, 1f))
            out[2] = openTrail.transform(p)
        } else {
            val e = 1f - p
            out[0] = 1f - closeLead.transform(e)
            out[1] = 1f - closeSide.transform((e / 0.95f).coerceIn(0f, 1f))
            out[2] = 1f - closeTrail.transform((e / 0.42f).coerceIn(0f, 1f))
        }
    }

    /** 0..1 keystone strength: grows in fast, relaxes to a plain rectangle when the side edges arrive. */
    internal fun keystone(sideProgress: Float): Float {
        val x = sideProgress.coerceIn(0f, 1f)
        return smoothStep(x / 0.18f) * (1f - smoothStep((x - 0.65f) / 0.35f))
    }

    /** Blur of Home (1 = fully blurred): quick, finished by 45 % of the motion. */
    fun homeBlur(progress: Float): Float = smoothStep(progress / 0.45f)

    /** True when the icon sits in the upper half of the screen, so the motion is mirrored (grows downwards). */
    internal fun mirrored(iconCenterY: Float, screenH: Float): Boolean = iconCenterY < screenH / 2f
}

private object Ios26Scratch {
    val matrix = AndroidMatrix()
    val src = FloatArray(8)
    val dst = FloatArray(8)
    val edges = FloatArray(3)
}

/** Draws [block] on a quad whose top corners sit [insetTop] and bottom corners [insetBottom] inside the rectangle. */
private inline fun DrawScope.withQuad(left: Float, top: Float, w: Float, h: Float, insetTop: Float, insetBottom: Float, block: () -> Unit) {
    val nc = drawContext.canvas.nativeCanvas
    val k = Ios26Scratch
    val s = k.src
    val d = k.dst
    s[0] = left; s[1] = top; s[2] = left + w; s[3] = top; s[4] = left + w; s[5] = top + h; s[6] = left; s[7] = top + h
    d[0] = left + insetTop; d[1] = top; d[2] = left + w - insetTop; d[3] = top
    d[4] = left + w - insetBottom; d[5] = top + h; d[6] = left + insetBottom; d[7] = top + h
    val saved = nc.save()
    if ((insetTop > 0.01f || insetBottom > 0.01f) && k.matrix.setPolyToPoly(s, 0, d, 0, 4)) nc.concat(k.matrix)
    block()
    nc.restoreToCount(saved)
}

/**
 * iOS 26 window at [progress] (see [Ios26Motion]). [bounds] is the tapped icon in window pixels, [origin] the window
 * position of this draw area. [closing] picks the closing curves. [snapshot] is the app's last picture, if any.
 */
internal fun DrawScope.drawIos26(
    bounds: Rect,
    icon: ImageBitmap?,
    color: Color,
    progress: Float,
    origin: Offset,
    snapshot: ImageBitmap?,
    closing: Boolean,
) {
    val sw = size.width
    val sh = size.height
    val w0 = bounds.width
    val h0 = bounds.height
    if (w0 <= 0f || h0 <= 0f || sw <= 0f || sh <= 0f) return

    val il = bounds.left - origin.x
    val ir = bounds.right - origin.x
    val iconTop = bounds.top - origin.y
    val iconBottom = bounds.bottom - origin.y
    val flip = Ios26Motion.mirrored((iconTop + iconBottom) / 2f, sh)

    val e = Ios26Scratch.edges
    Ios26Motion.edgeProgress(progress, closing, e)
    val pLead = e[0]
    val pSide = e[1]
    val pTrail = e[2]

    // Computed in "dock space" (lead edge = top). Upper-half icons are reflected top <-> bottom and back.
    val iTop = if (flip) sh - iconBottom else iconTop
    val iBottom = if (flip) sh - iconTop else iconBottom
    val topD = lerp(iTop, 0f, pLead)
    val bottomD = lerp(iBottom, sh, pTrail)
    val left = lerp(il, 0f, pSide)
    val right = lerp(ir, sw, pSide)
    val top = if (flip) sh - bottomD else topD
    val bottom = if (flip) sh - topD else bottomD
    val w = right - left
    val h = bottom - top
    if (w < 1f || h < 1f) return

    val inset = (Ios26Motion.KEY_INSET * h * Ios26Motion.keystone(pSide)).coerceAtMost(w * 0.35f)
    val insetTop = if (flip) 0f else inset
    val insetBottom = if (flip) inset else 0f

    val minSide = minOf(w, h)
    val cornerFull = Motion.APP_WINDOW_CORNER_DP * density
    val corner = lerp(minOf(w0, h0) * 0.2237f, cornerFull, smoothStep(pSide / 0.6f)).coerceAtMost(minSide / 2f)

    // With the app's real picture the window IS the app from the first frame; without one it is a card in the icon's colour.
    val instant = snapshot != null
    val cardAlpha = if (instant) smoothStep(pLead / 0.05f) else smoothStep(pLead / 0.14f)
    val iconAlpha = if (instant) 1f - smoothStep(pLead / 0.05f) else 1f

    withQuad(left, top, w, h, insetTop, insetBottom) {
        if (cardAlpha > 0f) {
            if (snapshot != null) {
                drawBitmapRounded(snapshot, left, top, w, h, corner, cardAlpha)
            } else {
                val body = androidx.compose.ui.graphics.lerp(color, Color.Black, 0.3f)
                drawRoundRect(body.copy(alpha = cardAlpha), Offset(left, top), Size(w, h), CornerRadius(corner))
            }
        }
        if (icon != null && iconAlpha > 0f) {
            // The icon starts on its own spot and, on a cold start, settles in the middle of the growing card.
            val ccx = lerp((il + ir) / 2f, (left + right) / 2f, pSide)
            val ccy = lerp((iconTop + iconBottom) / 2f, (top + bottom) / 2f, pSide)
            val side = (minOf(w0, h0) * lerp(1f, 1.4f, smoothStep(pLead / 0.1f))).coerceAtMost(minSide)
            drawBitmapRounded(icon, ccx - side / 2f, ccy - side / 2f, side, side, side * 0.2237f, iconAlpha)
        }
    }
}
