package com.hoisly.launcher.ui.shape

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.hoisly.launcher.ui.glass.GlassOutline
import com.hoisly.launcher.ui.glass.capsuleSwell
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** Sudut dock hasil tracing foto iPhone: panjang sudut = 0.475 x tinggi, pangkat 2.67, lalu sedikit digendutkan. */
private const val CORNER_OF_HEIGHT = 0.4753f
private const val EXPONENT = 2.672f
/** Gendut sedikit: tengah sisi atas-bawah lebih tebal daripada ujungnya. */
private const val BULGE = 0.05f

data object DockShape : Shape {
    fun glass(size: Size): GlassOutline {
        val a = minOf(size.height * CORNER_OF_HEIGHT, size.width / 2f)
        return GlassOutline(size.width, size.height, a, a, a, a, EXPONENT, 1f, 1f, BULGE)
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val a = glass(size).topLeft
        val p = 2f / EXPONENT
        val w = size.width
        val h = size.height
        // Kiri atas, kanan atas, kanan bawah, kiri bawah: pusat sudut dan arahnya.
        val corners = listOf(
            floatArrayOf(a, a, -1f, -1f), floatArrayOf(w - a, a, 1f, -1f),
            floatArrayOf(w - a, h - a, 1f, 1f), floatArrayOf(a, h - a, -1f, 1f),
        )
        val points = ArrayList<Pair<Float, Float>>()
        corners.forEachIndexed { index, (cx, cy, sx, sy) ->
            for (i in 0..48) {
                // Sudut ganjil dijalani terbalik supaya garisnya searah jarum jam.
                val step = if (index % 2 == 0) i else 48 - i
                val t = PI / 2 * step / 48
                points += (cx + sx * a * cos(t).toFloat().coerceAtLeast(0f).pow(p)) to
                    (cy + sy * a * sin(t).toFloat().coerceAtLeast(0f).pow(p))
            }
        }
        val path = Path()
        points.forEachIndexed { i, from ->
            val to = points[(i + 1) % points.size]
            // Sisi lurus dipecah supaya bisa melengkung halus.
            for (k in 0 until 16) {
                val x = from.first + (to.first - from.first) * k / 16f
                val y = from.second + (to.second - from.second) * k / 16f
                val yy = h / 2f + (y - h / 2f) * capsuleSwell((x - w / 2f) / (w / 2f), BULGE)
                if (i == 0 && k == 0) path.moveTo(x, yy) else path.lineTo(x, yy)
            }
        }
        path.close()
        return Outline.Generic(path)
    }
}
