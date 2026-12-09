package com.hoisly.launcher.controlcenter

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.net.Uri
import android.util.LruCache
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections
import java.util.concurrent.Executors

/**
 * Finds cover art for a media session even when the player is not an "official" music app.
 *
 * Order: bitmap in the metadata, then (in the background) a picture behind one of the metadata URIs,
 * then a YouTube thumbnail built from a video id found in the metadata, and finally the
 * notification's large icon (handled by the caller). Remote pictures are only fetched over https,
 * capped in size, cached in memory and never written to disk.
 */
object MediaArt {
    private const val MAX_BYTES = 4 * 1024 * 1024
    private const val MAX_EDGE = 512
    private const val TIMEOUT_MS = 5_000

    private val cache = LruCache<String, Bitmap>(12)
    private val inFlight: MutableSet<String> = Collections.synchronizedSet(HashSet())
    private val failed: MutableSet<String> = Collections.synchronizedSet(HashSet())
    private val io = Executors.newFixedThreadPool(2)

    private val youtubeId = Regex("""(?:youtube(?:-nocookie)?\.com/(?:watch\?(?:.*&)?v=|embed/|shorts/|live/)|youtu\.be/|ytimg\.com/vi(?:_webp)?/)([A-Za-z0-9_-]{11})""")

    /** A bitmap the player put straight into the metadata, if any. */
    fun embedded(md: MediaMetadata): Bitmap? = runCatching {
        md.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
    }.getOrNull()

    /** Every picture address worth trying, best first. */
    fun candidates(md: MediaMetadata): List<String> {
        val keys = listOf(
            MediaMetadata.METADATA_KEY_ART_URI,
            MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
        )
        val out = LinkedHashSet<String>()
        val texts = ArrayList<String>()
        for (k in keys) runCatching { md.getString(k) }.getOrNull()?.takeIf { it.isNotBlank() }?.let { out += it; texts += it }
        for (k in listOf(MediaMetadata.METADATA_KEY_MEDIA_URI, MediaMetadata.METADATA_KEY_MEDIA_ID)) {
            runCatching { md.getString(k) }.getOrNull()?.takeIf { it.isNotBlank() }?.let { texts += it }
        }
        // YouTube: a watch link or a bare 11-character id in the media id gives a public thumbnail.
        for (t in texts) {
            val id = youtubeId.find(t)?.groupValues?.get(1)
                ?: t.takeIf { it.length == 11 && it.all { c -> c.isLetterOrDigit() || c == '_' || c == '-' } }
            if (id != null) { out += "https://i.ytimg.com/vi/$id/hqdefault.jpg"; break }
        }
        return out.toList()
    }

    /**
     * A cached remote picture for [md], or null. When none is cached yet the candidates are fetched on
     * a worker thread and [onLoaded] is called (on that thread) once one arrives.
     */
    fun remote(md: MediaMetadata, onLoaded: () -> Unit): Bitmap? {
        val urls = candidates(md)
        if (urls.isEmpty()) return null
        for (u in urls) cache.get(u)?.let { return it }
        val todo = urls.filter { it !in failed && inFlight.add(it) }
        if (todo.isEmpty()) return null
        io.execute {
            var found = false
            for (u in urls) {
                if (u !in todo) continue
                val bmp = runCatching { fetch(u) }.getOrNull()
                inFlight.remove(u)
                if (bmp != null) { cache.put(u, bmp); found = true; break } else failed += u
            }
            todo.forEach { inFlight.remove(it) }
            if (found) onLoaded()
        }
        return null
    }

    private fun fetch(raw: String): Bitmap? {
        val uri = Uri.parse(raw)
        val url = when (uri.scheme?.lowercase()) {
            "https" -> raw
            "http" -> "https" + raw.substring(4)
            else -> return null
        }
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "Mozilla/5.0")
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val buffer = ByteArrayOutputStream()
            conn.inputStream.use { input ->
                val chunk = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(chunk)
                    if (n < 0) break
                    buffer.write(chunk, 0, n)
                    if (buffer.size() > MAX_BYTES) return null
                }
            }
            val bytes = buffer.toByteArray()
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_EDGE) sample *= 2
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return null
            return squareCrop(decoded)
        } finally {
            conn.disconnect()
        }
    }

    /** YouTube thumbnails are 16:9 with black bars; cut a centred square so they read like album art. */
    private fun squareCrop(src: Bitmap): Bitmap {
        val ratio = src.width.toFloat() / src.height
        if (ratio < 1.2f && ratio > 0.83f) return src
        val side = minOf(src.width, src.height)
        // 4:3 thumbnails (hqdefault) carry letterbox bars at the top and bottom: trim them first.
        val trimmedH = if (ratio in 1.2f..1.45f) (src.height * 0.75f).toInt().coerceAtLeast(1) else src.height
        val top = (src.height - trimmedH) / 2
        val s = minOf(side, trimmedH)
        val x = (src.width - s) / 2
        val y = top + (trimmedH - s) / 2
        return Bitmap.createBitmap(src, x.coerceAtLeast(0), y.coerceAtLeast(0), s, s)
    }
}
