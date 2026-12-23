package com.hoisly.launcher.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

/** iOS activity indicator: eight fading spokes that step around. */
@Composable
fun IosSpinner(color: Color) {
    val step by rememberInfiniteTransition(label = "spinner").animateFloat(
        0f, 8f, infiniteRepeatable(tween(800, easing = LinearEasing)), label = "step",
    )
    Canvas(Modifier.size(28.dp)) {
        val length = size.minDimension
        for (i in 0 until 8) {
            rotate((step.toInt() + i) * 45f) {
                drawLine(
                    color.copy(alpha = 0.2f + 0.8f * i / 7f),
                    Offset(center.x, length * 0.08f),
                    Offset(center.x, length * 0.3f),
                    strokeWidth = length * 0.1f,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
