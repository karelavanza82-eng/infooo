package com.hoisly.launcher.data

import android.content.Context
import com.hoisly.launcher.controlcenter.ControlCenterPreferences
import com.hoisly.launcher.lockscreen.LockScreenOwnWallpaper
import com.hoisly.launcher.lockscreen.LockScreenPreferences
import com.hoisly.launcher.lockscreen.LockSubjectLayer
import com.hoisly.launcher.lockscreen.NotificationCenterPreferences
import com.hoisly.launcher.lockscreen.NotificationCenterSubject
import com.hoisly.launcher.statusbar.StatusBarStore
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
        "widget_colors", "hoisly_lockscreen", "hoisly_notification_center", "status_bar_prefs",
        "hoisly_control_center", "tiles_ios", "bold_clock_widget", "digital_clock_widget",
        "hoisly_iscreen_widgets", "hoisly_custom_badges",
    )
    private val FILES = listOf(
        "lockscreen_own_wallpaper.jpg", "lock_subject_layer.png", "lock_subject_layer.key",
        "notification_center_wallpaper.jpg", "notification_center_subject.png",
    )

    fun save(context: Context, dir: File) {
        dir.deleteRecursively()
        dir.mkdirs()
        val all = JSONObject()
        for (name in PREFS) {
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
        FILES.forEach { name ->
            File(context.filesDir, name).takeIf { it.isFile }?.copyTo(File(dir, name), overwrite = true)
        }
    }

    /** Does nothing for presets saved before extras existed. */
    fun restore(context: Context, dir: File) {
        val json = File(dir, "prefs.json")
        if (!json.isFile) return
        val all = JSONObject(json.readText())
        for (name in PREFS) {
            val entries = all.optJSONObject(name) ?: continue
            val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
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
            editor.commit()
        }
        FILES.forEach { name ->
            val from = File(dir, name)
            val to = File(context.filesDir, name)
            if (from.isFile) {
                from.copyTo(to, overwrite = true)
                to.setLastModified(System.currentTimeMillis())
            } else to.delete()
        }
        // A new stamp, so the Notification Center does not keep showing its cached picture.
        val nc = context.getSharedPreferences("hoisly_notification_center", Context.MODE_PRIVATE)
        if (nc.getLong("wallpaper_version_v1", 0L) > 0L) nc.edit().putLong("wallpaper_version_v1", System.currentTimeMillis()).commit()

        WidgetColors.reload(context)
        LockScreenPreferences.reload(context)
        NotificationCenterPreferences.reload(context)
        StatusBarStore.reload(context)
        ControlCenterPreferences.reload(context)
        LockScreenOwnWallpaper.clearCache()
        LockScreenOwnWallpaper.init(context)
        LockSubjectLayer.version.value += 1
        NotificationCenterSubject.version.value += 1
    }
}
