package com.hoisly.launcher.data

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.ParcelFileDescriptor
import com.hoisly.launcher.ui.glass.FactoryWallpaper
import java.io.File

/** Menyalin dan memasang wallpaper Home untuk preset dan tema. Panggil dari thread latar. */
internal object WallpaperSnapshot {
    /** false = wallpaper tidak bisa dibaca (wallpaper bergerak, atau izin "Semua file" belum diberikan). */
    fun save(context: Context, out: File): Boolean = runCatching {
        val manager = WallpaperManager.getInstance(context)
        if (manager.wallpaperInfo != null) return@runCatching false
        out.parentFile?.mkdirs()
        // 1) Salinan milik Hoisly (wallpaper yang dipasang dari Hoisly): tidak butuh izin.
        val own = runCatching { FactoryWallpaper.ownDrawableIfCurrent(context) }.getOrNull()
        if (own != null && write(own, out)) return@runCatching true
        // 2) File asli sistem.
        val copied = runCatching {
            manager.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)?.let { descriptor ->
                ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { input -> out.outputStream().use { input.copyTo(it) } }
                out.length() > 0
            } ?: false
        }.getOrDefault(false)
        if (copied) return@runCatching true
        // 3) Drawable dari sistem.
        manager.drawable?.let { write(it, out) } ?: false
    }.getOrDefault(false)

    private fun write(drawable: Drawable, out: File): Boolean {
        val bitmap = (drawable as? BitmapDrawable)?.bitmap ?: return false
        return out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    fun apply(context: Context, file: File): Boolean = runCatching {
        val manager = WallpaperManager.getInstance(context)
        runCatching {
            file.inputStream().use { manager.setStream(it, null, true, WallpaperManager.FLAG_SYSTEM) }
        }.getOrThrow()
        // Terpisah: sebagian HP menolak FLAG_LOCK, Home tetap harus terpasang.
        runCatching { file.inputStream().use { manager.setStream(it, null, true, WallpaperManager.FLAG_LOCK) } }
        BitmapFactory.decodeFile(file.path)?.let { FactoryWallpaper.remember(context, it) }
        true
    }.getOrDefault(false)
}
