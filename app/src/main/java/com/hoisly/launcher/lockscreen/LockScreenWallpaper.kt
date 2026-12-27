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
const val LOCK_WALLPAPER_DOWNSCALE = 1 // resolusi layar penuh supaya kaca tajam (HD)

object LockWallpaperCache {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var cachedUri: String? = null
    @Volatile private var cached: ImageBitmap? = null
    /** The last REAL wallpaper that was read. Survives [clear], so a failed read after screen-on never shows a different picture. */
    @Volatile private var lastGood: ImageBitmap? = null
    /** WallpaperManager id of [lastGood]: while it is unchanged the picture is still the right one and is not read again. */
    @Volatile private var lastGoodId = -1

    fun peek(uri: String): ImageBitmap? = if (cachedUri == uri) cached else null

    fun clear() {
        // Only the "fresh" marker is dropped. The picture itself (about 2.5 MB) stays in [lastGood]: the next screen-on shows
        // it at once, and a re-read that fails on a vendor ROM right after waking can no longer swap it for the bundled
        // wallpaper (that swap is what made the glass look reset / different after the phone was switched off and on).
        cached = null
        cachedUri = null
    }

    /** What to show while a fresh read is still running or failed: the last real picture, if any. */
    fun fallback(): ImageBitmap? = lastGood

    /** Memory pressure: really let go of everything. */
    fun trim() {
        cached = null
        cachedUri = null
        lastGood = null
    }

    suspend fun load(context: Context, uri: String): ImageBitmap? {
        // There is deliberately no Lock Screen wallpaper source. Always read the Home/System
        // wallpaper (FLAG_SYSTEM) so Lock Screen glass reveals the same single wallpaper.
        val app = context.applicationContext
        var image = withContext(Dispatchers.IO) { runCatching { WallpaperBlur.loadPreview(app, LOCK_WALLPAPER_DOWNSCALE) }.getOrNull() }
        // Some vendor builds (HiOS/Tecno) return nothing right after boot or screen-on. Retry a few times with a growing
        // wait, then use the last real picture, and only as a very last resort the bundled wallpaper (never plain black).
        var wait = 250L
        var tries = 0
        while (image == null && tries < 3) {
            kotlinx.coroutines.delay(wait)
            wait *= 2
            tries++
            image = withContext(Dispatchers.IO) { runCatching { WallpaperBlur.loadPreview(app, LOCK_WALLPAPER_DOWNSCALE) }.getOrNull() }
        }
        if (image != null) {
            lastGood = image
            lastGoodId = WallpaperBlur.wallpaperId(app)
            cached = image
            cachedUri = ""
            return image
        }
        lastGood?.let { cached = it; cachedUri = ""; return it }
        // Bundled picture: shown, but NOT remembered as the real wallpaper, so the next read can still replace it.
        return withContext(Dispatchers.IO) { loadBundled(app) }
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
        scope.launch {
            // Same wallpaper as the last read: no need to decode it again on every screen-off (saves CPU / battery).
            val id = WallpaperBlur.wallpaperId(app)
            val good = lastGood
            if (good != null && id != -1 && id == lastGoodId) { cached = good; cachedUri = "" } else load(app, "")
            runCatching { LockScreenOwnWallpaper.preload(app) }
        }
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
    return produceState<ImageBitmap?>(initialValue = LockWallpaperCache.peek("") ?: LockWallpaperCache.fallback(), version) {
        val hit = LockWallpaperCache.peek("")
        if (hit != null && version == firstVersion) {
            value = hit
            return@produceState
        }
        value = LockWallpaperCache.load(context, "")
    }
}

