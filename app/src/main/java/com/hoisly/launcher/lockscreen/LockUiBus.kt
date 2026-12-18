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
    data class LockUi(val lift: Float = 0f, val exit: Float = 0f)

    val state = MutableStateFlow(LockUi())

    fun set(lift: Float, exit: Float) {
        val next = LockUi(lift, exit)
        if (state.value != next) state.value = next
    }
}
