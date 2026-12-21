package com.hoisly.launcher.lockscreen

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect

/** Senter / kamera yang dihapus lewat editor lock screen (disimpan), plus posisinya di layar. */
internal object LockShortcutEdit {
    var torchHidden by mutableStateOf(false)
        private set
    var cameraHidden by mutableStateOf(false)
        private set
    var torchRect by mutableStateOf(Rect.Zero)
    var cameraRect by mutableStateOf(Rect.Zero)
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("lock_shortcut_edit", Context.MODE_PRIVATE)

    fun load(c: Context) {
        torchHidden = sp(c).getBoolean("torch", false)
        cameraHidden = sp(c).getBoolean("camera", false)
    }

    fun set(c: Context, torch: Boolean, camera: Boolean) {
        torchHidden = torch
        cameraHidden = camera
        sp(c).edit().putBoolean("torch", torch).putBoolean("camera", camera).apply()
    }
}
