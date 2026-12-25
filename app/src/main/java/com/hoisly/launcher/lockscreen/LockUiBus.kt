package com.hoisly.launcher.lockscreen

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Jembatan kecil dari layar kunci ke overlay statusbar (jendela terpisah).
 *
 * [LockUi.lift] = berapa px lembar lockscreen sudah ditarik naik (swipe up), sama dengan yang dipakai jam.
 * [LockUi.exit] = 0..1 progres animasi buka kunci lewat PIN.
 * Strip tipis di bawah ikon statusbar memakai dua nilai ini supaya ikut naik dan menghilang bersama jam.
 */
object LockUiBus {
    /** Naik setiap kali Android membatalkan / gagal membuka kunci. */
    val unlockCancelled = androidx.compose.runtime.mutableIntStateOf(0)
    data class LockUi(val lift: Float = 0f, val exit: Float = 0f)

    val state = MutableStateFlow(LockUi())

    /**
     * True while the Hoisly lock screen is on screen. The Hoisly lock is its own activity, so the system keyguard flag
     * ([com.akira.island.core.IslandBus.keyguard]) is NOT set while it shows; the status bar needs this one to hide its
     * clock and draw the silver strip.
     */
    val showing = MutableStateFlow(false)

    /** True while the lock-screen EDITOR is open: the editor owns the whole page, so the status bar overlay hides completely. */
    val editing = MutableStateFlow(false)

    fun set(lift: Float, exit: Float) {
        val next = LockUi(lift, exit)
        if (state.value != next) state.value = next
    }
}
