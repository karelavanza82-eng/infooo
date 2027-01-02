package com.hoisly.launcher.ui.shape

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.hoisly.launcher.ui.glass.GlassOutline
import com.hoisly.launcher.ui.glass.capsuleSwell
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Dock: sudut seperti semula, bagian tengah atas-bawah sedikit gendut. */
data class DockShape(val radius: Dp) : Shape {
    fun glass(size: Size, density: Density): GlassOutline {
        val o = GlassOutline.continuous(size.width, size.height, with(density) { radius.toPx() })
        return GlassOutline(o.width, o.height, o.topLeft, o.topRight, o.bottomRight, o.bottomLeft, o.exponent, 1f, 1f, BULGE)
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val o = glass(size, density)
        val r = o.topLeft
        val p = 2f / o.exponent
        val w = size.width
        val h = size.height
        val corners = listOf(
            Triple(w - r, r, -90), Triple(w - r, h - r, 0), Triple(r, h - r, 90), Triple(r, r, 180),
        )
        val points = ArrayList<Pair<Float, Float>>()
        for ((cx, cy, start) in corners) for (i in 0..32) {
            val t = Math.toRadians(start + i * 90.0 / 32)
            val c = cos(t).toFloat()
            val s = sin(t).toFloat()
            points += (cx + r * sign(c) * abs(c).pow(p)) to (cy + r * sign(s) * abs(s).pow(p))
        }
        val path = Path()
        points.forEachIndexed { i, a ->
            val b = points[(i + 1) % points.size]
            // Sisi lurus dipecah supaya bisa melengkung halus.
            for (k in 0 until 16) {
                val x = a.first + (b.first - a.first) * k / 16f
                val y = a.second + (b.second - a.second) * k / 16f
                val yy = h / 2f + (y - h / 2f) * capsuleSwell((x - w / 2f) / (w / 2f), BULGE)
                if (i == 0 && k == 0) path.moveTo(x, yy) else path.lineTo(x, yy)
            }
        }
        path.close()
        return Outline.Generic(path)
    }

    private companion object { const val BULGE = 0.07f }
}
