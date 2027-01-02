package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The Lock Screen's OWN wallpaper. It is separate from the Home / System wallpaper (and from the Notification Center's):
 * the picture is center-cropped to the screen's proportions and kept in the app's private files.
 * While none is picked the Lock Screen keeps using the system wallpaper.
 */
object LockScreenOwnWallpaper {
    private const val FILE = "lockscreen_own_wallpaper.jpg"
    private const val MAX_SOURCE_SIDE = 4096

    @Volatile private var cache: Pair<Long, ImageBitmap>? = null

    /** 0 = no own wallpaper; otherwise a stamp that changes whenever the picture changes. */
    val version = MutableStateFlow(0L)

    fun init(context: Context) {
        val f = file(context)
        val v = if (f.exists()) f.lastModified().coerceAtLeast(1L) else 0L
        if (version.value != v) version.value = v
    }

    fun peek(version: Long): ImageBitmap? = cache?.takeIf { it.first == version }?.second

    /** Warm the cache (called when the screen turns off) so the first frame already has the picture. */
    suspend fun preload(context: Context) {
        init(context)
        val v = version.value
        if (v > 0L) load(context, v)
    }

    fun clearCache() { cache = null }

    private fun file(context: Context) = File(context.applicationContext.filesDir, FILE)

    /** Decodes [uri], crops it to the screen and stores it. Returns the new version stamp (> 0) or null when it failed. */
    suspend fun save(context: Context, uri: Uri): Long? = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        runCatching {
            val source = decode(app, uri) ?: return@runCatching null
            val cropped = cropToScreen(app, source)
            if (cropped !== source) source.recycle()
            file(app).outputStream().use { cropped.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            cache = null
            init(app)
            version.value
        }.getOrNull()
    }

    /** Wallpaper bawaan Hoisly sebagai wallpaper lock screen (dipakai preset baru). */
    fun saveDefault(context: Context) {
        val app = context.applicationContext
        runCatching {
            val source = android.graphics.BitmapFactory.decodeResource(
                app.resources, com.hoisly.launcher.R.drawable.hoisly_default_wallpaper,
                android.graphics.BitmapFactory.Options().apply { inScaled = false },
            )
            val cropped = cropToScreen(app, source)
            if (cropped !== source) source.recycle()
            file(app).outputStream().use { cropped.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            cache = null
            init(app)
        }
    }

    fun remove(context: Context) {
        runCatching { file(context).delete() }
        cache = null
        version.value = 0L
    }

    fun exists(context: Context): Boolean = file(context).exists()

    /** The stored picture at the size the glass shader expects (screen / [LOCK_WALLPAPER_DOWNSCALE]), or null. */
    suspend fun load(context: Context, version: Long): ImageBitmap? = withContext(Dispatchers.IO) {
        if (version <= 0L) return@withContext null
        cache?.let { if (it.first == version) return@withContext it.second }
        val app = context.applicationContext
        val f = file(app)
        if (!f.exists()) return@withContext null
        runCatching {
            val src = ImageDecoder.createSource(f)
            val (sw, sh) = screenSize(app)
            val tw = (sw / LOCK_WALLPAPER_DOWNSCALE).coerceAtLeast(1)
            val th = (sh / LOCK_WALLPAPER_DOWNSCALE).coerceAtLeast(1)
            val bmp = ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSize(tw, th)
            }
            val out = if (bmp.config == Bitmap.Config.ARGB_8888) bmp else bmp.copy(Bitmap.Config.ARGB_8888, false)
            val image = out.asImageBitmap()
            cache = version to image
            image
        }.getOrNull()
    }

    private fun decode(context: Context, uri: Uri): Bitmap? = runCatching {
        val src = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = max(info.size.width, info.size.height)
            if (longest > MAX_SOURCE_SIDE) {
                val k = MAX_SOURCE_SIDE.toFloat() / longest
                decoder.setTargetSize((info.size.width * k).roundToInt(), (info.size.height * k).roundToInt())
            }
        }
    }.getOrNull()

    /** Portrait pixel size of the whole screen. */
    private fun screenSize(context: Context): Pair<Int, Int> {
        val bounds = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        return min(bounds.width(), bounds.height()) to max(bounds.width(), bounds.height())
    }

    private fun cropToScreen(context: Context, src: Bitmap): Bitmap {
        val (sw, sh) = screenSize(context)
        val target = sw.toFloat() / sh
        val aspect = src.width.toFloat() / src.height
        val cw: Int
        val ch: Int
        if (aspect > target) {
            ch = src.height
            cw = (ch * target).roundToInt().coerceIn(1, src.width)
        } else {
            cw = src.width
            ch = (cw / target).roundToInt().coerceIn(1, src.height)
        }
        var out = Bitmap.createBitmap(src, (src.width - cw) / 2, (src.height - ch) / 2, cw, ch)
        if (out.width > sw) {
            val scaled = Bitmap.createScaledBitmap(out, sw, (sw / target).roundToInt().coerceAtLeast(1), true)
            if (scaled !== out) out.recycle()
            out = scaled
        }
        return if (out.config == Bitmap.Config.ARGB_8888) out else out.copy(Bitmap.Config.ARGB_8888, false)
    }
}

/**
 * The picture behind the Lock Screen: its own wallpaper when one was picked, otherwise the system wallpaper.
 * Only the Lock Screen uses this; the Notification Center and Home keep their own sources.
 */
@Composable
fun rememberLockScreenWallpaper(): State<ImageBitmap?> {
    val context = LocalContext.current
    remember { LockScreenOwnWallpaper.init(context) }
    val system by rememberLockWallpaper("")
    val version by LockScreenOwnWallpaper.version.collectAsState()
    val own = produceState<ImageBitmap?>(initialValue = LockScreenOwnWallpaper.peek(version), version) {
        value = if (version > 0L) LockScreenOwnWallpaper.load(context, version) else null
    }
    val current = if (version > 0L) (own.value ?: system) else system
    if (!HoislyWaves.active) HoislyWaves.shown = current
    return rememberUpdatedState(HoislyWaves.live?.first ?: current)
}
