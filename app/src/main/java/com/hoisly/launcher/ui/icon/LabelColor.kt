package com.hoisly.launcher.ui.icon

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/** Colour of all Hoisly text (except settings screens): automatic (by wallpaper), white or black. */
object LabelColor {
    const val AUTO = 0
    const val WHITE = 1
    const val BLACK = 2

    var mode by mutableIntStateOf(AUTO)
        private set

    /** Set from the system's wallpaper colours: true when dark text reads better. */
    var lightWallpaper by mutableStateOf(false)

    val dark: Boolean get() = mode == BLACK || (mode == AUTO && lightWallpaper)

    /** The forced text colour, keeping the original transparency; [original] itself in automatic mode. */
    fun apply(original: Color): Color = when (mode) {
        WHITE -> Color.White.copy(alpha = if (original == Color.Unspecified) 1f else original.alpha)
        BLACK -> Color.Black.copy(alpha = if (original == Color.Unspecified) 1f else original.alpha)
        else -> original
    }

    /** Same as [apply] for Android canvas paints. */
    fun applyArgb(original: Int): Int = if (mode == AUTO) original else apply(Color(original)).toArgb()

    private fun prefs(context: Context) = context.getSharedPreferences("hoisly_label_color", Context.MODE_PRIVATE)

    fun load(context: Context) {
        mode = prefs(context).getInt("mode", AUTO)
    }

    fun set(context: Context, value: Int) {
        mode = value
        prefs(context).edit().putInt("mode", value).apply()
    }
}
