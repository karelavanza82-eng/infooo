package com.hoisly.launcher.ui.theme

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.math.abs

/** UIScrollView "normal" deceleration (0.998 per ms) expressed as a Compose friction multiplier (2.002 / 4.2). */
private val IosDecay = exponentialDecay<Float>(frictionMultiplier = 0.477f, absVelocityThreshold = 5f)

private object IosFling : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        if (abs(initialVelocity) < 1f) return initialVelocity
        var left = initialVelocity
        var last = 0f
        AnimationState(initialValue = 0f, initialVelocity = initialVelocity).animateDecay(IosDecay) {
            val delta = value - last
            val used = scrollBy(delta)
            last = value
            left = velocity
            // Hit the end: stop here and hand the remaining speed to the rubber band.
            if (abs(delta - used) > 0.5f) cancelAnimation()
        }
        return left
    }
}

@Composable
fun rememberIosFling(): FlingBehavior = remember { IosFling }

/** Page snap without overshoot that carries the finger's speed. */
@Composable
fun rememberIosPagerFling(state: PagerState) = PagerDefaults.flingBehavior(
    state = state,
    snapAnimationSpec = spring(dampingRatio = 1f, stiffness = 300f),
)
