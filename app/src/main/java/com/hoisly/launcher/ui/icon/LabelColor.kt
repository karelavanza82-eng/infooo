package com.hoisly.launcher.ui.icon

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Colour of the names on the Home Screen: automatic (by wallpaper), white or black. */
object LabelColor {
    const val AUTO = 0
    const val WHITE = 1
    const val BLACK = 2

    var mode by mutableIntStateOf(AUTO)
        private set

    /** Set from the system's wallpaper colours: true when dark text reads better. */
    var lightWallpaper by mutableStateOf(false)

    val dark: Boolean get() = mode == BLACK || (mode == AUTO && lightWallpaper)

    private fun prefs(context: Context) = context.getSharedPreferences("hoisly_label_color", Context.MODE_PRIVATE)

    fun load(context: Context) {
        mode = prefs(context).getInt("mode", AUTO)
    }

    fun set(context: Context, value: Int) {
        mode = value
        prefs(context).edit().putInt("mode", value).apply()
    }
}
