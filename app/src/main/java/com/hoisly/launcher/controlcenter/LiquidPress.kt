package com.hoisly.launcher.controlcenter

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.tanh

/** Membesar saat ditekan, melar mengikuti tarikan jari, lalu memantul balik. Sentuhan tidak diambil. */
fun Modifier.liquidPress(): Modifier = composed {
    val scope = rememberCoroutineScope()
    val press = remember { Animatable(0f) }
    val pull = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    Modifier
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                scope.launch { press.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 500f)) }
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    val delta = change.position - down.position
                    scope.launch { pull.snapTo(delta) }
                } while (change.pressed)
                scope.launch { press.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 350f)) }
                scope.launch { pull.animateTo(Offset.Zero, spring(dampingRatio = 0.35f, stiffness = 350f)) }
            }
        }
        .graphicsLayer {
            val dx = tanh(pull.value.x / size.width.coerceAtLeast(1f))
            val dy = tanh(pull.value.y / size.height.coerceAtLeast(1f))
            val grow = 1f + 0.07f * press.value
            scaleX = grow + 0.12f * abs(dx) - 0.06f * abs(dy)
            scaleY = grow + 0.12f * abs(dy) - 0.06f * abs(dx)
            translationX = dx * size.width * 0.06f
            translationY = dy * size.height * 0.06f
        }
}
