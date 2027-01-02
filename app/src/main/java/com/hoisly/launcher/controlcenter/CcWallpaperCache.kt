package com.hoisly.launcher.controlcenter

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.ImageBitmap
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.WallpaperBlur

/** Wallpaper CC disimpan di memori: dimuat sekali, dimuat ulang hanya kalau wallpaper berganti. */
object CcWallpaperCache {
    class Entry(val key: String, val source: GlassSource?, val full: ImageBitmap?, val blurred: ImageBitmap?)

    @Volatile var entry: Entry? = null
        private set

    @Volatile var liquid: Pair<GlassSource, LiquidBackdrop>? = null

    suspend fun load(context: Context, version: Any?, strength: Float): Entry {
        val custom = CcCustomBackground.version(context)
        // Kekuatan blur ikut kunci, supaya slider "Kekuatan blur" langsung membuat gambar baru.
        val key = "${WallpaperBlur.wallpaperId(context)}/$version/$custom/${(strength * 100).toInt()}"
        entry?.let { if (it.key == key && it.source?.sharp != null) return it }
        val own = if (custom != 0L) withContext(Dispatchers.IO) { CcCustomBackground.load(context) } else null
        val source = if (own != null) withContext(Dispatchers.Default) {
            runCatching { WallpaperBlur.fromScreenshot(own, WallpaperBlur.CC_BODY_RADIUS) }.getOrNull()
        } else WallpaperBlur.load(context, WallpaperBlur.loadPreview(context))
        val full = own?.asImageBitmap() ?: WallpaperBlur.loadFull(context)
        val blurred = withContext(Dispatchers.Default) {
            full?.let { image ->
                // 0% = latar tajam.
                if (strength <= 0.005f) image else runCatching {
                    val bitmap = image.asAndroidBitmap()
                    val soft = if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
                    CcOneShot.blur(soft, strength)
                }.getOrNull()
            }
        }
        val fresh = Entry(key, source, full, blurred)
        if (source != null && fresh.full != null) entry = fresh
        return fresh
    }
}
