package com.hoisly.launcher.lockscreen

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * iOS 26 style glass for the lock-screen music player and notification cards:
 * the shared blurred wallpaper glass underneath, a cool slate body, a thin bright rim that is strongest at the
 * top-left and bottom-right edges (the "edge light" of the reference), a soft inner highlight along the top and a
 * faint darkening toward the bottom. Content is drawn first, the light is layered over it with no extra blur.
 */
fun Modifier.iosLockGlass(
    shape: Shape,
    cornerRadius: Dp = 28.dp,
    bodyTint: Color = Color(0xFF161F28).copy(alpha = 0.52f),
): Modifier = this
    .wallpaperGlass(shape, tint = bodyTint, border = Color.White.copy(alpha = 0.10f))
    .drawWithContent {
        // Body shading below the content: lighter at the top, deeper slate at the bottom.
        drawRect(
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.07f),
                0.45f to Color.Transparent,
                1f to Color(0xFF0A0F18).copy(alpha = 0.16f),
            ),
        )
        drawContent()
        val r = cornerRadius.toPx()
        val w = 1.25.dp.toPx()
        val half = w / 2f
        // Rim: bright diagonal highlight at both corners, almost nothing on the sides in between.
        drawRoundRect(
            brush = Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.40f),
                0.22f to Color.White.copy(alpha = 0.16f),
                0.5f to Color.White.copy(alpha = 0.12f),
                0.78f to Color.White.copy(alpha = 0.18f),
                1f to Color.White.copy(alpha = 0.32f),
                start = Offset(0f, 0f), end = Offset(size.width, size.height),
            ),
            topLeft = Offset(half, half),
            size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
            cornerRadius = CornerRadius(r - half, r - half),
            style = Stroke(w),
        )
        // Inner glow: a second, wider and fainter stroke just inside the rim.
        val g = 5.dp.toPx()
        drawRoundRect(
            brush = Brush.linearGradient(
                0f to Color(0xFFBFD8FF).copy(alpha = 0.12f),
                0.5f to Color.Transparent,
                1f to Color(0xFFBFD8FF).copy(alpha = 0.08f),
                start = Offset(0f, 0f), end = Offset(size.width, size.height),
            ),
            topLeft = Offset(w + g / 2f, w + g / 2f),
            size = androidx.compose.ui.geometry.Size(size.width - 2 * (w + g / 2f), size.height - 2 * (w + g / 2f)),
            cornerRadius = CornerRadius((r - w - g / 2f).coerceAtLeast(0f)),
            style = Stroke(g),
        )
    }
