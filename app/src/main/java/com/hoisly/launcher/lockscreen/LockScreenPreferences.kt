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
    val dim: Float = 0.12f,
    /** URI wallpaper pilihan pengguna; kosong = wallpaper bawaan Hiosly. */
    val wallpaperUri: String = "",
) {
    companion object {
        private const val FILE = "hoisly_lockscreen"
        private val mutable = MutableStateFlow(LockScreenPreferences())
        val state: StateFlow<LockScreenPreferences> = mutable
        @Volatile private var initialized = false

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
                clockScale = p.getFloat("clock_scale", 1f).coerceIn(0.7f, 1.3f),
                dim = p.getFloat("dim", 0.12f).coerceIn(0f, 0.6f),
                wallpaperUri = p.getString("wallpaper_uri", "") ?: "",
            )
            initialized = true
        }

        @Synchronized
        fun update(context: Context, change: (LockScreenPreferences) -> LockScreenPreferences) {
            init(context)
            val n = change(mutable.value).let { it.copy(clockScale = it.clockScale.coerceIn(0.7f, 1.3f), dim = it.dim.coerceIn(0f, 0.6f)) }
            mutable.value = n
            context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putBoolean("enabled", n.enabled).putBoolean("show_date", n.showDate)
                .putBoolean("liquid_clock", n.liquidClock).putBoolean("show_widgets", n.showWidgets)
                .putBoolean("show_shortcuts", n.showShortcuts).putFloat("clock_scale", n.clockScale)
                .putFloat("dim", n.dim).putString("wallpaper_uri", n.wallpaperUri).apply()
        }

        fun reset(context: Context) = update(context) { LockScreenPreferences() }
    }
}
