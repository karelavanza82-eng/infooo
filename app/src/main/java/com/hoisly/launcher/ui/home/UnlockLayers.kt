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
 * A blurred copy of the wallpaper laid over the sharp one, under the icons. It starts zoomed like the lock
 * picture it follows, then fades out and settles to its normal size while Home comes into focus. Nothing is
 * drawn when no wallpaper bitmap is available (the sharp system wallpaper stays as it is).
 */
@Composable
internal fun UnlockWallpaperLayer(
    wallpaper: ImageBitmap?,
    active: State<Boolean>,
    progress: State<Float>,
    modifier: Modifier = Modifier,
) {
    if (wallpaper == null) return
    val density = LocalDensity.current
    val effect = remember(density) {
        val px = with(density) { UnlockMotion.WALLPAPER_BLUR_DP.dp.toPx() }
        BlurEffect(px, px, TileMode.Clamp)
    }
    Spacer(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                if (!active.value) {
                    alpha = 0f
                    renderEffect = null
                    return@graphicsLayer
                }
                val fx = UnlockMotion.homeFx(progress.value)
                alpha = fx.wallpaperBlurAlpha
                scaleX = fx.wallpaperScale
                scaleY = fx.wallpaperScale
                renderEffect = if (alpha > 0f) effect else null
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

/**
 * While the unlock animation plays, every pager page that is NOT the visible one is fully transparent, so
 * a neighbouring page can never show up on the main screen during the zoom (it is only kept composed for
 * swiping). Read in the layer block, so it costs no recomposition.
 */
internal fun Modifier.hideSidePageWhileUnlocking(active: State<Boolean>, isCurrent: Boolean): Modifier =
    graphicsLayer { if (active.value && !isCurrent) alpha = 0f }
