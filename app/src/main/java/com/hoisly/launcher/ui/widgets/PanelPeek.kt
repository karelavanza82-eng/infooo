package com.hoisly.launcher.ui.widgets

import androidx.compose.runtime.mutableIntStateOf

/** Panel editor: tetap pekat saat slider digeser (tidak dibuat tembus), dan posisi widget di layar (agar panel tidak menutupinya). */
object PanelPeek {
    /** Jumlah slider yang sedang disentuh. */
    val touching = mutableIntStateOf(0)
    val alpha: Float get() = 1f
    /** Titik tengah vertikal tiap widget Home, px layar. */
    val centerY = HashMap<String, Float>()
}
