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
/**
 * How many times smaller than the screen the lock-screen wallpaper bitmap is. The glass shader MUST be told
 * the same number (GlassSource.sharpDownscale), otherwise it reads the bitmap with screen coordinates and
 * runs off its edge, which shows up as stretched green stripes.
 */
const val LOCK_WALLPAPER_DOWNSCALE = 2

object LockWallpaperCache {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var cachedUri: String? = null
    @Volatile private var cached: ImageBitmap? = null

    fun peek(uri: String): ImageBitmap? = if (cachedUri == uri) cached else null

    fun clear() {
        cached = null
        cachedUri = null
        // The Lock Screen's own wallpaper is small and is kept, so the next lock has it in the first frame.
    }

    suspend fun load(context: Context, uri: String): ImageBitmap? {
        // There is deliberately no Lock Screen wallpaper source. Always read the Home/System
        // wallpaper (FLAG_SYSTEM) so Lock Screen glass reveals the same single wallpaper.
        val app = context.applicationContext
        var image = withContext(Dispatchers.IO) { runCatching { WallpaperBlur.loadPreview(app, LOCK_WALLPAPER_DOWNSCALE) }.getOrNull() }
        // Some vendor builds (HiOS/Tecno) return nothing right after boot or screen-on. Retry once, then fall
        // back to the bundled wallpaper so the area behind the lifted lock sheet is never plain black.
        if (image == null) {
            kotlinx.coroutines.delay(250)
            image = withContext(Dispatchers.IO) { runCatching { WallpaperBlur.loadPreview(app, LOCK_WALLPAPER_DOWNSCALE) }.getOrNull() }
        }
        if (image == null) image = withContext(Dispatchers.IO) { loadBundled(app) }
        if (image != null) {
            cached = image
            cachedUri = ""
        }
        return image
    }

    /** Bundled wallpaper scaled to (screen / LOCK_WALLPAPER_DOWNSCALE), same size contract as the live preview. */
    private fun loadBundled(context: Context): ImageBitmap? = runCatching {
        val dm = context.resources.displayMetrics
        val w = (dm.widthPixels / LOCK_WALLPAPER_DOWNSCALE).coerceAtLeast(1)
        val h = (dm.heightPixels / LOCK_WALLPAPER_DOWNSCALE).coerceAtLeast(1)
        val src = BitmapFactory.decodeResource(context.resources, R.drawable.ios26_lock_wallpaper) ?: return@runCatching null
        // Center-crop to the screen ratio, then scale.
        val srcRatio = src.width.toFloat() / src.height
        val dstRatio = w.toFloat() / h
        val cw = if (srcRatio > dstRatio) (src.height * dstRatio).toInt() else src.width
        val ch = if (srcRatio > dstRatio) src.height else (src.width / dstRatio).toInt()
        val cropped = Bitmap.createBitmap(src, (src.width - cw) / 2, (src.height - ch) / 2, cw.coerceAtLeast(1), ch.coerceAtLeast(1))
        Bitmap.createScaledBitmap(cropped, w, h, true).asImageBitmap()
    }.getOrNull()

    /** Warm the cache in the background (called when the screen turns off). */
    fun preload(context: Context) {
        val app = context.applicationContext
        LockScreenPreferences.init(app)
        scope.launch { load(app, ""); runCatching { LockScreenOwnWallpaper.preload(app) } }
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
    return produceState<ImageBitmap?>(initialValue = LockWallpaperCache.peek(""), version) {
        val hit = LockWallpaperCache.peek("")
        if (hit != null && version == firstVersion) {
            value = hit
            return@produceState
        }
        value = LockWallpaperCache.load(context, "")
    }
}

