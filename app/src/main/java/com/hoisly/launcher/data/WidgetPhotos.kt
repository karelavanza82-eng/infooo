package com.hoisly.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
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

/** Images chosen for photo widgets, one file per widget in the app's private storage. */
object WidgetPhotos {
    // Keep decoded photos in memory while Smart Stack pages move in/out of composition.
    // This prevents a blank/placeholder frame and repeated disk decoding during fast swipes.
    private val bitmapCache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun file(context: Context, widgetId: String): File =
        File(context.filesDir, "widgets/${widgetId.replace(Regex("[^A-Za-z0-9._-]"), "_")}.jpg")

    /** Copies a picked image (downscaled) for [widgetId]. Returns false if it can't be read. */
    suspend fun import(context: Context, widgetId: String, image: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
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
            if (saved) bitmapCache.put(widgetId, bitmap)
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
    }
}
