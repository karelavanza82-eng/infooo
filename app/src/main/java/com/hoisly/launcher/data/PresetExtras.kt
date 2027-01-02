package com.hoisly.launcher.data

import com.hoisly.launcher.controlcenter.CcCustom
import com.hoisly.launcher.controlcenter.TileLayoutStore
import com.hoisly.launcher.lockscreen.CustomClockFont
import com.hoisly.launcher.lockscreen.ClockGlassParams
import com.hoisly.launcher.lockscreen.LockShortcutEdit
import com.hoisly.launcher.lockscreen.LockWidgetSlotsPrefs
import android.content.Context
import com.hoisly.launcher.controlcenter.ControlCenterPreferences
import com.hoisly.launcher.lockscreen.LockScreenOwnWallpaper
import com.hoisly.launcher.settings.LauncherSettings
import com.hoisly.launcher.lockscreen.LockScreenPreferences
import com.hoisly.launcher.lockscreen.LockSubjectLayer
import com.hoisly.launcher.lockscreen.NotificationCenterPreferences
import com.hoisly.launcher.lockscreen.NotificationCenterSubject
import com.hoisly.launcher.statusbar.StatusBarStore
import com.hoisly.launcher.ui.icon.LabelColor
import com.hoisly.launcher.ui.widgets.WidgetColors
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Everything a preset keeps besides the home layout and launcher settings: widget colours, Lock Screen,
 * Notification Center, status bar, Control Center and their pictures. The PIN and permissions are never copied.
 */
internal object PresetExtras {
    private val PREFS = listOf(
        "widget_colors", "app_tiles", "hoisly_lockscreen", "hoisly_notification_center", 
        "hoisly_control_center", "tiles_ios", "cc_custom", "vitro_cc_v9", "bold_clock_widget", "digital_clock_widget",
        "hoisly_iscreen_widgets", "hoisly_custom_badges",
        "hoisly_label_color", // warna teks Hoisly (otomatis / putih / hitam)
        // Widget lock screen, pintasan, efek 3D, geometri + kaca jam.
        "hoisly1_widget_slots", "hoisly_widgets", "lock_shortcut_edit", "lock3d",
        "hoisly_clock_geometry", "hoisly_clock_glass_v6",
    )
    private val FILES = listOf(
        "lockscreen_own_wallpaper.jpg", "lock_subject_layer.png", "lock_subject_layer.key",
        "notification_center_wallpaper.jpg", "notification_center_subject.png",
        "lock_custom_font", "cc_custom_bg.jpg",
    )

    fun save(context: Context, dir: File, prefNames: List<String> = PREFS, fileNames: List<String> = FILES) {
        dir.deleteRecursively()
        dir.mkdirs()
        val all = JSONObject()
        for (name in prefNames) {
            val entries = JSONObject()
            context.getSharedPreferences(name, Context.MODE_PRIVATE).all.forEach { (key, value) ->
                val type = when (value) {
                    is Boolean -> "b"
                    is Int -> "i"
                    is Long -> "l"
                    is Float -> "f"
                    is String -> "s"
                    is Set<*> -> "set"
                    else -> return@forEach
                }
                val stored: Any = if (value is Set<*>) JSONArray(value.toList()) else value.toString()
                entries.put(key, JSONArray().put(type).put(stored))
            }
            all.put(name, entries)
        }
        File(dir, "prefs.json").writeText(all.toString())
        // Which apps have a custom icon; without this list the shared icon files would be ignored.
        File(dir, "custom_icons.json").writeText(JSONArray(LauncherSettings.get(context).state.value.customIcons.keys.toList()).toString())
        fileNames.forEach { name ->
            File(context.filesDir, name).takeIf { it.isFile }?.copyTo(File(dir, name), overwrite = true)
        }
    }

    /** Does nothing for presets saved before extras existed. */
    fun restore(
        context: Context, dir: File, keepMissing: Boolean = false,
        prefNames: List<String> = PREFS, fileNames: List<String> = FILES,
    ) {
        val json = File(dir, "prefs.json")
        if (!json.isFile) return
        val all = JSONObject(json.readText())
        for (name in prefNames) {
            val entries = all.optJSONObject(name) ?: continue
            val target = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            // Saklar dan gestur Control Center adalah pengaturan HP ini, bukan bagian tema.
            val own = if (name == "hoisly_control_center") target.all.filterKeys { it == "cc_enabled" || it.startsWith("recents_") } else emptyMap()
            val editor = target.edit().clear()
            entries.keys().forEach { key ->
                val pair = entries.getJSONArray(key)
                when (pair.getString(0)) {
                    "b" -> editor.putBoolean(key, pair.getString(1).toBoolean())
                    "i" -> editor.putInt(key, pair.getString(1).toInt())
                    "l" -> editor.putLong(key, pair.getString(1).toLong())
                    "f" -> editor.putFloat(key, pair.getString(1).toFloat())
                    "s" -> editor.putString(key, pair.getString(1))
                    "set" -> pair.getJSONArray(1).let { a -> editor.putStringSet(key, (0 until a.length()).map { a.getString(it) }.toSet()) }
                }
            }
            own.forEach { (key, value) ->
                when (value) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Float -> editor.putFloat(key, value)
                }
            }
            if (name == "hoisly_control_center") {
                // Yang belum pernah diatur di HP ini tetap bawaan, bukan nilai dari tema.
                (listOf("cc_enabled") + entries.keys().asSequence().filter { it.startsWith("recents_") }).filter { it !in own }.forEach { editor.remove(it) }
            }
            editor.commit()
        }
        fileNames.forEach { name ->
            val from = File(dir, name)
            val to = File(context.filesDir, name)
            if (from.isFile) {
                from.copyTo(to, overwrite = true)
                to.setLastModified(System.currentTimeMillis())
            } else if (!keepMissing && name != "lock_custom_font" && name != "cc_custom_bg.jpg") to.delete() // font impor jangan hilang karena preset lama
        }
        // A new stamp, so the Notification Center does not keep showing its cached picture.
        val nc = context.getSharedPreferences("hoisly_notification_center", Context.MODE_PRIVATE)
        if (nc.getLong("wallpaper_version_v1", 0L) > 0L) nc.edit().putLong("wallpaper_version_v1", System.currentTimeMillis()).commit()

        File(dir, "custom_icons.json").takeIf { it.isFile }?.let { file ->
            val launcher = LauncherSettings.get(context)
            val keys = JSONArray(file.readText())
            for (i in 0 until keys.length()) {
                val key = keys.getString(i)
                if (launcher.customIconFile(key).isFile) launcher.markCustomIconChanged(key)
            }
        }
        LabelColor.load(context)
        WidgetColors.reload(context)
        com.hoisly.launcher.ui.icon.AppTiles.reload(context)
        LockScreenPreferences.reload(context)
        LockWidgetSlotsPrefs.reload(context)
        LockShortcutEdit.load(context)
        ClockGlassParams.reload(context)
        NotificationCenterPreferences.reload(context)
        StatusBarStore.reload(context)
        ControlCenterPreferences.reload(context)
        CcCustom.reload()
        TileLayoutStore.reload(context)
        com.hoisly.launcher.controlcenter.VitroTune.load(context)
        CustomClockFont.version++
        LockScreenOwnWallpaper.clearCache()
        LockScreenOwnWallpaper.init(context)
        LockSubjectLayer.version.value += 1
        NotificationCenterSubject.version.value += 1
    }
}
