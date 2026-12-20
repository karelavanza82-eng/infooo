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
import androidx.compose.ui.platform.LocalContext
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
            runCatching { softCopy(wallpaper).also { it.asAndroidBitmap().prepareToDraw() } }.getOrNull()
        }
    }
    val soft = softState.value
    // The preview bitmap is only 1/PREVIEW_DOWNSCALE of the screen: stretching it up made the wallpaper look like
    // 144p right after the PIN. The opaque sharp layer therefore uses the full-resolution wallpaper (loaded once on
    // a worker); the low-res preview is only the stand-in until it is ready.
    val context = LocalContext.current
    val fullState = produceState<ImageBitmap?>(initialValue = null, key1 = wallpaper) {
        // prepareToDraw(): the texture is uploaded now, on the worker, not in the first frame of the unlock (that upload was a hitch).
        value = WallpaperBlur.loadFull(context)?.also { runCatching { it.asAndroidBitmap().prepareToDraw() } }
    }
    val full = fullState.value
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
            .drawBehind {
                if (full != null) drawImage(full, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High)
                else drawImage(wallpaper, dstSize = sharpDst, filterQuality = FilterQuality.High)
            },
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
                // No full-screen GPU blur fallback any more: it ran every frame while the soft copy was not ready. The low-res preview
                // bitmap drawn below is already soft when enlarged, which is the same look without the cost.
                renderEffect = null
                compositingStrategy = CompositingStrategy.ModulateAlpha
                clip = true
            }
            .drawBehind {
                // Same mapping as BlurredHomeCopy: the preview bitmap is the display at 1/PREVIEW_DOWNSCALE.
                // High quality = smooth bilinear enlargement of an already blurred copy: no blocks, no steps.
                drawImage(soft ?: wallpaper, dstSize = sharpDst, filterQuality = FilterQuality.High)
            },
    )
}

/**
 * A real, smooth blur of [src] made once on a worker: shrunk to half, then three box-blur passes (an approximation
 * of a gaussian). The result is a SMALL bitmap; the caller draws it with a destination size, so the GPU enlarges
 * it smoothly. The old version shrank to 1/6 and 1/3 and enlarged in steps, which gave the blocky 144p look.
 */
internal fun softCopy(src: ImageBitmap): ImageBitmap {
    val base = src.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false) ?: error("copy failed")
    var small: Bitmap? = null
    try {
        val w = (base.width / 2).coerceAtLeast(2)
        val h = (base.height / 2).coerceAtLeast(2)
        val scaled = Bitmap.createScaledBitmap(base, w, h, true)
        small = scaled
        val out = scaled.copy(Bitmap.Config.ARGB_8888, true) ?: error("copy failed")
        val px = IntArray(w * h)
        val tmp = IntArray(w * h)
        out.getPixels(px, 0, w, 0, 0, w, h)
        repeat(3) {
            boxBlurLine(px, tmp, w, h, SOFT_RADIUS, horizontal = true)
            boxBlurLine(tmp, px, w, h, SOFT_RADIUS, horizontal = false)
        }
        out.setPixels(px, 0, w, 0, 0, w, h)
        return out.asImageBitmap()
    } finally {
        if (small != null && small !== base && !small.isRecycled) small.recycle()
        if (!base.isRecycled) base.recycle()
    }
}

/** Blur radius in pixels of the half-size preview (about 12 dp on screen). */
private const val SOFT_RADIUS = 5

private fun boxBlurLine(input: IntArray, output: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
    val lines = if (horizontal) h else w
    val len = if (horizontal) w else h
    val div = 2 * r + 1
    for (line in 0 until lines) {
        fun at(i: Int): Int {
            val c = i.coerceIn(0, len - 1)
            return if (horizontal) line * w + c else c * w + line
        }
        var sa = 0; var sr = 0; var sg = 0; var sb = 0
        for (i in -r..r) {
            val p = input[at(i)]
            sa += p ushr 24; sr += (p shr 16) and 0xFF; sg += (p shr 8) and 0xFF; sb += p and 0xFF
        }
        for (i in 0 until len) {
            output[at(i)] = ((sa / div) shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
            val add = input[at(i + r + 1)]
            val sub = input[at(i - r)]
            sa += (add ushr 24) - (sub ushr 24)
            sr += ((add shr 16) and 0xFF) - ((sub shr 16) and 0xFF)
            sg += ((add shr 8) and 0xFF) - ((sub shr 8) and 0xFF)
            sb += (add and 0xFF) - (sub and 0xFF)
        }
    }
}

/**
 * While the unlock animation plays, every pager page that is NOT the visible one is fully transparent, so
 * a neighbouring page can never show up on the main screen during the zoom (it is only kept composed for
 * swiping). Read in the layer block, so it costs no recomposition.
 */
internal fun Modifier.hideSidePageWhileUnlocking(active: State<Boolean>, isCurrent: Boolean): Modifier =
    graphicsLayer { if (active.value && !isCurrent) alpha = 0f }
