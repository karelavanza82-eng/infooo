package com.hoisly.launcher.ui.home

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The user's own bezier curves for opening and closing apps. Nothing else uses them. */
object AppCurve {
    private var store: SharedPreferences? = null
    var enabled by mutableStateOf(false)
        private set
    var open by mutableStateOf(listOf(0.2f, 0.9f, 0.25f, 1f))
        private set
    var close by mutableStateOf(listOf(0.4f, 0f, 0.2f, 1f))
        private set

    fun init(context: Context) {
        if (store != null) return
        val p = context.getSharedPreferences("hoisly_app_curve", Context.MODE_PRIVATE)
        store = p
        enabled = p.getBoolean("on", false)
        open = List(4) { p.getFloat("o$it", open[it]) }
        close = List(4) { p.getFloat("c$it", close[it]) }
    }

    fun enable(on: Boolean) {
        enabled = on
        store?.edit()?.putBoolean("on", on)?.apply()
    }

    fun set(closing: Boolean, points: List<Float>) {
        if (closing) close = points else open = points
        val key = if (closing) "c" else "o"
        store?.edit()?.apply { points.forEachIndexed { i, v -> putFloat("$key$i", v) } }?.apply()
    }
}
