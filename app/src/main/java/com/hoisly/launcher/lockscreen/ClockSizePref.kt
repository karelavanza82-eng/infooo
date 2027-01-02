package com.hoisly.launcher.lockscreen

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue

/** Ukuran jam lock screen (0.5..1 = 50%..100%), berlaku untuk semua font. */
internal object ClockSizePref {
    var scale by mutableFloatStateOf(1f)
        private set
    private var loaded = false

    private fun prefs(c: Context) = c.getSharedPreferences("hoisly_clock_size", Context.MODE_PRIVATE)

    fun load(c: Context) {
        if (loaded) return
        loaded = true
        scale = prefs(c).getFloat("scale", 1f).coerceIn(0.5f, 1f)
    }

    fun set(value: Float) { scale = value.coerceIn(0.5f, 1f) }

    fun save(c: Context) { prefs(c).edit().putFloat("scale", scale).apply() }
}
