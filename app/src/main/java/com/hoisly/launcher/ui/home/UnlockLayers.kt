package com.hoisly.launcher.ui.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.ui.glass.WallpaperBlur

/*
 * Layers of the unlock animation that live on Home (see UnlockMotion). Everything is read inside layer and
 * draw blocks only, so the animation redraws these layers without recomposing the home screen.
 */

/**
 * A blurred copy of the wallpaper laid over the sharp one, under the icons. It fades out (and, for the zoom
 * styles, settles to its normal size) while Home comes into focus. Nothing is drawn when no wallpaper bitmap is
 * available (the sharp system wallpaper stays as it is).
 */
@Composable
internal fun UnlockWallpaperLayer(
    wallpaper: ImageBitmap?,
    style: State<UnlockStyle?>,
    progress: State<Float>,
    modifier: Modifier = Modifier,
) {
    if (wallpaper == null) return
    val density = LocalDensity.current
    val effects = remember(density) {
        UnlockStyle.entries.associateWith { s ->
            val px = with(density) { UnlockMotion.wallpaperBlurRadiusDp(s).dp.toPx() }
            BlurEffect(px, px, TileMode.Clamp)
        }
    }
    Spacer(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                val s = style.value
                if (s == null) {
                    alpha = 0f
                    return@graphicsLayer
                }
                val fx = UnlockMotion.homeFx(s, progress.value)
                alpha = fx.wallpaperBlurAlpha.coerceIn(0f, 1f)
                scaleX = fx.wallpaperScale
                scaleY = fx.wallpaperScale
                renderEffect = if (alpha > 0f) effects[s] else null
                clip = true
            }
            .drawBehind {
                // Same mapping as BlurredHomeCopy: the preview bitmap is the display at 1/PREVIEW_DOWNSCALE.
                drawImage(
                    wallpaper,
                    dstSize = IntSize(
                        wallpaper.width * WallpaperBlur.PREVIEW_DOWNSCALE,
                        wallpaper.height * WallpaperBlur.PREVIEW_DOWNSCALE,
                    ),
                )
            },
    )
}

/** The glow of Bloom Zoom and the frosted veil of Frost Veil, drawn above the icons. */
@Composable
internal fun UnlockOverlayLayer(
    style: State<UnlockStyle?>,
    progress: State<Float>,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier
            .fillMaxSize()
            .drawBehind {
                val s = style.value ?: return@drawBehind
                val fx = UnlockMotion.homeFx(s, progress.value)
                drawUnlockOverlay(fx.glowAlpha, fx.glowRadius, fx.frontY, fx.veilAlpha)
            },
    )
}
