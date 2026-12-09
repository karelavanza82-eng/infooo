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
    }

    suspend fun load(context: Context, uri: String): ImageBitmap? {
        // There is deliberately no Lock Screen wallpaper source. Always read the Home/System
        // wallpaper (FLAG_SYSTEM) so Lock Screen glass reveals the same single wallpaper.
        val app = context.applicationContext
        // Video live wallpaper active: the system cannot hand out a still of it, so use the stored first frame.
        val poster = if (VideoWallpaperStore.liveWallpaperActive(app)) VideoWallpaperStore.loadHomePoster(app, LOCK_WALLPAPER_DOWNSCALE) else null
        val image = poster ?: withContext(Dispatchers.IO) { WallpaperBlur.loadPreview(app, LOCK_WALLPAPER_DOWNSCALE) }
        if (image != null) {
            cached = image
            cachedUri = ""
        }
        return image
    }

    /** Warm the cache in the background (called when the screen turns off). */
    fun preload(context: Context) {
        val app = context.applicationContext
        LockScreenPreferences.init(app)
        scope.launch { load(app, "") }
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

