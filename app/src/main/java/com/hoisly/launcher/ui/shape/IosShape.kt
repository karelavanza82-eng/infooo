package com.hoisly.launcher.ui.shape

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.mutableFloatStateOf
import com.hoisly.launcher.ui.glass.capsuleSwell
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.hoisly.launcher.ui.glass.GlassOutline
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Setelan "gendut kapsul" (state Compose supaya bentuk digambar ulang saat digeser). */
val CapsuleBulge = mutableFloatStateOf(0.03f)

/**
 * Bentuk iOS untuk Control Center: kotak = sudut continuous, kapsul = ujung yang "meliuk"
 * (lengkung mulai lebih jauh dari ujung), lingkaran tetap lingkaran.
 * Turunan CornerBasedShape supaya kaca Vitro tetap bisa memakainya.
 */
class IosShape(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
) : CornerBasedShape(topStart, topEnd, bottomEnd, bottomStart) {
    constructor(c: CornerSize) : this(c, c, c, c)
    constructor(radius: Dp) : this(CornerSize(radius))
    constructor(percent: Int) : this(CornerSize(percent))

    override fun copy(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize) =
        IosShape(topStart, topEnd, bottomEnd, bottomStart)

    override fun createOutline(
        size: Size, topStart: Float, topEnd: Float, bottomEnd: Float, bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline {
        val w = size.width
        val h = size.height
        val half = minOf(w, h) / 2f
        val r = maxOf(topStart, topEnd, bottomEnd, bottomStart)
        if (r <= 0f) return Outline.Rectangle(Rect(0f, 0f, w, h))
        if (r < half * 0.98f) return Outline.Generic(continuousRect(w, h, r))
        if (abs(w - h) < 1f) return Outline.Generic(Path().apply { addOval(Rect(0f, 0f, w, h)) })
        return Outline.Generic(capsule(w, h))
    }

    override fun equals(other: Any?) = other is IosShape && other.topStart == topStart &&
        other.topEnd == topEnd && other.bottomEnd == bottomEnd && other.bottomStart == bottomStart

    override fun hashCode() = listOf(topStart, topEnd, bottomEnd, bottomStart).hashCode()
}

private fun capsule(w: Float, h: Float): Path {
    val o = GlassOutline.capsule(w, h, CapsuleBulge.floatValue)
    val ex = o.topLeft * o.stretchX
    val ey = o.topLeft * o.stretchY
    val p = 2f / o.exponent
    // Pusat dan arah tiap ujung: kanan atas, kanan bawah, kiri bawah, kiri atas (searah jarum jam).
    val ends = listOf(
        floatArrayOf(w - ex, ey, -90f), floatArrayOf(w - ex, h - ey, 0f),
        floatArrayOf(ex, h - ey, 90f), floatArrayOf(ex, ey, 180f),
    )
    val points = ArrayList<Pair<Float, Float>>(4 * 33)
    ends.forEach { (cx, cy, start) ->
        for (i in 0..32) {
            val t = Math.toRadians((start + i * 90f / 32f).toDouble())
            val c = cos(t).toFloat()
            val s = sin(t).toFloat()
            points += (cx + ex * sign(c) * abs(c).pow(p)) to (cy + ey * sign(s) * abs(s).pow(p))
        }
    }
    return Path().apply {
        points.forEachIndexed { i, a ->
            val b = points[(i + 1) % points.size]
            // Sisi lurus dipecah supaya bisa melengkung halus.
            for (k in 0 until 16) {
                var x = a.first + (b.first - a.first) * k / 16f
                var y = a.second + (b.second - a.second) * k / 16f
                if (h > w) x = w / 2f + (x - w / 2f) * capsuleSwell((y - h / 2f) / (h / 2f), o.bulge)
                else y = h / 2f + (y - h / 2f) * capsuleSwell((x - w / 2f) / (w / 2f), o.bulge)
                if (i == 0 && k == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        close()
    }
}
