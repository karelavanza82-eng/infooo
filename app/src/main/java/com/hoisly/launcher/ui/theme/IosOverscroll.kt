package com.hoisly.launcher.ui.theme

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlin.math.sign

/** iOS rubber band for every Compose scroll container, replacing the Android stretch. */
object IosOverscrollFactory : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = IosOverscrollEffect()
    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = 1
}

private const val RUBBER = 0.55f
private const val RETURN_STIFFNESS = 180f

/** Finger distance -> visible distance. */
private fun band(x: Float, d: Float): Float =
    if (d <= 0f) 0f else sign(x) * (1f - 1f / (abs(x) * RUBBER / d + 1f)) * d

/** Inverse of [band], so a finger can catch a running bounce without a jump. */
private fun unband(y: Float, d: Float): Float {
    if (d <= 0f) return 0f
    val f = (abs(y) / d).coerceAtMost(0.95f)
    return sign(y) * (1f / (1f - f) - 1f) * d / RUBBER
}

private class IosOverscrollEffect : OverscrollEffect {
    private var shown by mutableStateOf(Offset.Zero)
    private var viewport = IntSize.Zero
    private var generation = 0

    override val isInProgress: Boolean get() = shown != Offset.Zero

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        generation++
        val w = viewport.width.toFloat()
        val h = viewport.height.toFloat()
        var rawX = unband(shown.x, w)
        var rawY = unband(shown.y, h)

        // Dragging back first releases the stretch, then scrolls the content.
        fun release(raw: Float, d: Float): Float =
            if (raw != 0f && d != 0f && sign(raw) != sign(d)) {
                if (abs(d) > abs(raw)) -raw else d
            } else 0f

        val back = Offset(release(rawX, delta.x), release(rawY, delta.y))
        rawX += back.x
        rawY += back.y
        val rest = delta - back
        val used = performScroll(rest)
        var extra = Offset.Zero
        if (source == NestedScrollSource.UserInput) {
            extra = rest - used
            rawX += extra.x
            rawY += extra.y
        }
        shown = Offset(band(rawX, w), band(rawY, h))
        return back + used + extra
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        if (isInProgress) {
            // Pagers still need the call to settle on a page.
            performFling(Velocity.Zero)
            settle(velocity)
        } else {
            val used = performFling(velocity)
            settle(velocity - used)
        }
    }

    private suspend fun settle(velocity: Velocity) {
        val mine = ++generation
        val start = shown
        val vertical = if (start != Offset.Zero) abs(start.y) >= abs(start.x) else abs(velocity.y) >= abs(velocity.x)
        val from = if (vertical) start.y else start.x
        val speed = if (vertical) velocity.y else velocity.x
        if (from == 0f && abs(speed) < 1f) return
        animate(from, 0f, speed, spring(dampingRatio = 1f, stiffness = RETURN_STIFFNESS)) { value, _ ->
            if (mine == generation) shown = if (vertical) Offset(0f, value) else Offset(value, 0f)
        }
        if (mine == generation) shown = Offset.Zero
    }

    override val node: DelegatableNode = object : Modifier.Node(), LayoutModifierNode {
        override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
            val placeable = measurable.measure(constraints)
            viewport = IntSize(placeable.width, placeable.height)
            return layout(placeable.width, placeable.height) {
                placeable.placeWithLayer(0, 0) {
                    translationX = shown.x
                    translationY = shown.y
                }
            }
        }
    }
}
