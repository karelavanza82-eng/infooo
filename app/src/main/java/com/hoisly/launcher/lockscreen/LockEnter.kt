package com.hoisly.launcher.lockscreen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * Transisi ketuk 2x Home -> lockscreen. Satu progres 0..1 menggerakkan semuanya supaya sinkron: ikon Home
 * membal meluncur ke pojok kiri bawah sambil memudar, wallpaper lockscreen muncul, dan UI lockscreen turun dari atas.
 * Tanpa peredupan. Buka kunci memakai pegas asli Hoisly (lihat UnlockMotion).
 */
object LockEnter {
    const val EXTRA_FROM_HOME = "com.hoisly.launcher.lockscreen.EXTRA_FROM_HOME"

    /** 0 = Home diam, 1 = ikon sudah keluar. Dibaca hanya di blok layer. */
    var out by mutableFloatStateOf(0f)

    /** Progres masuk lockscreen. 1 = diam. */
    var enter by mutableFloatStateOf(1f)

    /** Di-set saat sidik jari disentuh, supaya wallpaper disimpan untuk kunci berikutnya. */
    var byFinger = false

    /** Naik setiap kali buka kunci dibatalkan oleh ketuk 2x di tengah animasi. */
    var relocked by mutableIntStateOf(0)

    private fun unit(x: Float) = x.coerceIn(0f, 1f)

    private fun smooth(x: Float): Float = unit(x).let { it * it * (3f - 2f * it) }

    /** Wallpaper dan UI lockscreen muncul sedikit setelah ikon mulai bergerak. */
    fun lockAlpha(p: Float) = smooth((p - 0.30f) / 0.55f)

    /** Sisa jarak turun UI lockscreen: 1 = di atas, 0 = diam; sedikit melewati lalu kembali (membal halus). */
    fun slideLeft(): Float {
        val t = unit(enter) - 1f
        return -(2.1f * t * t * t + 1.1f * t * t)
    }

    /**
     * Gerak satu ikon / widget: geser SEDIKIT ke arah kiri bawah lalu pudar. [y] = pusatnya di layar (0..1).
     */
    fun iconOut(y: Float): IconOut {
        val u = unit((out - 0.10f * unit(y)) / 0.80f)
        // Tertarik sedikit ke arah berlawanan dulu, lalu bergeser. Jarak semua ikon sama, jadi tidak menumpuk.
        val travel = smooth(u) - 0.06f * kotlin.math.sin(Math.PI.toFloat() * unit(u / 0.30f))
        val pop = kotlin.math.sin(Math.PI.toFloat() * unit(u / 0.45f))
        return IconOut(
            dx = -0.16f * travel,
            dy = 0.07f * travel,
            scale = 1f + 0.07f * pop - 0.08f * unit(travel),
            alpha = 1f - smooth((u - 0.25f) / 0.60f),
        )
    }
}

/** [dx] dalam satuan lebar layar, [dy] dalam satuan tinggi layar. */
class IconOut(val dx: Float, val dy: Float, val scale: Float, val alpha: Float)
