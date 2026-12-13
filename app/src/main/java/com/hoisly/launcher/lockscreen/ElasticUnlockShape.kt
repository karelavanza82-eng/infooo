package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * Elastic "liquid" bottom edge used while swiping up to unlock: instead of a flat horizontal
 * clip, the bottom boundary bulges upward in a smooth bezier curve that peaks near the middle
 * (where the drag originates) and eases back down toward the corners, like a stretched blob of
 * gel being pulled upward. [bulgeHeightPx] is the peak height of the bulge above the bottom edge,
 * in px, and should grow with the drag distance (0f = flat/no bulge, i.e. resting state).
 *
 * Tuning: [bulgeHeightPx] controls how tall the stretch gets for a given drag distance — scale it
 * from the drag offset in the caller. [widthFraction] (0f..1f) controls how wide the bulge spreads
 * across the bottom edge; smaller values make a narrower, more "pinched" peak, larger values make
 * a broader, softer dome. The control points below also set how sharply the curve eases into the
 * flat corners — pull them further out (larger multiples of [widthFraction]) for a lazier, more
 * elastic lag at the edges, or closer in for a snappier curve.
 */
fun elasticUnlockShape(bulgeHeightPx: Float, widthFraction: Float = 0.62f): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(0f, 0f)
    lineTo(w, 0f)
    lineTo(w, h)

    if (bulgeHeightPx <= 0.5f) {
        lineTo(0f, h)
        close()
        return@GenericShape
    }

    val half = (w * widthFraction) / 2f
    val centerX = w / 2f
    val peakY = (h - bulgeHeightPx).coerceAtLeast(0f)

    // Right shoulder -> peak -> left shoulder, each a cubic bezier so the edges lag behind the
    // center (flatter near the sides, steeper near the middle) instead of a sharp triangular tent.
    cubicTo(
        w, h,
        centerX + half, h,
        centerX + half * 0.55f, peakY + bulgeHeightPx * 0.22f,
    )
    cubicTo(
        centerX + half * 0.18f, peakY - bulgeHeightPx * 0.08f,
        centerX - half * 0.18f, peakY - bulgeHeightPx * 0.08f,
        centerX - half * 0.55f, peakY + bulgeHeightPx * 0.22f,
    )
    cubicTo(
        centerX - half, h,
        0f, h,
        0f, h,
    )
    close()
}

/**
 * Silhouette of the lock sheet while it is pulled up, like iOS: the bottom edge stays flat and
 * straight and only the two bottom corners are rounded by [bottomRadiusPx] (0f = resting, square).
 */
fun liftedSheetShape(bottomRadiusPx: Float): Shape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = bottomRadiusPx.coerceIn(0f, minOf(size.width, size.height) / 2f)
        return Outline.Rounded(
            RoundRect(
                left = 0f, top = 0f, right = size.width, bottom = size.height,
                topLeftCornerRadius = CornerRadius.Zero,
                topRightCornerRadius = CornerRadius.Zero,
                bottomRightCornerRadius = CornerRadius(r, r),
                bottomLeftCornerRadius = CornerRadius(r, r),
            )
        )
    }
}
