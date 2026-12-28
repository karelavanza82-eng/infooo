package com.hoisly.launcher.ui.glass

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.core.content.edit
import com.hoisly.launcher.R
import java.io.File
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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

    private const val KEY_USER_ID = "user_wallpaper_id"
    private const val USER_FILE = "user_wallpaper.png"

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

    /**
     * Sets a picture the user picked inside Hoisly and keeps our own copy of it, so Liquid glass needs no permission.
     * The copy is cropped to the screen shape first, so what the glass samples matches what the system shows.
     * Blocking: call it from a worker thread.
     */
    fun setFromUser(context: Context, uri: Uri): Boolean = runCatching {
        val app = context.applicationContext
        val screen = app.resources.displayMetrics
        val source = ImageDecoder.createSource(app.contentResolver, uri)
        // ImageDecoder applies the photo's rotation; software memory so it can be cropped and saved.
        val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val fill = max(screen.widthPixels.toFloat() / info.size.width, screen.heightPixels.toFloat() / info.size.height)
            if (fill < 1f) decoder.setTargetSize(ceil(info.size.width * fill).toInt(), ceil(info.size.height * fill).toInt())
        }
        val aspect = screen.widthPixels.toFloat() / screen.heightPixels
        val w = min(decoded.width, (decoded.height * aspect).roundToInt()).coerceAtLeast(1)
        val h = min(decoded.height, (decoded.width / aspect).roundToInt()).coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(decoded, (decoded.width - w) / 2, (decoded.height - h) / 2, w, h)
        val id = WallpaperManager.getInstance(app).setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM)
        check(id > 0)
        remember(app, bitmap)
    }.getOrDefault(false)

    /**
     * Call right after Hoisly has set [bitmap] as the system wallpaper, from any screen, so glass can keep
     * reading it without permission. Blocking: call it from a worker thread.
     */
    fun remember(context: Context, bitmap: Bitmap): Boolean = runCatching {
        val app = context.applicationContext
        val id = WallpaperManager.getInstance(app).getWallpaperId(WallpaperManager.FLAG_SYSTEM)
        val temp = File.createTempFile("wallpaper", ".tmp", app.filesDir)
        temp.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        check(temp.renameTo(File(app.filesDir, USER_FILE)))
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt(KEY_USER_ID, id) }
        true
    }.getOrDefault(false)

    /** The user's own pick, but only while it is still the system wallpaper. */
    private fun userDrawableIfCurrent(context: Context): Drawable? = runCatching {
        val app = context.applicationContext
        val saved = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_USER_ID, Int.MIN_VALUE)
        if (saved == Int.MIN_VALUE) return@runCatching null
        if (WallpaperManager.getInstance(app).getWallpaperId(WallpaperManager.FLAG_SYSTEM) != saved) return@runCatching null
        val bitmap = BitmapFactory.decodeFile(File(app.filesDir, USER_FILE).path) ?: return@runCatching null
        BitmapDrawable(app.resources, bitmap)
    }.getOrNull()

    /** Whichever picture Hoisly itself set and is still showing. */
    fun ownDrawableIfCurrent(context: Context): Drawable? = userDrawableIfCurrent(context) ?: drawableIfCurrent(context)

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
