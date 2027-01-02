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
        if (r >= half * 0.98f && abs(w - h) >= 1f) return Outline.Generic(bulgedPill(w, h))
        // Sudut bundar biasa: sama persis dengan garis yang digambar shader kaca (kapsul = pil penuh).
        return Outline.Rounded(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, androidx.compose.ui.geometry.CornerRadius(minOf(r, half))))
    }

    override fun equals(other: Any?) = other is IosShape && other.topStart == topStart &&
        other.topEnd == topEnd && other.bottomEnd == bottomEnd && other.bottomStart == bottomStart

    override fun hashCode() = listOf(topStart, topEnd, bottomEnd, bottomStart).hashCode()
}

/** Pil gendut: paling lebar di tengah, menyempit halus ke ujung. Rumusnya sama dengan shader kaca. */
private fun bulgedPill(w: Float, h: Float): Path {
    val tall = h > w
    val long = maxOf(w, h) / 2f
    val cross = minOf(w, h) / 2f
    val path = Path()
    // Setengah keliling per sisi: busur ujung, sisi panjang (dipecah), busur ujung.
    val points = ArrayList<Pair<Float, Float>>()
    for (end in intArrayOf(1, -1)) {
        for (i in 0..32) {
            val a = Math.toRadians(-90.0 + i * 180.0 / 32)
            points += end * (long - cross + cross * cos(a).toFloat()) to end * cross * sin(a).toFloat()
        }
        for (i in 1 until 24) points += end * (long - cross) * (1f - i / 12f) to end * cross
    }
    points.forEachIndexed { i, (along, across) ->
        val t = along / long
        val side = across * (1f - CAPSULE_FAT * t * t)
        val x = w / 2f + if (tall) side else along
        val y = h / 2f + if (tall) along else side
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

internal const val CAPSULE_FAT = 0.08f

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
