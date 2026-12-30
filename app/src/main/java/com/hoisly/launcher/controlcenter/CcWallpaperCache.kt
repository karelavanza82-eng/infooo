package com.hoisly.launcher.controlcenter

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.ImageBitmap
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.WallpaperBlur

/** Wallpaper CC disimpan di memori: dimuat sekali, dimuat ulang hanya kalau wallpaper berganti. */
object CcWallpaperCache {
    class Entry(val key: String, val source: GlassSource?, val full: ImageBitmap?, val blurred: ImageBitmap?)

    /** Wallpaper pengganti (mis. saat layar direkam) diburamkan setara slider "Kekuatan blur" 80%. */
    private const val FALLBACK_BLUR = 0.8f

    @Volatile var entry: Entry? = null
        private set

    @Volatile var liquid: Pair<GlassSource, LiquidBackdrop>? = null

    suspend fun load(context: Context, version: Any?): Entry {
        val key = "${WallpaperBlur.wallpaperId(context)}/$version"
        entry?.let { if (it.key == key && it.source?.sharp != null) return it }
        val source = WallpaperBlur.load(context, WallpaperBlur.loadPreview(context))
        val full = WallpaperBlur.loadFull(context)
        val blurred = withContext(Dispatchers.Default) {
            full?.let { image ->
                runCatching {
                    val bitmap = image.asAndroidBitmap()
                    val soft = if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
                    CcOneShot.blur(soft, FALLBACK_BLUR)
                }.getOrNull()
            }
        }
        val fresh = Entry(key, source, full, blurred)
        if (source != null && fresh.full != null) entry = fresh
        return fresh
    }
}
