package com.hoisly.launcher.ui.shape

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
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
    constructor(px: Float) : this(CornerSize(px))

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
    val o = GlassOutline.capsule(w, h)
    val ex = o.topLeft * o.stretchX
    val ey = o.topLeft * o.stretchY
    val p = 2f / o.exponent
    // Pusat dan arah tiap ujung: kanan atas, kanan bawah, kiri bawah, kiri atas (searah jarum jam).
    val ends = listOf(
        floatArrayOf(w - ex, ey, -90f), floatArrayOf(w - ex, h - ey, 0f),
        floatArrayOf(ex, h - ey, 90f), floatArrayOf(ex, ey, 180f),
    )
    return Path().apply {
        ends.forEachIndexed { q, (cx, cy, start) ->
            for (i in 0..32) {
                val t = Math.toRadians((start + i * 90f / 32f).toDouble())
                val c = cos(t).toFloat()
                val s = sin(t).toFloat()
                val x = cx + ex * sign(c) * abs(c).pow(p)
                val y = cy + ey * sign(s) * abs(s).pow(p)
                if (q == 0 && i == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        close()
    }
}
