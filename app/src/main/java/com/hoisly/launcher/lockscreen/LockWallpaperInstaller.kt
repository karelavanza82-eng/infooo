package com.hoisly.launcher.lockscreen

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.view.WindowManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Sets the wallpaper from inside Hoisly (Lock Screen menu) so Home Screen, Lock Screen and the depth layer all
 * share one picture with exactly the screen's proportions:
 *
 *  1. the picked image is center-cropped to the screen's aspect ratio (nothing is stretched or scrolled),
 *  2. that bitmap becomes the system wallpaper (Home + Lock),
 *  3. the old depth layer is removed automatically (a transparent PNG can still be picked by hand).
 */
object LockWallpaperInstaller {
    private const val FILE = "hoisly_lock_wallpaper"
    private const val MAX_SOURCE_SIDE = 4096

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val busy = MutableStateFlow(false)
    val message = MutableStateFlow("")
    @Volatile private var initialized = false

    @Synchronized
    fun init(context: Context) {
        initialized = true
    }

    /** Runs [install] in a process-wide scope, so leaving the settings screen does not cancel it. */
    fun installAsync(context: Context, uri: Uri) {
        val app = context.applicationContext
        if (busy.value) return
        scope.launch { install(app, uri) }
    }

    suspend fun install(context: Context, uri: Uri) {
        val app = context.applicationContext
        init(app)
        busy.value = true
        message.value = "Memproses wallpaper (video bisa agak lama)…"
        try {
            val result = withContext(Dispatchers.IO) { process(app, uri) }
            message.value = result
        } catch (t: Throwable) {
            message.value = "Gagal memasang wallpaper: ${t.message ?: t.javaClass.simpleName}"
        } finally {
            busy.value = false
        }
    }

    private suspend fun process(app: Context, uri: Uri): String {
        val isVideo = VideoWallpaperStore.isVideo(app, uri)
        val source = (if (isVideo) VideoWallpaperStore.importVideo(app, uri, VideoWallpaperStore.Slot.HOME) else decode(app, uri))
            ?: return if (isVideo) "Gagal membaca video itu." else "Gagal membaca gambar itu."
        val wallpaper = cropToScreen(app, source)
        if (wallpaper !== source) source.recycle()

        if (isVideo) {
            VideoWallpaperStore.savePoster(app, VideoWallpaperStore.Slot.HOME, wallpaper)
            LockSubjectLayer.remove(app)
            LockWallpaperCache.clear()
            // Already our live wallpaper: the service reloads the new clip by itself.
            if (VideoWallpaperStore.liveWallpaperActive(app)) return "Video wallpaper diganti di Home dan Lock Screen."
            // Still frame first, so nothing looks wrong if the live wallpaper is not confirmed.
            runCatching { WallpaperManager.getInstance(app).setBitmap(wallpaper, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK) }
            val opened = openLiveWallpaperChooser(app)
            return if (opened) "Video siap. Di layar yang terbuka, ketuk \"Setel wallpaper\" lalu pilih Home dan Lock Screen."
            else "Video tersimpan, tapi layar pemilih live wallpaper tidak bisa dibuka. Pilih \"Hoisly Video Wallpaper\" lewat pengaturan wallpaper HP."
        }
        // A photo replaces any earlier video (setBitmap also ends the live wallpaper).
        VideoWallpaperStore.remove(app, VideoWallpaperStore.Slot.HOME)

        // 1. Wallpaper for Home + Lock. Some ROMs refuse FLAG_LOCK; then Home only (Hoisly's lock screen
        //    reads the Home wallpaper anyway).
        val manager = WallpaperManager.getInstance(app)
        val bothOk = runCatching {
            manager.setBitmap(wallpaper, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
        }.isSuccess
        if (!bothOk) {
            val homeOk = runCatching {
                manager.setBitmap(wallpaper, null, true, WallpaperManager.FLAG_SYSTEM)
            }.isSuccess
            if (!homeOk) return "Sistem menolak pemasangan wallpaper."
        }

        // 2. The old cut-out belongs to the old picture: drop it automatically.
        LockSubjectLayer.remove(app)
        LockWallpaperCache.clear()

        return "Wallpaper terpasang di Home dan Lock Screen."
    }

    private fun openLiveWallpaperChooser(app: Context): Boolean = runCatching {
        val i = android.content.Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
            .putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                android.content.ComponentName(app, HoislyVideoWallpaperService::class.java),
            )
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        app.startActivity(i)
        true
    }.getOrDefault(false)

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

    /** Center-crops [src] to the screen's aspect ratio and shrinks it to at most the screen's resolution. */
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
        val x = (src.width - cw) / 2
        val y = (src.height - ch) / 2
        var out = Bitmap.createBitmap(src, x, y, cw, ch)
        if (out.width > sw) {
            val scaled = Bitmap.createScaledBitmap(out, sw, (sw / target).roundToInt().coerceAtLeast(1), true)
            if (scaled !== out) out.recycle()
            out = scaled
        }
        return if (out.config == Bitmap.Config.ARGB_8888) out else out.copy(Bitmap.Config.ARGB_8888, false)
    }
}

