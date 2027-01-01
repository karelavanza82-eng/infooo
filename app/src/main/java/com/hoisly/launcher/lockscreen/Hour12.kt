package com.hoisly.launcher.lockscreen

/** Pilihan format 12 jam, dipakai lock screen dan widget Jam Tebal. */
internal object Hour12 {
    private val state = androidx.compose.runtime.mutableStateOf<Boolean?>(null)
    private fun prefs(c: android.content.Context) = c.getSharedPreferences("hoisly_hour12", 0)
    fun on(c: android.content.Context) = state.value ?: prefs(c).getBoolean("on", false)
    fun set(c: android.content.Context, v: Boolean) {
        state.value = v
        prefs(c).edit().putBoolean("on", v).apply()
    }
}
