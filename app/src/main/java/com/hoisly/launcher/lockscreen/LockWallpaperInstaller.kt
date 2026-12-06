package com.hoisly.launcher.lockscreen

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.view.WindowManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Sets the wallpaper from inside Hoisly (Lock Screen menu) so Home Screen, Lock Screen and the depth layer all
 * share one picture with exactly the screen's proportions:
 *
 *  1. the picked image is center-cropped to the screen's aspect ratio (nothing is stretched or scrolled),
 *  2. that bitmap becomes the system wallpaper (Home + Lock),
 *  3. the old depth layer is removed automatically, and
 *  4. when "Depth effect otomatis" is on, the subject is cut out of the SAME bitmap, so the cut-out lines up
 *     pixel for pixel with the wallpaper behind it.
 */
object LockWallpaperInstaller {
    private const val FILE = "hoisly_lock_wallpaper"
    private const val KEY_AUTO_DEPTH = "auto_depth"
    private const val MAX_SOURCE_SIDE = 4096

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val busy = MutableStateFlow(false)
    val message = MutableStateFlow("")
    val autoDepth = MutableStateFlow(true)
    @Volatile private var initialized = false

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        autoDepth.value = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_DEPTH, true)
        initialized = true
    }

    fun setAutoDepth(context: Context, enabled: Boolean) {
        init(context)
        autoDepth.value = enabled
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_DEPTH, enabled).apply()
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
        message.value = "Memproses wallpaper…"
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
        val source = decode(app, uri) ?: return "Gagal membaca gambar itu."
        val wallpaper = cropToScreen(app, source)
        if (wallpaper !== source) source.recycle()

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

        if (!autoDepth.value) return "Wallpaper terpasang di Home dan Lock Screen."

        // 3. Cut the subject out of the very same bitmap.
        val cutout = SubjectCutout.cutout(wallpaper)
        if (cutout == null) {
            return "Wallpaper terpasang. Depth effect otomatis gagal (butuh Google Play Services dan internet untuk mengunduh model sekali). " +
                "Kamu masih bisa memilih PNG transparan secara manual."
        }
        val saved = LockSubjectLayer.save(app, cutout)
        return if (saved) "Wallpaper dan depth effect terpasang." else "Wallpaper terpasang, tetapi depth effect gagal disimpan."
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

/** Foreground cut-out through ML Kit subject segmentation (needs Google Play services). */
object SubjectCutout {
    /** A pixel is either subject (fully solid) or background (fully transparent): no soft edge. */
    private const val THRESHOLD = 0.5f

    suspend fun cutout(source: Bitmap): Bitmap? = withContext(Dispatchers.Main.immediate) {
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundConfidenceMask()
            .enableForegroundBitmap()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)
        val result = suspendCancellableCoroutine<com.google.mlkit.vision.segmentation.subject.SubjectSegmentationResult?> { cont ->
            segmenter.process(InputImage.fromBitmap(source, 0))
                .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
            cont.invokeOnCancellation { segmenter.close() }
        }
        segmenter.close()
        if (result == null) return@withContext null
        // Preferred: keep the wallpaper's own full-resolution pixels and only take the alpha from the confidence
        // mask, cut hard so the subject is fully solid.
        val mask = result.foregroundConfidenceMask
        val w = source.width
        val h = source.height
        if (mask != null && mask.capacity() >= w * h) {
            return@withContext runCatching {
                val pixels = IntArray(w * h)
                source.getPixels(pixels, 0, w, 0, 0, w, h)
                // Fog / mist at the foot of the subject is often scored as background, which lets the clock
                // show through it. Build the solid mask first, then close every gap so nothing is see-through.
                val solid = BooleanArray(w * h) { mask.get(it) >= 0.35f }
                SubjectSolidify.growFog(solid, pixels, w, h)
                SubjectSolidify.close(solid, w, h)
                for (i in 0 until w * h) {
                    val a = if (solid[i]) 255 else 0
                    pixels[i] = (pixels[i] and 0x00FFFFFF) or (a shl 24)
                }
                Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
            }.getOrNull()
        }
        // Fallback: ML Kit's own foreground bitmap, scaled to the wallpaper's size.
        val raw = result.foregroundBitmap ?: return@withContext null
        if (raw.width == w && raw.height == h) raw else Bitmap.createScaledBitmap(raw, w, h, true)
    }
}
