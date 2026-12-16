package com.hoisly.launcher.lockscreen

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import com.hoisly.launcher.ui.glass.WallpaperBlur
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.hoisly.launcher.controlcenter.ControlCenterPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Saved "full" presets: one snapshot holds the lock screen, the Notification Center and the Control Center
 * (every stored setting of the three: clock size/colour/look, widgets, music + notification style, zones, tiles...).
 * The wallpaper is kept as a PNG next to the file; the PIN is NOT part of a snapshot. Stored privately as one small JSON file per preset.
 */
class LockSetupStore(context: Context) {
    // Outlives the picker, which closes as soon as a preset is tapped.
    private companion object { val io = CoroutineScope(SupervisorJob() + Dispatchers.IO) }

    private val app = context.applicationContext
    private val dir = File(app.filesDir, "lock_setups").apply { mkdirs() }
    private val meta get() = app.getSharedPreferences("hoisly_lock_setups_meta", Context.MODE_PRIVATE)

    data class Setup(val id: String, val name: String, val savedAt: Long)

    // Preference files that make up a snapshot. Keys listed in SKIP are device/personal and never copied.
    private val files = listOf("lock" to "hoisly_lockscreen", "nc" to "hoisly_notification_center", "cc" to "hoisly_control_center")
    private val skip = setOf("wallpaper_uri", "wallpaper", "pin_hash", "shizuku_lock")

    var activeId: String
        get() = meta.getString("active", "") ?: ""
        set(v) { meta.edit().putString("active", v).apply() }

    @Synchronized
    fun all(): List<Setup> = dir.listFiles { f -> f.extension == "setup" }.orEmpty().mapNotNull { f ->
        runCatching { JSONObject(f.readText()).let { Setup(it.getString("id"), it.getString("name"), it.optLong("savedAt")) } }.getOrNull()
    }.sortedByDescending { it.savedAt }

    private fun snapshot(): JSONObject {
        val root = JSONObject()
        files.forEach { (tag, file) ->
            val out = JSONObject()
            app.getSharedPreferences(file, Context.MODE_PRIVATE).all.forEach { (k, v) ->
                if (k in skip || v == null) return@forEach
                val e = JSONObject()
                when (v) {
                    is Boolean -> e.put("t", "b").put("v", v)
                    is Int -> e.put("t", "i").put("v", v)
                    is Long -> e.put("t", "l").put("v", v)
                    is Float -> e.put("t", "f").put("v", v.toDouble())
                    is String -> e.put("t", "s").put("v", v)
                    is Set<*> -> e.put("t", "ss").put("v", JSONArray(v.map { it.toString() }))
                    else -> return@forEach
                }
                out.put(k, e)
            }
            root.put(tag, out)
        }
        return root
    }

    /** Copies the current system wallpaper next to the preset. Live or unreadable wallpapers are not kept. */
    private fun saveWallpaper(id: String) {
        io.launch {
            runCatching {
                val out = File(dir, "$id.png")
                val image = if (WallpaperManager.getInstance(app).wallpaperInfo != null) null else WallpaperBlur.loadFull(app)
                if (image == null) out.delete() else {
                    val tmp = File(dir, "$id.tmp")
                    tmp.outputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
                    tmp.renameTo(out)
                }
            }
        }
    }

    /** Puts the preset's wallpaper back. This is the system wallpaper, so Home changes with it. */
    private fun applyWallpaper(id: String) {
        val file = File(dir, "$id.png")
        if (!file.isFile) return
        io.launch {
            runCatching { file.inputStream().use { WallpaperManager.getInstance(app).setStream(it, null, true, WallpaperManager.FLAG_SYSTEM) } }
        }
    }

    /** Saves the CURRENT look as a new preset (or overwrites [id] when given, keeping its name). */
    @Synchronized
    fun save(name: String, id: String? = null): Setup {
        val old = id?.let { File(dir, "$it.setup") }?.takeIf { it.isFile }?.let { runCatching { JSONObject(it.readText()) }.getOrNull() }
        val sid = id ?: UUID.randomUUID().toString()
        val nm = (old?.optString("name")?.takeIf { it.isNotBlank() } ?: name).trim().take(40).ifBlank { "Preset" }
        val now = System.currentTimeMillis()
        val json = snapshot().put("id", sid).put("name", nm).put("savedAt", now)
        File(dir, "$sid.setup").writeText(json.toString())
        activeId = sid
        saveWallpaper(sid)
        return Setup(sid, nm, now)
    }

    @Synchronized
    fun delete(id: String) { File(dir, "$id.setup").delete(); File(dir, "$id.png").delete(); if (activeId == id) activeId = "" }

    @Synchronized
    fun rename(id: String, name: String) {
        val f = File(dir, "$id.setup")
        runCatching { f.writeText(JSONObject(f.readText()).put("name", name.trim().take(40).ifBlank { "Preset" }).toString()) }
    }

    /** Writes the snapshot back into the three preference files and makes the live objects re-read them. */
    @Synchronized
    fun apply(id: String): Boolean {
        val json = runCatching { JSONObject(File(dir, "$id.setup").readText()) }.getOrNull() ?: return false
        files.forEach { (tag, file) ->
            val data = json.optJSONObject(tag) ?: return@forEach
            val ed = app.getSharedPreferences(file, Context.MODE_PRIVATE).edit()
            data.keys().forEach { k ->
                val e = data.getJSONObject(k)
                when (e.getString("t")) {
                    "b" -> ed.putBoolean(k, e.getBoolean("v"))
                    "i" -> ed.putInt(k, e.getInt("v"))
                    "l" -> ed.putLong(k, e.getLong("v"))
                    "f" -> ed.putFloat(k, e.getDouble("v").toFloat())
                    "s" -> ed.putString(k, e.getString("v"))
                    "ss" -> ed.putStringSet(k, e.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() })
                }
            }
            ed.apply()
        }
        LockScreenPreferences.reload(app)
        NotificationCenterPreferences.reload(app)
        ControlCenterPreferences.reload(app)
        activeId = id
        applyWallpaper(id)
        return true
    }
}
