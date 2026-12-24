package com.hoisly.launcher.ui.icon

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Ink of texts and icons on the Lock Screen: black over a light lock wallpaper (or when "Hitam" is chosen). */
object LockInk {
    var lightWallpaper by mutableStateOf(false)

    val dark: Boolean get() = LabelColor.mode == LabelColor.BLACK || (LabelColor.mode == LabelColor.AUTO && lightWallpaper)

    val color: Color get() = if (dark) Color.Black else Color.White
}
