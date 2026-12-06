package com.akira.island.core

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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

    fun pulse() { requests.tryEmit(Unit) }

    /** Short on purpose: quick widening, then a small springy settle back to the resting pill. */
    suspend fun play() {
        anim.animateTo(1f, tween(140, easing = FastOutSlowInEasing)) { stretch.floatValue = value }
        anim.animateTo(0f, spring(dampingRatio = 0.52f, stiffness = 330f)) { stretch.floatValue = value }
        anim.snapTo(0f)
        stretch.floatValue = 0f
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
