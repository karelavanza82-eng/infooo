package com.hoisly.launcher.ui.performance

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import com.hoisly.launcher.ui.theme.Motion

/**
 * A decorative back-and-forth loop from [initial] to [target]. In Performance mode no infinite
 * transition is created at all: the value rests at [initial], so nothing ticks every frame.
 */
@Composable
fun loopingFloat(initial: Float, target: Float, durationMs: Int, label: String): State<Float> {
    if (Motion.isPerformance) return remember { mutableFloatStateOf(initial) }
    val transition = rememberInfiniteTransition(label = label)
    return transition.animateFloat(
        initialValue = initial,
        targetValue = target,
        animationSpec = infiniteRepeatable(tween(durationMs, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = label,
    )
}
