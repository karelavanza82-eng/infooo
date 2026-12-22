package com.hoisly.launcher.lockscreen

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp

/** Dua setelan jam: gelap/terang warna (0.5 = asli) dan jarak antar angka (0 = asli). */
internal object HoislyClockTune {
    var shade by mutableFloatStateOf(0.5f)
    var gap by mutableFloatStateOf(0f)
    var ios by mutableStateOf(true)
    private var loaded = false

    private fun store(c: Context) = c.applicationContext.getSharedPreferences("hoisly_clock_tune", 0)

    fun load(c: Context) {
        if (loaded) return
        loaded = true
        shade = store(c).getFloat("shade", 0.5f)
        gap = store(c).getFloat("gap", 0f)
        ios = store(c).getBoolean("ios", true)
    }

    fun reload(c: Context) { loaded = false; load(c) }

    fun save(c: Context) = store(c).edit().putFloat("shade", shade).putFloat("gap", gap).putBoolean("ios", ios).apply()

    fun apply(color: Color): Color {
        if (!color.isSpecified || shade == 0.5f) return color
        val target = if (shade < 0.5f) Color.Black else Color.White
        return lerp(color, target, kotlin.math.abs(shade - 0.5f) * 1.5f).copy(alpha = color.alpha)
    }
}
