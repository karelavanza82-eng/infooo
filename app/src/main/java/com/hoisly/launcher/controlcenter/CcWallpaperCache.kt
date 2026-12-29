package com.hoisly.launcher.controlcenter

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.WallpaperBlur

/** Wallpaper CC disimpan di memori: dimuat sekali, dimuat ulang hanya kalau wallpaper berganti. */
object CcWallpaperCache {
    class Entry(val key: String, val source: GlassSource?, val full: ImageBitmap?)

    @Volatile var entry: Entry? = null
        private set

    @Volatile var liquid: Pair<GlassSource, LiquidBackdrop>? = null

    suspend fun load(context: Context, version: Any?): Entry {
        val key = "${WallpaperBlur.wallpaperId(context)}/$version"
        entry?.let { if (it.key == key && it.source?.sharp != null) return it }
        val source = WallpaperBlur.load(context, WallpaperBlur.loadPreview(context))
        val fresh = Entry(key, source, WallpaperBlur.loadFull(context))
        if (source != null && fresh.full != null) entry = fresh
        return fresh
    }
}
