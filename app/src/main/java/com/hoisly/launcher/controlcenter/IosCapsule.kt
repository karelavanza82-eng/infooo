package com.hoisly.launcher.controlcenter

import androidx.compose.foundation.shape.GenericShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Kapsul iOS: ujung superellipse (lengkung lebih panjang dari setengah lingkaran). */
val IosCapsule = GenericShape { size, _ ->
    val rx = size.width / 2f
    val ry = minOf(rx * 1.26f, size.height / 2f)
    for (i in 0..96) {
        val t = i / 96f * 2f * PI.toFloat()
        val c = cos(t)
        val s = sin(t)
        val x = rx + rx * sign(c) * abs(c).pow(0.8f)
        val y = (if (s < 0f) ry else size.height - ry) + ry * sign(s) * abs(s).pow(0.8f)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}
