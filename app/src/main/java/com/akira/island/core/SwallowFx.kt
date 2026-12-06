package com.akira.island.core

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * "App swallowed by the Dynamic Island": Home plays the closing surface into the island and calls [pulse] just as it
 * arrives; the island overlay (same process) answers with one short stretch. Home also asks [target] where the island is.
 */
object SwallowFx {
    /** 0 = resting island, 1 = fully stretched. Read only in graphicsLayer blocks. */
    val stretch = mutableFloatStateOf(0f)

    val requests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Window bounds of the island body, kept up to date by the overlay (null while no overlay was ever drawn). */
    @Volatile var bounds: Rect? = null

    private val anim = Animatable(0f)

    /** Widening of the island at full [stretch]: it ends up 60% longer, sideways only (height barely changes). */
    const val STRETCH_X = 0.60f
    const val STRETCH_Y = 0.03f
    /** How far (dp) the status bar content is pushed aside to the left / right at full [stretch]. */
    const val STATUS_PUSH_DP = 11f

    /** Status bar views (plain Android views) redraw with the stretch; they are not Compose, so they listen here. */
    val listeners = java.util.concurrent.CopyOnWriteArraySet<Runnable>()

    private fun publish(v: Float) {
        stretch.floatValue = v
        for (l in listeners) l.run()
    }

    /** Widening time (ms): long enough that the island and the status bar content visibly glide apart. */
    const val WIDEN_MS = 440
    /**
     * Settle back to the resting pill. 0.80 damping leaves only a faint, soft rebound (about 1.5% of the stretch,
     * it was 3.8% at 0.72) and the low stiffness makes the whole settle slower and calmer.
     */
    const val SETTLE_DAMPING = 0.80f
    const val SETTLE_STIFFNESS = 110f

    private val widenEasing = CubicBezierEasing(0.22f, 0f, 0.14f, 1f)

    fun pulse() { requests.tryEmit(Unit) }

    /**
     * Soft and mostly sideways: a calm, longer widening that eases in (it starts before the card arrives and is
     * nearly at its widest when the card lands), then a slow, very softly damped settle back to the resting pill.
     */
    suspend fun play() {
        anim.animateTo(1f, tween(WIDEN_MS, easing = widenEasing)) { publish(value) }
        anim.animateTo(0f, spring(dampingRatio = SETTLE_DAMPING, stiffness = SETTLE_STIFFNESS)) { publish(value) }
        anim.snapTo(0f)
        publish(0f)
    }

    /** Where the closing surface should end up, in the same pixel space as [bounds] (a pill at the top centre by default). */
    fun target(screen: Size, density: Float): Rect {
        val b = bounds
        val maxW = 190f * density
        val maxH = 48f * density
        return if (b != null && b.width > 1f && b.height > 1f) {
            val w = minOf(b.width, maxW)
            val h = minOf(b.height, maxH)
            Rect(Offset(b.center.x - w / 2f, b.top), Size(w, h))
        } else {
            val w = 126f * density
            val h = 37f * density
            Rect(Offset(screen.width / 2f - w / 2f, 11f * density), Size(w, h))
        }
    }
}
