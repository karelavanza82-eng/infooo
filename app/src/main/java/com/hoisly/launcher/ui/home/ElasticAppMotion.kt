package com.hoisly.launcher.ui.home

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.util.lerp
import com.hoisly.launcher.ui.theme.Motion
import com.hoisly.launcher.ui.theme.MotionCurves
import kotlin.math.abs
import kotlin.math.min

/**
 * HOISLY ELASTIC: the app open / close motion of the reference video, built so that every part has its own editable
 * curve. The card is the icon rectangle that grows to the screen, but its width, height, X, Y, corner radius, icon
 * fade, picture fade, scrim and the Home blur / shrink each run on a separate curve (targets "app_open" and
 * "app_close" in [MotionCurves]). A spring on width and height gives the overshoot past the screen edge and the
 * settle back that the video shows; the close mirrors it back into the icon.
 *
 * The pipeline hands us one LINEAR progress 0..1 (open) or 1..0 (close) over the real duration; this file turns it
 * into the target's own clock, so each curve keeps its delay and length whatever the global speed is.
 */
internal object ElasticMotion {
    const val OPEN = "app_open"
    const val CLOSE = "app_close"

    private fun id(open: Boolean) = if (open) OPEN else CLOSE

    /** Real length of the whole open / close (the last curve to finish, divided by the target speed). */
    fun totalMs(open: Boolean): Int = MotionCurves.totalMs(id(open))

    class Frame(
        val x: Float, val y: Float, val width: Float, val height: Float, val corner: Float,
        val iconFade: Float, val picture: Float, val scrim: Float, val homeScale: Float, val homeBlur: Float,
    )

    /** Linear [progress] (0..1 from the icon to the screen, in both directions) on the target's un-sped clock. */
    private fun rawMs(open: Boolean, progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val raw = MotionCurves.rawTotalMs(id(open)).toFloat()
        return if (open) p * raw else (1f - p) * raw
    }

    private fun v(open: Boolean, prop: String, ms: Float): Float =
        MotionCurves.valueAtMs(if (open) "app_open.$prop" else "app_close.$prop", ms)

    fun frame(open: Boolean, progress: Float): Frame {
        val ms = rawMs(open, progress)
        return Frame(
            x = v(open, "x", ms), y = v(open, "y", ms), width = v(open, "width", ms), height = v(open, "height", ms),
            corner = v(open, "corner", ms), iconFade = v(open, "icon_fade", ms), picture = v(open, "picture", ms),
            scrim = v(open, "scrim", ms), homeScale = v(open, "home_scale", ms), homeBlur = v(open, "home_blur", ms),
        )
    }
}

/** Draws Hoisly Elastic at linear [progress] (see [ElasticMotion]); [open] picks the target. */
internal fun DrawScope.drawElastic(
    open: Boolean,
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
    val f = ElasticMotion.frame(open, progress)
    val icx = bounds.center.x - origin.x
    val icy = bounds.center.y - origin.y

    if (f.scrim > 0f) drawRect(Color.Black.copy(alpha = f.scrim.coerceIn(0f, 1f)))

    // An app that was in landscape swings upright while the card grows.
    val q = f.width.coerceIn(0f, 1f)
    val turnT = smoothStep(q)
    val turn = turnDeg * turnT
    val swap = abs(turnDeg) / 90f * turnT
    val fullW = lerp(sw, sh, swap)
    val fullH = lerp(sh, sw, swap)

    // Each side on its own curve; values above 1 are the overshoot past the screen edge.
    val gw = f.width.coerceIn(-0.3f, 1.8f)
    val gh = f.height.coerceIn(-0.3f, 1.8f)
    val w = lerp(w0, fullW, gw).coerceAtLeast(1f)
    val h = lerp(h0, fullH, gh).coerceAtLeast(1f)
    val cx = lerp(icx, sw / 2f, f.x.coerceIn(-0.5f, 1.6f))
    val cy = lerp(icy, sh / 2f, f.y.coerceIn(-0.5f, 1.6f))
    val left = cx - w / 2f
    val top = cy - h / 2f

    val cornerFull = Motion.APP_WINDOW_CORNER_DP * density
    val corner = lerp(0.28f * w0, cornerFull, f.corner.coerceIn(0f, 1f)).coerceAtMost(min(w, h) / 2f)

    rotate(turn, Offset(cx, cy)) {
        drawRoundRect(color, Offset(left, top), Size(w, h), CornerRadius(corner))
        if (snapshot != null) {
            val a = f.picture.coerceIn(0f, 1f)
            if (a > 0f) drawBitmapRounded(snapshot, left, top, w, h, corner, a)
        }
        if (icon != null) {
            val a = f.iconFade.coerceIn(0f, 1f)
            if (a > 0f) drawBitmapRounded(icon, left, top, w, h, corner, a)
        }
    }
}
