package com.hoisly.launcher.controlcenter

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tanh

private class MantulSpring {
    var x = 0f
    var v = 0f
    fun step(to: Float, w: Float, z: Float, dt: Float) {
        v += (w * w * (to - x) - 2 * z * w * v) * dt
        x += v * dt
    }
}

/** Animasi mantul antar halaman: tepi atas dan bawah punya pegas sendiri, selisihnya jadi efek melar. */
internal class MantulState {
    /** Naik tiap frame; dibaca di graphicsLayer supaya hanya layer yang digambar ulang. */
    var frame by mutableLongStateOf(0L)
        private set
    private var target = 0f
    private var up = true
    private val top = MantulSpring()
    private val bottom = MantulSpring()

    /** Jarak antar halaman dalam px. */
    var travelPx = 1f

    val topPos get() = top.x
    val bottomPos get() = bottom.x
    val position get() = (top.x + bottom.x) / 2f

    /** Diam tepat di [pos] (dipakai saat jari menyeret, dan saat panel ditutup). */
    fun snap(pos: Float) {
        target = pos
        top.x = pos; bottom.x = pos
        top.v = 0f; bottom.v = 0f
        frame++
    }

    /** Jari menarik ke bawah saat CC sudah penuh: tepi bawah ikut lebih jauh dari tepi atas, jadi melar. */
    fun tarik(page: Int, px: Float) {
        val d = px / travelPx
        target = page.toFloat()
        top.x = page - d * .15f; bottom.x = page - d
        top.v = 0f; bottom.v = 0f
        frame++
    }

    /** Menuju halaman [page]. [velocity] dalam halaman/detik dari lemparan jari. */
    fun goTo(page: Int, velocity: Float = 0f) {
        up = page > position
        target = page.toFloat()
        if (velocity != 0f) { top.v = velocity; bottom.v = velocity }
    }

    /** Satu frame. Mengembalikan false kalau sudah diam. */
    fun step(dt: Float): Boolean {
        repeat(4) {
            val h = dt / 4
            top.step(target, if (up) 13.5f else 10.5f, if (up) .72f else .64f, h)
            bottom.step(target, if (up) 10.5f else 13.5f, if (up) .64f else .72f, h)
        }
        val moving = max(abs(target - top.x), abs(target - bottom.x)) > 0.001f ||
            max(abs(top.v), abs(bottom.v)) > 0.01f
        if (!moving) snap(target) else frame++
        return moving
    }

    fun minPos(pos: Float) = min(pos, min(top.x, bottom.x))
    fun maxPos(pos: Float) = max(pos, max(top.x, bottom.x))
}

/**
 * Gerakkan satu komponen milik halaman [page].
 * [dariTengah] = posisi tengah komponen dikurangi posisi tengah halaman, dalam px.
 * [baseScale] = skala dasar (mengecil sedikit saat halaman menjauh).
 */
internal fun GraphicsLayerScope.mantul(state: MantulState, page: Int, dariTengah: Float, baseScale: Float) {
    state.frame
    val atas = (page - state.topPos) * state.travelPx
    val bawah = (page - state.bottomPos) * state.travelPx
    val batas = .17f * 505.dp.toPx()
    val r = .17f * tanh((bawah - atas) / batas)
    translationY = (atas + bawah) / 2 + dariTengah * r
    scaleX = baseScale * (1f - r * .55f)
    scaleY = baseScale * (1f + r)
}
