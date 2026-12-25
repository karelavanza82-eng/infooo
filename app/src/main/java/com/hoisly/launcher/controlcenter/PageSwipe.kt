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
 * VERTICAL Control Center paging: swipe UP advances, swipe DOWN goes back (ControlCenterVerticalPager).
 *
 * It does not clash with closing the Control Center by swiping up:
 *  - a swipe that STARTS in the bottom [closeZone] of the panel is never a page swipe, it falls through to panelDrag and closes;
 *  - on the LAST page a swipe up cannot move on, so it also falls through and closes;
 *  - on the FIRST page a swipe down cannot move back, so it falls through to the shade's own pull.
 * Horizontal drags are left to page content.
 */
internal fun Modifier.pageSwipe(
    zones: SwipeZones,
    currentPage: () -> Int,
    lastPage: () -> Int,
    onPage: (Int) -> Unit,
    enabled: Boolean = true,
    /** Called on every move of a vertical drag with the total vertical distance so far (px, negative = up). */
    onDrag: (Float) -> Unit = {},
    /** Called when the finger lifts without changing page: the pages should settle back. */
    onSettle: () -> Unit = {},
    /** Bottom part of the panel (0..1 of its height) that is reserved for "swipe up to close". */
    closeZone: Float = 0.14f,
    /** Fling velocity out of the finger, px/s (positive = down), so the pager can carry it into the spring. */
    onFling: (Float) -> Unit = {},
    /** Izin memulai geser halaman untuk arah [dy] (negatif = ke atas). */
    canStart: (Float) -> Boolean = { true },
): Modifier = composed {
    val dragCb = rememberUpdatedState(onDrag)
    val settleCb = rememberUpdatedState(onSettle)
    val flingCb = rememberUpdatedState(onFling)
    val getPage = rememberUpdatedState(currentPage)
    val getLast = rememberUpdatedState(lastPage)
    val setPage = rememberUpdatedState(onPage)
    val isEnabled = rememberUpdatedState(enabled)
    val allowed = rememberUpdatedState(canStart)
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
            // The bottom strip belongs to "swipe up to close".
            if (down.position.y > size.height * (1f - closeZone)) return@awaitEachGesture
            var dx = 0f
            var dy = 0f
            var vertical = false
            val velocity = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (event.changes.size > 1 && !vertical) return@awaitEachGesture
                val delta = change.position - change.previousPosition
                dx += delta.x
                dy += delta.y
                velocity.addPosition(change.uptimeMillis, change.position)
                if (!vertical) {
                    if (abs(dx) > slop && abs(dx) > abs(dy)) return@awaitEachGesture
                    if (abs(dy) > slop * 1.2f && abs(dy) > abs(dx) * 1.2f) {
                        // Up needs a next page, down needs a previous one; otherwise the shade's own drag takes it (close / pull).
                        val canMove = if (dy < 0f) getPage.value() < getLast.value() else getPage.value() > 0
                        if (!canMove || !allowed.value(dy)) return@awaitEachGesture
                        vertical = true
                    }
                }
                if (vertical) { change.consume(); dragCb.value(dy) }
                if (!change.pressed) break
            }
            if (vertical) {
                val threshold = (size.height * 0.07f).coerceIn(56f, 160f)
                val vy = velocity.calculateVelocity().y
                val flick = abs(vy) > 900f && abs(dy) > slop * 2f
                val page = getPage.value()
                flingCb.value(vy)
                when {
                    dy < -threshold || (flick && vy < 0f) -> setPage.value((page + 1).coerceAtMost(getLast.value()))
                    dy > threshold || (flick && vy > 0f) -> setPage.value((page - 1).coerceAtLeast(0))
                    else -> settleCb.value()
                }
            }
        }
    }
}
