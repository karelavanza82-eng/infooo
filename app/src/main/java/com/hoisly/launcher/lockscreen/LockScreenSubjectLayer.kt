package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * A transparent PNG the user picks (usually the subject of the wallpaper, cut out, with a transparent
 * background). It is drawn in FRONT of the clock, in the clock's rectangle, so the digits pass behind it,
 * and it stays where it is while the lock screen is swiped up (it does not follow the sheet and fades out as soon as the sheet is pulled up).
 *
 * The PNG should be exported from the same picture as the wallpaper (same proportions): it is laid over
 * the screen exactly like the wallpaper is (center-crop), so the subject lines up with the wallpaper.
 */
object LockSubjectLayer {
    /** Bumped whenever the picked image changes, so the lock screen reloads it. */
    val version = MutableStateFlow(0)
    private const val MAX_SIDE = 2048

    private fun file(context: Context) = File(context.applicationContext.filesDir, "lock_subject_layer.png")

    fun exists(context: Context): Boolean = file(context).exists()

    /** Copies the picked image into the app's storage (downscaled if huge). Returns false if it can't be read. */
    suspend fun import(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.applicationContext.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
            val bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@runCatching false
            file(context).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            version.value = version.value + 1
            true
        }.getOrDefault(false)
    }

    /** Saves an already-cut-out bitmap (same proportions as the wallpaper) as the depth layer. */
    suspend fun save(context: Context, bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            file(context).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            version.value = version.value + 1
            true
        }.getOrDefault(false)
    }

    fun remove(context: Context) {
        file(context).delete()
        version.value = version.value + 1
    }

    suspend fun load(context: Context): ImageBitmap? = withContext(Dispatchers.IO) {
        val f = file(context)
        if (!f.exists()) null else runCatching { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }.getOrNull()
    }
}

/** The picked transparent layer, or null when there is none. */
@Composable
fun rememberSubjectLayer(): State<ImageBitmap?> {
    val context = LocalContext.current
    val v by LockSubjectLayer.version.collectAsState()
    return produceState<ImageBitmap?>(initialValue = null, v) { value = LockSubjectLayer.load(context) }
}

/**
 * Draws [layer] over the screen like the wallpaper (center-crop) but only inside [clipBounds], the clock's
 * rectangle in screen pixels. It is a sibling of the lock sheet, so it does not move when the sheet is pulled up.
 */
@Composable
fun SubjectLayerForeground(layer: ImageBitmap, clipBounds: Rect, alpha: Float, modifier: Modifier = Modifier.fillMaxSize()) {
    Spacer(
        modifier
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                this.alpha = alpha
            }
            .drawWithContent {
                if (clipBounds.isEmpty || alpha <= 0.01f) return@drawWithContent
                val scale = max(size.width / layer.width, size.height / layer.height)
                val dstW = (layer.width * scale).roundToInt()
                val dstH = (layer.height * scale).roundToInt()
                // Clip from the very top of the screen down to the bottom of the clock, full width: the top of the
                // subject (a torch, a head, an arm) is never cut off. Below the clock the subject is simply the
                // wallpaper itself, so the lower edge fades out instead of ending in a hard line.
                val clipBottom = clipBounds.bottom.coerceIn(0f, size.height)
                val fade = (clipBounds.height * 0.35f).coerceIn(24f, 160f).coerceAtMost(clipBottom)
                clipRect(0f, 0f, size.width, clipBottom) {
                    drawImage(
                        layer,
                        dstOffset = IntOffset(((size.width - dstW) / 2f).roundToInt(), ((size.height - dstH) / 2f).roundToInt()),
                        dstSize = IntSize(dstW, dstH),
                    )
                    // The lock screen dims the wallpaper a little; give the cut-out the same dimming (only where the
                    // PNG has pixels) so it joins the wallpaper underneath without a seam.
                    drawRect(
                        Brush.verticalGradient(0f to Color.Black.copy(alpha = .16f), .30f to Color.Transparent, .72f to Color.Transparent, 1f to Color.Black.copy(alpha = .30f)),
                        blendMode = BlendMode.SrcAtop,
                    )
                    // Soft lower edge (DstIn keeps the picture where the mask is opaque).
                    drawRect(
                        Brush.verticalGradient(
                            colorStops = arrayOf(0f to Color.Black, ((clipBottom - fade) / clipBottom).coerceIn(0f, 1f) to Color.Black, 1f to Color.Transparent),
                            startY = 0f,
                            endY = clipBottom,
                        ),
                        size = androidx.compose.ui.geometry.Size(size.width, clipBottom),
                        blendMode = BlendMode.DstIn,
                    )
                }
            },
    )
}
