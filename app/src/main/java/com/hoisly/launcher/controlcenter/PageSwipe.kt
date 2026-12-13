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

/** Areas owned by sliders, seek bars and scroll surfaces. */
internal class SwipeZones {
    private val rects = HashMap<Any, Rect>()
    fun set(key: Any, rect: Rect) { rects[key] = rect }
    fun remove(key: Any) { rects.remove(key) }
    fun contains(point: Offset): Boolean = rects.values.any { it.contains(point) }
}
internal val LocalSwipeZones = compositionLocalOf<SwipeZones?> { null }

internal fun Modifier.swipeExempt(): Modifier = composed {
    val zones = LocalSwipeZones.current
    val key = remember { Any() }
    if (zones == null) this else {
        DisposableEffect(zones) { onDispose { zones.remove(key) } }
        this.onGloballyPositioned { zones.set(key, it.boundsInRoot()) }
    }
}

/**
 * Horizontal Control Center paging: swipe left advances, swipe right goes back.
 * Vertical drags are deliberately left to page content and its scroll containers.
 */
internal fun Modifier.pageSwipe(
    zones: SwipeZones,
    currentPage: () -> Int,
    lastPage: () -> Int,
    onPage: (Int) -> Unit,
    enabled: Boolean = true,
    /** Called on every move of a horizontal drag with the total horizontal distance so far (px). */
    onDrag: (Float) -> Unit = {},
    /** Called when the finger lifts without changing page: the pages should settle back. */
    onSettle: () -> Unit = {},
): Modifier = composed {
    val dragCb = rememberUpdatedState(onDrag)
    val settleCb = rememberUpdatedState(onSettle)
    val getPage = rememberUpdatedState(currentPage)
    val getLast = rememberUpdatedState(lastPage)
    val setPage = rememberUpdatedState(onPage)
    val isEnabled = rememberUpdatedState(enabled)
    val origin = remember { FloatArray(2) }
    this.onGloballyPositioned {
        val p = it.positionInRoot()
        origin[0] = p.x
        origin[1] = p.y
    }.pointerInput(zones, enabled) {
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!isEnabled.value || zones.contains(Offset(down.position.x + origin[0], down.position.y + origin[1]))) return@awaitEachGesture
            var dx = 0f
            var dy = 0f
            var horizontal = false
            val velocity = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (event.changes.size > 1 && !horizontal) return@awaitEachGesture
                val delta = change.position - change.previousPosition
                dx += delta.x
                dy += delta.y
                velocity.addPosition(change.uptimeMillis, change.position)
                if (!horizontal) {
                    if (abs(dy) > slop && abs(dy) > abs(dx)) return@awaitEachGesture
                    if (abs(dx) > slop * 1.2f && abs(dx) > abs(dy) * 1.2f) {
                        val canMove = if (dx < 0f) getPage.value() < getLast.value() else getPage.value() > 0
                        if (!canMove) return@awaitEachGesture
                        horizontal = true
                    }
                }
                if (horizontal) { change.consume(); dragCb.value(dx) }
                if (!change.pressed) break
            }
            if (horizontal) {
                val threshold = (size.width * 0.075f).coerceIn(56f, 140f)
                val vx = velocity.calculateVelocity().x
                val flick = abs(vx) > 900f && abs(dx) > slop * 2f
                val page = getPage.value()
                when {
                    dx < -threshold || (flick && vx < 0f) -> setPage.value((page + 1).coerceAtMost(getLast.value()))
                    dx > threshold || (flick && vx > 0f) -> setPage.value((page - 1).coerceAtLeast(0))
                    else -> settleCb.value()
                }
            }
        }
    }
}
