package com.hoisly.launcher.lockscreen

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Pengaturan lockscreen Hiosly. Tidak menyentuh keamanan: PIN/pola/biometrik tetap diurus Android. */
data class LockScreenPreferences(
    val enabled: Boolean = false,
    val showDate: Boolean = true,
    val liquidClock: Boolean = true,
    val showWidgets: Boolean = true,
    val showShortcuts: Boolean = true,
    val clockScale: Float = 1f,
    val clockVerticalScale: Float = 1f,
    val clockFont: String = "REGULAR",
    val clockLayout: String = "CENTER",
    /** Susunan digit: horizontal, menit di bawah, atau menit di atas. */
    val clockArrangement: String = "MINUTES_BOTTOM",
    val dim: Float = 0.12f,
    /** URI wallpaper pilihan pengguna; kosong = wallpaper bawaan Hiosly. */
    val wallpaperUri: String = "",
    val clockStyle: String = "LIQUID",
    val clockColor: Long = 0xFFFFFFFF,
    val clock24Hour: Boolean = true,
    val wallpaperBlur: Float = 0f,
    val notificationGlass: Boolean = true,
    val notificationLimit: Int = 6,
    val musicGlass: Boolean = true,
    val theme: String = "LIQUID_GLASS",
) {
    companion object {
        private const val FILE = "hoisly_lockscreen"
        private val mutable = MutableStateFlow(LockScreenPreferences())
        val state: StateFlow<LockScreenPreferences> = mutable
        @Volatile private var initialized = false

        /** Catatan diagnosa percobaan terakhir menampilkan lockscreen (ditampilkan di pengaturan). */
        val lastLaunch = MutableStateFlow("Belum ada percobaan sejak aplikasi dibuka")
        /** True selama layar Hiosly sedang terlihat. */
        @Volatile var visible = false

        @Synchronized
        fun init(context: Context) {
            if (initialized) return
            val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            mutable.value = LockScreenPreferences(
                enabled = p.getBoolean("enabled", false),
                showDate = p.getBoolean("show_date", true),
                liquidClock = p.getBoolean("liquid_clock", true),
                showWidgets = p.getBoolean("show_widgets", true),
                showShortcuts = p.getBoolean("show_shortcuts", true),
                clockScale = p.getFloat("clock_scale", 1f).coerceIn(0.7f, 2f),
                clockVerticalScale = p.getFloat("clock_vertical_scale", 1f).coerceIn(1f, 4f),
                clockFont = p.getString("clock_font", "REGULAR") ?: "REGULAR",
                clockLayout = p.getString("clock_layout", "CENTER") ?: "CENTER",
                clockArrangement = p.getString("clock_arrangement", "MINUTES_BOTTOM") ?: "MINUTES_BOTTOM",
                dim = p.getFloat("dim", 0.12f).coerceIn(0f, 0.6f),
                wallpaperUri = p.getString("wallpaper_uri", "") ?: "",
                clockStyle = p.getString("clock_style", "LIQUID") ?: "LIQUID",
                clockColor = p.getLong("clock_color", 0xFFFFFFFF),
                clock24Hour = p.getBoolean("clock_24_hour", true),
                wallpaperBlur = p.getFloat("wallpaper_blur", 0f).coerceIn(0f, 24f),
                notificationGlass = p.getBoolean("notification_glass", true),
                notificationLimit = p.getInt("notification_limit", 0).coerceAtLeast(0),
                musicGlass = p.getBoolean("music_glass", true),
                theme = p.getString("theme", "LIQUID_GLASS") ?: "LIQUID_GLASS",
            )
            initialized = true
        }

        @Synchronized
        fun update(context: Context, change: (LockScreenPreferences) -> LockScreenPreferences) {
            init(context)
            val n = change(mutable.value).let { it.copy(clockScale = it.clockScale.coerceIn(0.7f, 2f), clockVerticalScale = it.clockVerticalScale.coerceIn(1f, 4f), dim = it.dim.coerceIn(0f, 0.6f), wallpaperBlur = it.wallpaperBlur.coerceIn(0f, 24f), notificationLimit = it.notificationLimit.coerceAtLeast(0)) }
            mutable.value = n
            context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putBoolean("enabled", n.enabled).putBoolean("show_date", n.showDate)
                .putBoolean("liquid_clock", n.liquidClock).putBoolean("show_widgets", n.showWidgets)
                .putBoolean("show_shortcuts", n.showShortcuts).putFloat("clock_scale", n.clockScale)
                .putFloat("clock_vertical_scale", n.clockVerticalScale).putString("clock_font", n.clockFont).putString("clock_layout", n.clockLayout).putString("clock_arrangement", n.clockArrangement)
                .putFloat("dim", n.dim).putString("wallpaper_uri", n.wallpaperUri)
                .putString("clock_style", n.clockStyle).putLong("clock_color", n.clockColor)
                .putBoolean("clock_24_hour", n.clock24Hour).putFloat("wallpaper_blur", n.wallpaperBlur)
                .putBoolean("notification_glass", n.notificationGlass).putInt("notification_limit", n.notificationLimit)
                .putBoolean("music_glass", n.musicGlass).putString("theme", n.theme).apply()
        }

        fun reset(context: Context) = update(context) { LockScreenPreferences() }
    }
}
