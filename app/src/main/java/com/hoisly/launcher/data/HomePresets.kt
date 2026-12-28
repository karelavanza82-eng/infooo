package com.hoisly.launcher.data

import android.app.WallpaperManager
import android.content.Context
import android.os.ParcelFileDescriptor
import com.hoisly.launcher.settings.LauncherSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Process-wide preset manager used by the Control Center (Focus pill -> preset list).
 * It uses the same [HomeSetupStore] as the settings screen, so a preset saved here shows up there and vice versa.
 * A preset keeps EVERYTHING: home layout (icons, widgets, dock, pages), launcher settings (icon pack, glass...),
 * widget photos, custom icons and the wallpaper.
 */
object HomePresets {
    sealed class Result {
        data class Ok(val message: String) : Result()
        data class Fail(val message: String) : Result()
    }

    private val _presets = MutableStateFlow<List<HomeSetupStore.Setup>>(emptyList())
    val presets: StateFlow<List<HomeSetupStore.Setup>> = _presets

    private val _activeId = MutableStateFlow<String?>(null)
    /** The preset applied or saved last, shown as "On" in the list. Null when none (or it was deleted). */
    val activeId: StateFlow<String?> = _activeId

    private const val PREFS = "hoisly_home_presets"
    private const val KEY_ACTIVE = "active_id"

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun store(ctx: Context) = HomeSetupStore(ctx.applicationContext)
    private fun grid(ctx: Context) = LayoutStore(ctx.applicationContext).legacyGrid()

    /** Reloads the list from disk. Safe to call from any thread. */
    suspend fun refresh(ctx: Context) = withContext(Dispatchers.IO) {
        val app = ctx.applicationContext
        val all = store(app).all(grid(app))
        _presets.value = all
        val stored = prefs(app).getString(KEY_ACTIVE, null)
        _activeId.value = stored?.takeIf { id -> all.any { it.id == id } }
    }

    private fun setActive(ctx: Context, id: String?) {
        prefs(ctx).edit().apply { if (id == null) remove(KEY_ACTIVE) else putString(KEY_ACTIVE, id) }.commit()
        _activeId.value = id
    }

    /** First free "preset N" style name, used as the default in the name box. */
    fun suggestName(): String {
        val names = _presets.value.map { it.name.lowercase() }.toSet()
        var n = _presets.value.size + 1
        while ("preset $n" in names) n++
        return "preset $n"
    }

    private fun snapshotWallpaper(ctx: Context): File? = runCatching {
        val manager = WallpaperManager.getInstance(ctx)
        if (manager.wallpaperInfo != null) return@runCatching null
        val descriptor = manager.getWallpaperFile(WallpaperManager.FLAG_SYSTEM) ?: return@runCatching null
        val out = File(ctx.cacheDir, "preset_wallpaper_cc.tmp")
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { input -> out.outputStream().use { input.copyTo(it) } }
        out.takeIf { it.length() > 0 }
    }.getOrNull()

    private fun applyWallpaper(ctx: Context, file: File): Boolean = runCatching {
        val manager = WallpaperManager.getInstance(ctx)
        runCatching {
            file.inputStream().use { manager.setStream(it, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK) }
        }.getOrElse {
            file.inputStream().use { manager.setStream(it, null, true, WallpaperManager.FLAG_SYSTEM) }
        }
        android.graphics.BitmapFactory.decodeFile(file.path)?.let { com.hoisly.launcher.ui.glass.FactoryWallpaper.remember(ctx, it) }
        true
    }.getOrDefault(false)

    /**
     * Saves the Home as it is right now under [name]. A name that already exists is overwritten (that is "update").
     * After writing, the preset is read back from disk and checked, so "saved" is only reported when it really is.
     */
    suspend fun saveCurrent(ctx: Context, name: String): Result = withContext(Dispatchers.IO) {
        val app = ctx.applicationContext
        val clean = name.trim().take(40)
        if (clean.isEmpty()) return@withContext Result.Fail("Nama preset kosong.")
        runCatching {
            val repo = LayoutRepository.get(app)
            val layout = repo.load() ?: return@runCatching Result.Fail("Home belum siap. Buka Home sekali lalu coba lagi.")
            val settings = LauncherSettings.get(app)
            val wallpaper = snapshotWallpaper(app)
            try {
                val saved = store(app).save(clean, layout, grid(app), null, settings.exportValues(), null, wallpaper)
                val written = saved.firstOrNull { it.name.equals(clean, ignoreCase = true) }
                    ?: return@runCatching Result.Fail("Preset tidak ditemukan setelah disimpan.")
                if (!written.isFull) return@runCatching Result.Fail("Pengaturan preset gagal tersimpan.")
                _presets.value = saved
                setActive(app, written.id)
                Result.Ok(
                    if (written.hasWallpaper) "Tersimpan: layout, widget + warna, ikon, wallpaper, lockscreen, status bar, dan Control Center."
                    else "Tersimpan, tapi wallpaper tidak bisa dibaca (live wallpaper atau izin belum diberikan).",
                )
            } finally {
                wallpaper?.delete()
            }
        }.getOrElse { Result.Fail("Gagal menyimpan: ${it.message ?: "kesalahan tidak diketahui"}") }
    }

    /** Applies a preset: pictures first, then settings, then wallpaper, and the layout last. */
    suspend fun apply(ctx: Context, id: String): Result {
        val app = ctx.applicationContext
        val setup = withContext(Dispatchers.IO) { store(app).all(grid(app)).firstOrNull { it.id == id } }
            ?: return Result.Fail("Preset tidak ditemukan.")
        return runCatching {
            if (setup.isFull) {
                withContext(Dispatchers.IO) { store(app).restoreAssets(setup.id) }
                WidgetPhotos.clearCache()
                check(LauncherSettings.get(app).applyPreset(setup.settings.orEmpty())) { "settings" }
            }
            val wallpaperPath = setup.wallpaperPath
            if (wallpaperPath != null) {
                withContext(Dispatchers.IO) { applyWallpaper(app, File(wallpaperPath)) }
            }
            LayoutRepository.get(app).update(setup.layout)
            setActive(app, setup.id)
            Result.Ok("\"${setup.name}\" diterapkan.") as Result
        }.getOrElse { Result.Fail("Gagal menerapkan \"${setup.name}\".") }
    }

    suspend fun rename(ctx: Context, id: String, newName: String): Result = withContext(Dispatchers.IO) {
        val app = ctx.applicationContext
        val ok = runCatching { store(app).rename(id, newName, grid(app)) }.getOrDefault(false)
        if (ok) { _presets.value = store(app).all(grid(app)); Result.Ok("Nama diganti.") }
        else Result.Fail("Nama kosong atau sudah dipakai preset lain.")
    }

    suspend fun delete(ctx: Context, id: String): Result = withContext(Dispatchers.IO) {
        val app = ctx.applicationContext
        runCatching {
            _presets.value = store(app).delete(id, grid(app))
            if (_activeId.value == id) setActive(app, null)
            Result.Ok("Preset dihapus.") as Result
        }.getOrElse { Result.Fail("Gagal menghapus preset.") }
    }
}
