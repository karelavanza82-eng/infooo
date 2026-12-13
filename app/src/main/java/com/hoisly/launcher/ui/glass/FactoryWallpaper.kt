package com.hoisly.launcher.ui.glass

import android.app.WallpaperManager
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.core.content.edit
import com.hoisly.launcher.R

/**
 * Factory wallpaper, like a new iPhone: when the first-run setup finishes, Hoisly sets its own wallpaper and keeps
 * a copy of the image inside the app. Liquid glass needs the wallpaper pixels; reading the system wallpaper needs a
 * permission, but THIS picture is ours, so while it is still the wallpaper the glass renders at once, with no
 * permission. When the user picks another wallpaper the id no longer matches and the normal route takes over.
 */
object FactoryWallpaper {
    private const val PREFS = "factory_wallpaper"
    private const val KEY_ID = "wallpaper_id"
    private const val RES = R.drawable.onboarding_wallpaper

    /** Sets the factory wallpaper once. Returns true when it was applied. */
    fun apply(context: Context): Boolean = runCatching {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.contains(KEY_ID)) return@runCatching false          // already done: never overwrite a later choice
        val manager = WallpaperManager.getInstance(app)
        val bitmap = BitmapFactory.decodeResource(app.resources, RES) ?: return@runCatching false
        manager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM)
        val id = manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
        prefs.edit { putInt(KEY_ID, id) }
        true
    }.getOrDefault(false)

    /** The bundled picture, but only while the factory wallpaper is still the system wallpaper. */
    fun drawableIfCurrent(context: Context): Drawable? = runCatching {
        val app = context.applicationContext
        val saved = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_ID, Int.MIN_VALUE)
        if (saved == Int.MIN_VALUE) return@runCatching null
        val now = WallpaperManager.getInstance(app).getWallpaperId(WallpaperManager.FLAG_SYSTEM)
        if (now != saved) return@runCatching null
        BitmapDrawable(app.resources, BitmapFactory.decodeResource(app.resources, RES) ?: return@runCatching null)
    }.getOrNull()
}
