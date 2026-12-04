package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.glass.WallpaperBlur
import com.hoisly.launcher.ui.glass.rememberWallpaperVersion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Process-wide cache of the decoded lock-screen picture. It is filled on a background thread when the
 * screen turns off, so the lock screen has its wallpaper in the very first frame instead of decoding it
 * after the Activity has started. It is dropped again once the device is unlocked.
 */
object LockWallpaperCache {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var cachedUri: String? = null
    @Volatile private var cached: ImageBitmap? = null

    fun peek(uri: String): ImageBitmap? = if (cachedUri == uri) cached else null

    fun clear() {
        cached = null
        cachedUri = null
    }

    suspend fun load(context: Context, uri: String): ImageBitmap? {
        val app = context.applicationContext
        val image = if (uri.isBlank()) {
            runCatching { WallpaperBlur.loadPreview(app, 2) }.getOrNull()
                ?: withContext(Dispatchers.IO) { decodeBundled(app) }
        } else {
            withContext(Dispatchers.IO) { decodeSampled(app, uri)?.asImageBitmap() }
                ?: withContext(Dispatchers.IO) { decodeBundled(app) }
        }
        if (image != null) {
            cached = image
            cachedUri = uri
        }
        return image
    }

    /** Warm the cache in the background (called when the screen turns off). */
    fun preload(context: Context) {
        val app = context.applicationContext
        LockScreenPreferences.init(app)
        val uri = LockScreenPreferences.state.value.wallpaperUri
        scope.launch { load(app, uri) }
    }
}

/**
 * The picture behind the lock screen: the image the user picked, else the system wallpaper
 * (read through WallpaperManager, reloaded when it changes), else Hoisly's bundled wallpaper.
 * Starts from [LockWallpaperCache], so it is usually there in the first frame.
 */
@Composable
fun rememberLockWallpaper(uri: String): State<ImageBitmap?> {
    val context = LocalContext.current
    val version = rememberWallpaperVersion()
    val firstVersion = remember { version }
    return produceState<ImageBitmap?>(initialValue = LockWallpaperCache.peek(uri), uri, version) {
        val hit = LockWallpaperCache.peek(uri)
        if (hit != null && version == firstVersion) {
            value = hit
            return@produceState
        }
        value = LockWallpaperCache.load(context, uri)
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
