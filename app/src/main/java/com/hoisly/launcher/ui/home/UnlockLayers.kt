package com.hoisly.launcher.ui.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import android.graphics.Bitmap
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.ui.glass.WallpaperBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    // A soft (low-resolution, smoothly enlarged) copy made once: blurring a full-screen bitmap on the GPU in every
    // frame of the first 0.3 s was one of the heaviest parts of the unlock. If the copy cannot be made, the
    // GPU blur below is the fallback.
    // Bitmap scaling is CPU work: never do it synchronously during Home composition.
    // Prepare the identical soft layer on a worker while the lock screen is still visible.
    val softState = produceState<ImageBitmap?>(initialValue = null, key1 = wallpaper) {
        value = withContext(Dispatchers.Default) {
            runCatching { softCopy(wallpaper) }.getOrNull()
        }
    }
    val soft = softState.value
    val effect = remember(density) {
        val px = with(density) { UnlockMotion.WALLPAPER_BLUR_DP.dp.toPx() }
        BlurEffect(px, px, TileMode.Clamp)
    }
    // Two layers that always share the SAME scale, so they stay perfectly aligned while the scale settles:
    // an opaque sharp copy (hides the unscaled system wallpaper behind it, no double image) and the soft copy on top.
    val sharpDst = IntSize(wallpaper.width * WallpaperBlur.PREVIEW_DOWNSCALE, wallpaper.height * WallpaperBlur.PREVIEW_DOWNSCALE)
    Spacer(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                if (!active.value) { alpha = 0f; return@graphicsLayer }
                val fx = UnlockMotion.homeFx(progress.value)
                alpha = fx.wallpaperSharpAlpha
                scaleX = fx.wallpaperScale
                scaleY = fx.wallpaperScale
                compositingStrategy = CompositingStrategy.ModulateAlpha
                clip = true
            }
            .drawBehind { drawImage(wallpaper, dstSize = sharpDst, filterQuality = FilterQuality.Medium) },
    )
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
                renderEffect = if (soft == null && alpha > 0f) effect else null
                compositingStrategy = CompositingStrategy.ModulateAlpha
                clip = true
            }
            .drawBehind {
                // Same mapping as BlurredHomeCopy: the preview bitmap is the display at 1/PREVIEW_DOWNSCALE.
                drawImage(soft ?: wallpaper, dstSize = sharpDst, filterQuality = FilterQuality.Medium)
            },
    )
}

/** Same size as [src], but soft like a blur: shrunk to 1/6 and enlarged again in smooth steps (done once). */
internal fun softCopy(src: ImageBitmap): ImageBitmap {
    val w = src.width
    val h = src.height
    val base = src.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false) ?: error("copy failed")
    var small: Bitmap? = null
    var mid: Bitmap? = null
    try {
        val smallBitmap = Bitmap.createScaledBitmap(base, (w / 6).coerceAtLeast(2), (h / 6).coerceAtLeast(2), true)
        small = smallBitmap
        val midBitmap = Bitmap.createScaledBitmap(smallBitmap, (w / 3).coerceAtLeast(3), (h / 3).coerceAtLeast(3), true)
        mid = midBitmap
        val out = Bitmap.createScaledBitmap(midBitmap, w, h, true)
        return out.asImageBitmap()
    } finally {
        // These are private intermediate copies, never the source or the returned output.
        if (small !== base && small?.isRecycled == false) small?.recycle()
        if (mid !== base && mid !== small && mid?.isRecycled == false) mid?.recycle()
        if (!base.isRecycled) base.recycle()
    }
}

/**
 * While the unlock animation plays, every pager page that is NOT the visible one is fully transparent, so
 * a neighbouring page can never show up on the main screen during the zoom (it is only kept composed for
 * swiping). Read in the layer block, so it costs no recomposition.
 */
internal fun Modifier.hideSidePageWhileUnlocking(active: State<Boolean>, isCurrent: Boolean): Modifier =
    graphicsLayer { if (active.value && !isCurrent) alpha = 0f }
