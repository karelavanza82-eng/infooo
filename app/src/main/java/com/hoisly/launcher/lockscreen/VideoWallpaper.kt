package com.hoisly.launcher.lockscreen

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Video wallpapers. Two independent slots:
 *  - [Slot.NOTIFICATION_CENTER]: only the Notification Center (its photo stays as poster / glass source).
 *  - [Slot.HOME]: Home + Lock Screen. Home plays through [HoislyVideoWallpaperService] (a live wallpaper);
 *    Hoisly's own Lock Screen draws the same video on top of the poster.
 *
 * The video is copied into the app's private files. A still frame is always kept next to it ("poster") so the
 * glass shaders, blur and unlock animation keep working with a normal bitmap.
 */
object VideoWallpaperStore {
    enum class Slot(val videoFile: String, val posterFile: String) {
        NOTIFICATION_CENTER("nc_wallpaper_video.mp4", "nc_wallpaper_video_poster.jpg"),
        HOME("home_wallpaper_video.mp4", "home_wallpaper_video_poster.jpg"),
    }

    private val versions = mapOf(
        Slot.NOTIFICATION_CENTER to MutableStateFlow(0L),
        Slot.HOME to MutableStateFlow(0L),
    )

    /** Changes whenever the video of [slot] is replaced or removed. */
    fun version(slot: Slot): MutableStateFlow<Long> = versions.getValue(slot)

    fun file(context: Context, slot: Slot) = File(context.applicationContext.filesDir, slot.videoFile)
    fun poster(context: Context, slot: Slot) = File(context.applicationContext.filesDir, slot.posterFile)
    fun exists(context: Context, slot: Slot) = file(context, slot).let { it.exists() && it.length() > 0L }

    /** True when the picked item is a video (checked by MIME type, then by file extension). */
    fun isVideo(context: Context, uri: Uri): Boolean {
        val type = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
        if (type.startsWith("video/")) return true
        if (type.startsWith("image/")) return false
        val s = uri.toString().lowercase()
        return listOf(".mp4", ".mkv", ".webm", ".3gp", ".mov").any { s.contains(it) }
    }

    /**
     * Copies the video of [uri] into the slot and returns its first frame (full size, not yet cropped),
     * or null when the file cannot be read. The caller crops / stores the poster.
     */
    suspend fun importVideo(context: Context, uri: Uri, slot: Slot): Bitmap? = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        runCatching {
            val target = file(app, slot)
            val tmp = File(target.parentFile, slot.videoFile + ".tmp")
            app.contentResolver.openInputStream(uri)?.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                ?: return@runCatching null
            val frame = firstFrame(tmp)
            if (frame == null) { tmp.delete(); return@runCatching null }
            target.delete()
            if (!tmp.renameTo(target)) { tmp.copyTo(target, overwrite = true); tmp.delete() }
            frame
        }.getOrNull()
    }

    /** Stores the already-cropped still frame next to the video and announces the change. */
    suspend fun savePoster(context: Context, slot: Slot, bitmap: Bitmap) = withContext(Dispatchers.IO) {
        runCatching {
            poster(context, slot).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        }
        version(slot).value = System.currentTimeMillis()
    }

    fun remove(context: Context, slot: Slot) {
        runCatching { file(context, slot).delete() }
        runCatching { poster(context, slot).delete() }
        version(slot).value = System.currentTimeMillis()
    }

    private fun firstFrame(file: File): Bitmap? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.absolutePath)
            r.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: r.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { r.release() }
        }
    }

    /** True while Hoisly's video live wallpaper is the active system wallpaper. */
    fun liveWallpaperActive(context: Context): Boolean = runCatching {
        WallpaperManager.getInstance(context.applicationContext).wallpaperInfo?.packageName == context.packageName
    }.getOrDefault(false)

    /** The Home poster at 1/[downscale] of the screen, for the Lock Screen glass; null when there is no Home video. */
    suspend fun loadHomePoster(context: Context, downscale: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val f = poster(context, Slot.HOME)
        if (!f.exists() || !exists(context, Slot.HOME)) return@withContext null
        runCatching {
            val bounds = context.getSystemService(android.view.WindowManager::class.java).maximumWindowMetrics.bounds
            val w = (minOf(bounds.width(), bounds.height()) / downscale).coerceAtLeast(1)
            val h = (maxOf(bounds.width(), bounds.height()) / downscale).coerceAtLeast(1)
            val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(f)) { d, _, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                d.setTargetSize(w, h)
            }
            (if (bmp.config == Bitmap.Config.ARGB_8888) bmp else bmp.copy(Bitmap.Config.ARGB_8888, false)).asImageBitmap()
        }.getOrNull()
    }
}

/** The Notification Center video file when one is picked ([version] > 0), else null. */
@Composable
fun rememberNotificationCenterVideo(version: Long): File? {
    val context = LocalContext.current
    val stamp by VideoWallpaperStore.version(VideoWallpaperStore.Slot.NOTIFICATION_CENTER).collectAsState()
    return remember(version, stamp) {
        if (version > 0L && VideoWallpaperStore.exists(context, VideoWallpaperStore.Slot.NOTIFICATION_CENTER))
            VideoWallpaperStore.file(context, VideoWallpaperStore.Slot.NOTIFICATION_CENTER) else null
    }
}

/** The Home / Lock video file while it is really the system (live) wallpaper, else null (the poster is shown instead). */
@Composable
fun rememberHomeVideo(): File? {
    val context = LocalContext.current
    val stamp by VideoWallpaperStore.version(VideoWallpaperStore.Slot.HOME).collectAsState()
    return remember(stamp) {
        if (VideoWallpaperStore.exists(context, VideoWallpaperStore.Slot.HOME) && VideoWallpaperStore.liveWallpaperActive(context))
            VideoWallpaperStore.file(context, VideoWallpaperStore.Slot.HOME) else null
    }
}

/**
 * Looping, silent, centre-cropped video that fills its box. Pauses while the screen is not in the foreground and
 * releases the player when it leaves the composition.
 */
@Composable
fun VideoWallpaperLayer(file: File, modifier: Modifier = Modifier) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val holder = remember(file.absolutePath) { VideoHolder(file) }
    DisposableEffect(holder, lifecycle) {
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> holder.resume()
                Lifecycle.Event.ON_STOP -> holder.pause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            holder.release()
        }
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                isOpaque = false
                holder.attach(this)
            }
        },
    )
}

private class VideoHolder(private val file: File) : TextureView.SurfaceTextureListener {
    private var view: TextureView? = null
    private var surface: Surface? = null
    private var player: MediaPlayer? = null
    private var videoW = 0
    private var videoH = 0
    private var wantPlay = true

    fun attach(v: TextureView) {
        view = v
        v.surfaceTextureListener = this
        if (v.isAvailable) v.surfaceTexture?.let { start(it) }
    }

    private fun start(texture: SurfaceTexture) {
        release(keepView = true)
        val s = Surface(texture)
        surface = s
        player = runCatching {
            MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setSurface(s)
                isLooping = true
                setVolume(0f, 0f)
                setOnVideoSizeChangedListener { _, w, h -> videoW = w; videoH = h; fit() }
                setOnPreparedListener { mp -> if (wantPlay) mp.start() }
                setOnErrorListener { _, _, _ -> true } // keep the poster instead of crashing
                prepareAsync()
            }
        }.getOrNull()
    }

    /** Centre-crop: the TextureView stretches the video to its box, so scale the stretch back and overflow the box. */
    private fun fit() {
        val v = view ?: return
        val vw = v.width.toFloat()
        val vh = v.height.toFloat()
        if (vw <= 0f || vh <= 0f || videoW <= 0 || videoH <= 0) return
        val videoAspect = videoW.toFloat() / videoH
        val viewAspect = vw / vh
        val sx: Float
        val sy: Float
        if (videoAspect > viewAspect) { sx = videoAspect / viewAspect; sy = 1f } else { sx = 1f; sy = viewAspect / videoAspect }
        v.setTransform(Matrix().apply { setScale(sx, sy, vw / 2f, vh / 2f) })
    }

    fun pause() { wantPlay = false; runCatching { player?.takeIf { it.isPlaying }?.pause() } }
    fun resume() { wantPlay = true; runCatching { player?.takeIf { !it.isPlaying }?.start() } }

    fun release(keepView: Boolean = false) {
        runCatching { player?.release() }
        player = null
        runCatching { surface?.release() }
        surface = null
        if (!keepView) { view?.surfaceTextureListener = null; view = null }
    }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) = start(st)
    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) = fit()
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean { release(keepView = true); return true }
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
}
