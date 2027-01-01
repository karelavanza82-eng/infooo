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
            if (prefs.getBoolean(KEY_DEFAULT_DONE, false)) return
            val info = app.packageManager.getPackageInfo(app.packageName, 0)
            if (info.firstInstallTime != info.lastUpdateTime) {
                prefs.edit { putBoolean(KEY_DEFAULT_DONE, true) }
                return
            }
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
            prefs.edit { putBoolean(KEY_DEFAULT_DONE, true) }
        }.onFailure { android.util.Log.w("Hoisly", "default wallpaper failed", it) }
    }

    /** Tepi atas gelombang pada wallpaper bawaan (piksel gambar asli 1186 x 2576); di bawahnya menutupi jam. */
    private val DEPTH_EDGE = intArrayOf(
        0,1232, 20,1199, 40,1177, 60,1161, 80,1150, 100,1142, 120,1136, 140,1132, 160,1129, 180,1128, 200,1127, 220,1127, 240,1128, 260,1130, 280,1132, 300,1134, 320,1137, 340,1141, 360,1145, 380,1148, 400,1153, 420,1158, 440,1162, 460,1167, 480,1173, 500,1179, 520,1184, 540,1190, 560,1196, 580,1202, 600,1209, 620,1215, 640,1221, 660,1228, 680,1233, 700,1239, 720,1244, 740,1249, 760,1254, 780,1258, 800,1261, 820,1264, 840,1267, 860,1270, 880,1272, 900,1274, 920,1274, 940,1274, 960,1274, 980,1272, 1000,1270, 1020,1265, 1040,1259, 1060,1252, 1080,1242, 1100,1229, 1120,1212, 1140,1189, 1160,1161, 1180,1113, 1186,1087,
    )

    /** Depth effect siap pakai untuk wallpaper bawaan (ML Kit tidak mengenali gelombang abstrak sebagai subjek). */
    private fun installDefaultDepth(app: Context, src: Bitmap, x: Int, y: Int, w: Int, h: Int, sw: Int, sh: Int, shown: Bitmap) {
        runCatching {
            val cut = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            val kx = src.width / 1186f
            val ky = src.height / 2576f
            val path = android.graphics.Path().apply {
                moveTo(0f, (DEPTH_EDGE[1] + 2.5f) * ky)
                for (i in DEPTH_EDGE.indices step 2) lineTo(DEPTH_EDGE[i] * kx, (DEPTH_EDGE[i + 1] + 2.5f) * ky)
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
