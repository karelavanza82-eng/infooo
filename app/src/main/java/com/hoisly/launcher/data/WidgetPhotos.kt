package com.hoisly.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/** Longest side of a stored widget photo, in px: sharp on a large widget, small on disk. */
private const val PHOTO_MAX_SIDE = 1080

/** Largest video a widget accepts (it is copied into the app's storage). */
private const val VIDEO_MAX_BYTES = 100L * 1024 * 1024

/** Images chosen for photo widgets, one file per widget in the app's private storage. */
object WidgetPhotos {
    // Keep decoded photos in memory while Smart Stack pages move in/out of composition.
    // This prevents a blank/placeholder frame and repeated disk decoding during fast swipes.
    // 16 MB held only ~3 photos of 1080 px, so with many photo widgets every swipe decoded from disk again (stutter).
    // Now a share of the app's memory (32..96 MB); photos are decoded as hardware bitmaps (GPU memory, no upload on 1st frame).
    private val cacheBytes: Int =
        (Runtime.getRuntime().maxMemory() / 6).coerceIn(32L * 1024 * 1024, 96L * 1024 * 1024).toInt()
    private val bitmapCache = object : LruCache<String, Bitmap>(cacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun file(context: Context, widgetId: String): File =
        File(context.filesDir, "widgets/${widgetId.replace(Regex("[^A-Za-z0-9._-]"), "_")}.jpg")

    /** The video of a photo widget, when a video was picked; [file] then holds its first frame as the poster. */
    fun video(context: Context, widgetId: String): File =
        File(file(context, widgetId).path.removeSuffix(".jpg") + ".mp4")

    private fun importVideo(context: Context, widgetId: String, uri: Uri): Boolean {
        val target = video(context, widgetId)
        target.parentFile?.mkdirs()
        val temp = File(target.path + ".tmp")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > VIDEO_MAX_BYTES) return false
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return false
            val retriever = MediaMetadataRetriever()
            val frame = try {
                retriever.setDataSource(temp.path)
                retriever.getFrameAtTime(0L)
            } finally {
                retriever.release()
            } ?: return false
            val factor = (PHOTO_MAX_SIDE.toFloat() / max(frame.width, frame.height)).coerceAtMost(1f)
            val poster = Bitmap.createScaledBitmap(
                frame, (frame.width * factor).toInt().coerceAtLeast(1), (frame.height * factor).toInt().coerceAtLeast(1), true,
            )
            // A video frame is always opaque. Without this the ARGB bitmap reports hasAlpha() and the widget treated the
            // video as a transparent cut-out: no rounded corners, fitted (not filled) with black bars at the sides.
            runCatching { poster.setHasAlpha(false) }
            if (!temp.renameTo(target)) return false
            val saved = file(context, widgetId).outputStream().use { poster.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            if (saved) bitmapCache.put(widgetId, poster)
            return saved
        } finally {
            temp.delete()
        }
    }

    /** Copies a picked image (downscaled) or video for [widgetId]. Returns false if it can't be read. */
    suspend fun import(context: Context, widgetId: String, image: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (context.contentResolver.getType(image)?.startsWith("video/") == true) {
                return@runCatching importVideo(context, widgetId, image)
            }
            val source = ImageDecoder.createSource(context.contentResolver, image)
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > PHOTO_MAX_SIDE) {
                    val factor = PHOTO_MAX_SIDE.toFloat() / longest
                    decoder.setTargetSize((info.size.width * factor).toInt(), (info.size.height * factor).toInt())
                }
            }
            val target = file(context, widgetId)
            target.parentFile?.mkdirs()
            // A picture with really transparent pixels keeps them: it is stored as PNG (in the same file, decoders go by the
            // content, not the name), so the widget can draw it with no card around it. Everything else stays a small JPEG.
            val transparent = bitmap.hasAlpha() && hasTransparentPixels(bitmap)
            if (!transparent && bitmap.hasAlpha()) runCatching { bitmap.setHasAlpha(false) }
            val saved = target.outputStream().use {
                if (transparent) bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) else bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)
            }
            if (saved) {
                bitmapCache.put(widgetId, bitmap)
                video(context, widgetId).delete()
            }
            saved
        }.getOrDefault(false)
    }

    /** True when some sampled pixel is clearly see-through (an opaque PNG is stored as JPEG). */
    private fun hasTransparentPixels(bitmap: Bitmap): Boolean =
        hasClearPixel(bitmap.width, bitmap.height) { x, y -> bitmap.getPixel(x, y) ushr 24 }

    /** The decoded photo if it is already in memory (no disk, no suspension): lets a card draw it on its first frame. */
    fun cached(widgetId: String): Bitmap? = bitmapCache.get(widgetId)

    suspend fun load(context: Context, widgetId: String): Bitmap? = withContext(Dispatchers.IO) {
        bitmapCache.get(widgetId) ?: file(context, widgetId).takeIf { it.exists() }?.let { image ->
            decodeForDisplay(image)?.also { bitmapCache.put(widgetId, it) }
        }
    }

    /** Hardware bitmap when possible (fast to draw, off the Java heap); plain decode as a fallback. */
    private fun decodeForDisplay(image: File): Bitmap? = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(image)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_HARDWARE
            val longest = max(info.size.width, info.size.height)
            if (longest > PHOTO_MAX_SIDE) {
                val factor = PHOTO_MAX_SIDE.toFloat() / longest
                decoder.setTargetSize((info.size.width * factor).toInt(), (info.size.height * factor).toInt())
            }
        }
    } catch (_: Throwable) {
        BitmapFactory.decodeFile(image.path)
    }

    /**
     * Counts how often the photo files were replaced on disk (a preset was applied). Photo widgets use it as a key,
     * because the widget id and photo stamp of two presets can be identical while the picture is not.
     */
    var generation by mutableIntStateOf(0)
        private set

    /** Forget every decoded photo (after a preset replaced the photo files on disk). */
    fun clearCache() {
        bitmapCache.evictAll()
        generation++
    }

    fun delete(context: Context, widgetId: String) {
        bitmapCache.remove(widgetId)
        file(context, widgetId).delete()
        video(context, widgetId).delete()
    }
}

/** Samples a 48 x 48 grid (edges included) and reports whether any [alphaAt] value is clearly below opaque. */
internal fun hasClearPixel(width: Int, height: Int, alphaAt: (x: Int, y: Int) -> Int): Boolean {
    if (width <= 0 || height <= 0) return false
    val steps = 48
    for (iy in 0 until steps) for (ix in 0 until steps) {
        if (alphaAt((ix * (width - 1)) / (steps - 1), (iy * (height - 1)) / (steps - 1)) < 250) return true
    }
    return false
}
