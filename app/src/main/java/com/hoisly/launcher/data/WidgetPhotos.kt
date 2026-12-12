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
    private val bitmapCache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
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
            val saved = target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            if (saved) {
                bitmapCache.put(widgetId, bitmap)
                video(context, widgetId).delete()
            }
            saved
        }.getOrDefault(false)
    }

    /** The decoded photo if it is already in memory (no disk, no suspension): lets a card draw it on its first frame. */
    fun cached(widgetId: String): Bitmap? = bitmapCache.get(widgetId)

    suspend fun load(context: Context, widgetId: String): Bitmap? = withContext(Dispatchers.IO) {
        bitmapCache.get(widgetId) ?: file(context, widgetId).takeIf { it.exists() }?.let { image ->
            BitmapFactory.decodeFile(image.path)?.also { bitmapCache.put(widgetId, it) }
        }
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
