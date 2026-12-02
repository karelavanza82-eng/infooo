package com.hoisly.launcher.controlcenter

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import kotlin.math.abs

/**
 * Areas of the shade that own their own gestures (seek bar, sliders, scroll surfaces, the page rail).
 * A swipe that starts inside one of them is never taken as "next / previous page".
 */
internal class SwipeZones {
    private val rects = HashMap<Any, Rect>()
    fun set(key: Any, rect: Rect) { rects[key] = rect }
    fun remove(key: Any) { rects.remove(key) }
    fun contains(point: Offset): Boolean = rects.values.any { it.contains(point) }
}

internal val LocalSwipeZones = compositionLocalOf<SwipeZones?> { null }

/** Marks this element as a gesture owner (slider, seek bar, scroll surface): page swipes ignore it. */
internal fun Modifier.swipeExempt(): Modifier = composed {
    val zones = LocalSwipeZones.current
    val key = remember { Any() }
    if (zones == null) {
        this
    } else {
        DisposableEffect(zones) { onDispose { zones.remove(key) } }
        this.onGloballyPositioned { zones.set(key, it.boundsInRoot()) }
    }
}

/**
 * Vertical page navigation for the Control Center.
 * Down advances to the next page; up returns to the previous page. Sliders, seek bars,
 * the page rail and other explicitly marked controls retain ownership of their gestures.
 */
internal fun Modifier.pageSwipe(
    zones: SwipeZones,
    currentPage: () -> Int,
    lastPage: () -> Int,
    onPage: (Int) -> Unit,
    enabled: Boolean = true,
): Modifier = composed {
    val getPage = rememberUpdatedState(currentPage)
    val getLast = rememberUpdatedState(lastPage)
    val setPage = rememberUpdatedState(onPage)
    val isEnabled = rememberUpdatedState(enabled)
    val origin = remember { FloatArray(2) }
    this
        .onGloballyPositioned {
            val p = it.positionInRoot()
            origin[0] = p.x
            origin[1] = p.y
        }
        .pointerInput(zones, enabled) {
            val slop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (!isEnabled.value || zones.contains(Offset(down.position.x + origin[0], down.position.y + origin[1]))) return@awaitEachGesture
                var dx = 0f
                var dy = 0f
                var draggingVertically = false
                val velocity = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!draggingVertically && event.changes.size > 1) return@awaitEachGesture
                    val delta = change.position - change.previousPosition
                    dx += delta.x
                    dy += delta.y
                    velocity.addPosition(change.uptimeMillis, change.position)
                    if (!draggingVertically) {
                        // Let horizontal motion, taps and ordinary scroll intent pass through.
                        if (abs(dx) > slop && abs(dx) > abs(dy)) return@awaitEachGesture
                        if (abs(dy) > slop * 1.25f && abs(dy) > abs(dx) * 1.25f) {
                            val canMove = if (dy > 0f) getPage.value() < getLast.value() else getPage.value() > 0
                            if (!canMove) return@awaitEachGesture
                            draggingVertically = true
                        }
                    }
                    if (draggingVertically) change.consume()
                    if (!change.pressed) break
                }
                if (draggingVertically) {
                    val distanceThreshold = (size.height * 0.075f).coerceIn(64f, 150f)
                    val velocityY = velocity.calculateVelocity().y
                    val fastFlick = abs(velocityY) > 950f && abs(dy) > slop * 2f
                    val page = getPage.value()
                    when {
                        dy > distanceThreshold || (fastFlick && velocityY > 0f) -> setPage.value((page + 1).coerceAtMost(getLast.value()))
                        dy < -distanceThreshold || (fastFlick && velocityY < 0f) -> setPage.value((page - 1).coerceAtLeast(0))
                    }
                }
            }
        }
}
