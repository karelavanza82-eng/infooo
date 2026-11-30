package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.glass.WallpaperBlur
import com.hoisly.launcher.ui.glass.rememberWallpaperVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The picture behind the lock screen: the image the user picked, else the system wallpaper
 * (read through WallpaperManager, reloaded when it changes), else Hoisly's bundled wallpaper.
 * Null only while loading.
 */
@Composable
fun rememberLockWallpaper(uri: String): State<ImageBitmap?> {
    val context = LocalContext.current
    val version = rememberWallpaperVersion()
    return produceState<ImageBitmap?>(initialValue = null, uri, version) {
        value = if (uri.isBlank()) {
            runCatching { WallpaperBlur.loadPreview(context, 2) }.getOrNull()
                ?: withContext(Dispatchers.IO) { decodeBundled(context) }
        } else {
            withContext(Dispatchers.IO) { decodeSampled(context, uri)?.asImageBitmap() }
                ?: withContext(Dispatchers.IO) { decodeBundled(context) }
        }
    }
}

private fun decodeBundled(context: Context): ImageBitmap? = runCatching {
    val options = BitmapFactory.Options().apply { inSampleSize = 2; inPreferredConfig = Bitmap.Config.ARGB_8888 }
    BitmapFactory.decodeResource(context.resources, R.drawable.ios26_lock_wallpaper, options)?.asImageBitmap()
}.getOrNull()

/** Decodes the picked image no bigger than about the screen, so a 50-megapixel photo cannot exhaust memory. */
private fun decodeSampled(context: Context, uriString: String): Bitmap? = runCatching {
    val uri = Uri.parse(uriString)
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    val metrics = context.resources.displayMetrics
    val targetW = (metrics.widthPixels * 1.5f).toInt().coerceAtLeast(720)
    val targetH = (metrics.heightPixels * 1.5f).toInt().coerceAtLeast(1280)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= targetW && bounds.outHeight / (sample * 2) >= targetH) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}.getOrNull()
