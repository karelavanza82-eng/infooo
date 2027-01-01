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
import com.hoisly.launcher.lockscreen.LockScreenOwnWallpaper
import com.hoisly.launcher.lockscreen.LockScreenPreferences
import com.hoisly.launcher.lockscreen.LockSubjectLayer
import java.io.File
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Keeps a copy of a wallpaper set from inside Hoisly, so Liquid glass can read it without a permission.
 * A fresh install also gets Hoisly's default wallpaper once (see [installDefaultOnce]).
 */
object FactoryWallpaper {
    private const val PREFS = "factory_wallpaper"
    private const val KEY_ID = "wallpaper_id"
    private const val KEY_BLOOM_ID = "bloom_id"
    private const val KEY_BLOOM_OWN = "bloom_own_version"
    private const val KEY_REMOVED = "builtin_removed"

    private const val KEY_USER_ID = "user_wallpaper_id"
    private const val USER_FILE = "user_wallpaper.png"

    /**
     * Sekali saja: kalau wallpaper bawaan lama (bunga / garis-garis) masih terpasang, kembalikan ke wallpaper
     * bawaan HP. Wallpaper pilihan pengguna tidak disentuh.
     */
    fun removeBuiltIn(context: Context) {
        runCatching {
            val app = context.applicationContext
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (prefs.getBoolean(KEY_REMOVED, false)) return
            // Salinan bunga khusus lock screen (dipasang lewat geser di mode edit).
            LockScreenOwnWallpaper.init(app)
            val own = LockScreenOwnWallpaper.version.value
            if (own != 0L && own == prefs.getLong(KEY_BLOOM_OWN, -1L)) LockScreenOwnWallpaper.remove(app)
            val manager = WallpaperManager.getInstance(app)
            val id = manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
            val builtIn = (prefs.contains(KEY_ID) && id == prefs.getInt(KEY_ID, -1)) ||
                (prefs.contains(KEY_BLOOM_ID) && id == prefs.getInt(KEY_BLOOM_ID, -1))
            if (builtIn) {
                var flags = WallpaperManager.FLAG_SYSTEM
                if (prefs.contains(KEY_BLOOM_OWN)) flags = flags or WallpaperManager.FLAG_LOCK
                manager.clear(flags)
                File(app.filesDir, USER_FILE).delete()
            }
            prefs.edit { putBoolean(KEY_REMOVED, true) }
        }
    }

    private const val KEY_DEFAULT_DONE = "default_wallpaper_done"

    /**
     * Hanya untuk pemasangan BARU: pasang wallpaper bawaan Hoisly ke Home dan lock screen (Notification Center ikut
     * wallpaper yang sama). Update di atas versi lama tidak menyentuh wallpaper. Panggil dari thread latar.
     */
    fun installDefaultOnce(context: Context) {
        runCatching {
            val app = context.applicationContext
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (prefs.getBoolean(KEY_DEFAULT_DONE, false)) {
                upgradeDefaultWallpaper(app)
                return
            }
            val info = app.packageManager.getPackageInfo(app.packageName, 0)
            if (info.firstInstallTime != info.lastUpdateTime) {
                prefs.edit { putBoolean(KEY_DEFAULT_DONE, true) }
                upgradeDefaultWallpaper(app)
                return
            }
            installDefault(app)
            prefs.edit { putBoolean(KEY_DEFAULT_DONE, true).putBoolean("default_wallpaper_v3", true) }
        }.onFailure { android.util.Log.w("Hoisly", "default wallpaper failed", it) }
    }

    /** Pasang wallpaper bawaan ke Home + lock screen beserta depth effect-nya. */
    private fun installDefault(app: Context) {
            val bounds = app.getSystemService(android.view.WindowManager::class.java).maximumWindowMetrics.bounds
            val sw = min(bounds.width(), bounds.height())
            val sh = max(bounds.width(), bounds.height())
            val src = BitmapFactory.decodeResource(
                app.resources, com.hoisly.launcher.R.drawable.hoisly_default_wallpaper,
                BitmapFactory.Options().apply { inScaled = false },
            )
            val aspect = sw.toFloat() / sh
            val w = min(src.width, (src.height * aspect).roundToInt()).coerceAtLeast(1)
            val h = min(src.height, (src.width / aspect).roundToInt()).coerceAtLeast(1)
            val cut = Bitmap.createBitmap(src, (src.width - w) / 2, (src.height - h) / 2, w, h)
            val bitmap = Bitmap.createScaledBitmap(cut, sw, sh, true)
            val manager = WallpaperManager.getInstance(app)
            check(manager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM) > 0)
            remember(app, bitmap)
            // Terpisah: sebagian HP menolak FLAG_LOCK, Home tetap harus terpasang.
            runCatching { manager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_LOCK) }
            installDefaultDepth(app, src, (src.width - w) / 2, (src.height - h) / 2, w, h, sw, sh, bitmap)
    }

    /**
     * Sekali saja setelah update: kalau wallpaper bawaan LAMA masih terpasang, ganti dengan yang baru (plus depth).
     * Wallpaper pilihan pengguna tidak disentuh.
     */
    private fun upgradeDefaultWallpaper(app: Context) {
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean("default_wallpaper_v3", false)) return
        val current = (userDrawableIfCurrent(app) as? BitmapDrawable)?.bitmap
        if (current != null) {
            val old = BitmapFactory.decodeResource(
                app.resources, com.hoisly.launcher.R.drawable.hoisly_old_wallpaper,
                BitmapFactory.Options().apply { inScaled = false },
            )
            val aspect = current.width.toFloat() / current.height
            val w = min(old.width, (old.height * aspect).roundToInt()).coerceAtLeast(1)
            val h = min(old.height, (old.width / aspect).roundToInt()).coerceAtLeast(1)
            val cut = Bitmap.createBitmap(old, (old.width - w) / 2, (old.height - h) / 2, w, h)
            val shown = Bitmap.createScaledBitmap(cut, current.width, current.height, true)
            if (LockSubjectLayer.samePicture(LockSubjectLayer.fingerprint(current), LockSubjectLayer.fingerprint(shown))) {
                installDefault(app)
            }
        }
        prefs.edit { putBoolean("default_wallpaper_v3", true) }
    }

    /**
     * Tepi atas gelombang wallpaper bawaan, diukur dari piksel gambar (1282 x 2576):
     * nilai y x 10, tiap 8 piksel ke samping, titik terakhir di tepi kanan. Di bawahnya menutupi jam.
     */
    private val DEPTH_EDGE = intArrayOf(
        11236, 11072, 10911, 10794, 10717, 10642, 10565, 10488, 10435, 10402, 10369, 10335, 10303, 10272, 10241,
        10207, 10197, 10184, 10169, 10156, 10145, 10135, 10127, 10120, 10115, 10110, 10106, 10101, 10102, 10106,
        10109, 10111, 10115, 10121, 10128, 10136, 10144, 10152, 10159, 10166, 10173, 10186, 10199, 10212, 10226,
        10241, 10256, 10271, 10286, 10301, 10317, 10334, 10351, 10368, 10385, 10402, 10423, 10443, 10462, 10482,
        10501, 10521, 10541, 10562, 10584, 10605, 10625, 10646, 10667, 10689, 10711, 10736, 10762, 10787, 10811,
        10836, 10860, 10884, 10909, 10933, 10957, 10983, 11009, 11035, 11060, 11085, 11110, 11135, 11160, 11184,
        11207, 11230, 11252, 11273, 11296, 11320, 11338, 11357, 11377, 11397, 11417, 11436, 11455, 11474, 11492,
        11508, 11524, 11539, 11554, 11570, 11586, 11595, 11605, 11615, 11625, 11635, 11645, 11655, 11664, 11672,
        11680, 11687, 11693, 11699, 11706, 11713, 11709, 11703, 11697, 11691, 11686, 11683, 11680, 11671, 11655,
        11640, 11624, 11607, 11590, 11574, 11559, 11528, 11496, 11463, 11430, 11397, 11367, 11316, 11257, 11198,
        11136, 11071, 11003, 10912, 10801, 10686, 10569, 10417, 10246, 10045, 9766, 9731,
    )

    /** Depth effect siap pakai untuk wallpaper bawaan (ML Kit tidak mengenali gelombang abstrak sebagai subjek). */
    private fun installDefaultDepth(app: Context, src: Bitmap, x: Int, y: Int, w: Int, h: Int, sw: Int, sh: Int, shown: Bitmap) {
        runCatching {
            val cut = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            val kx = src.width / 1282f
            val ky = src.height / 2576f
            val path = android.graphics.Path().apply {
                moveTo(0f, DEPTH_EDGE[0] / 10f * ky)
                DEPTH_EDGE.forEachIndexed { i, v -> lineTo(minOf(i * 8f, 1281f) * kx, v / 10f * ky) }
                lineTo(src.width.toFloat(), DEPTH_EDGE.last() / 10f * ky)
                lineTo(src.width.toFloat(), src.height.toFloat())
                lineTo(0f, src.height.toFloat())
                close()
            }
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.BitmapShader(src, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
            }
            android.graphics.Canvas(cut).drawPath(path, paint)
            val layer = Bitmap.createScaledBitmap(Bitmap.createBitmap(cut, x, y, w, h), sw, sh, true)
            kotlinx.coroutines.runBlocking {
                LockSubjectLayer.save(app, layer, LockSubjectLayer.fingerprint(shown))
            }
            LockScreenPreferences.update(app) { it.copy(clockDepth = true) }
        }.onFailure { android.util.Log.w("Hoisly", "default depth failed", it) }
    }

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
    fun ownDrawableIfCurrent(context: Context): Drawable? = userDrawableIfCurrent(context)
}
