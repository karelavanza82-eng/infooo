package com.hoisly.launcher.ui.widgets

import androidx.compose.runtime.mutableIntStateOf

/** Panel editor: tembus saat slider disentuh, dan posisi widget di layar (agar panel tidak menutupinya). */
object PanelPeek {
    /** Jumlah slider yang sedang disentuh. */
    val touching = mutableIntStateOf(0)
    val alpha: Float get() = if (touching.intValue > 0) 0.15f else 1f
    /** Titik tengah vertikal tiap widget Home, px layar. */
    val centerY = HashMap<String, Float>()
}
