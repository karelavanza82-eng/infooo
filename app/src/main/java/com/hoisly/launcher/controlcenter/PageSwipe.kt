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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import kotlin.math.abs

/**
 * Areas of the shade that own their own horizontal drag (seek bar, sliders, the page rail).
 * A swipe that starts inside one of them is never taken as "next / previous page".
 */
internal class SwipeZones {
    private val rects = HashMap<Any, Rect>()
    fun set(key: Any, rect: Rect) { rects[key] = rect }
    fun remove(key: Any) { rects.remove(key) }
    fun contains(point: Offset): Boolean = rects.values.any { it.contains(point) }
}

internal val LocalSwipeZones = compositionLocalOf<SwipeZones?> { null }

/** Marks this element as a horizontal-drag owner (slider, seek bar): page swipes ignore it. */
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
 * Horizontal swipe between the Control Center pages.
 *
 * The old handler waited for an unconsumed finger-down, so it never saw a swipe that began on a tile
 * (clickable tiles consume the down). In landscape the tiles fill nearly the whole screen, which is why
 * swiping did nothing there. This one watches the Initial pass: it only decides, after the touch slop,
 * whether the finger moves mainly sideways, and then takes the gesture (tiles are cancelled, no click).
 *
 * - Vertical drags are left alone (panel pull, brightness / volume sliders).
 * - On the first page a swipe to the right is left alone, so the pager can reveal the notifications.
 * - Swipes that start on a [swipeExempt] element are left alone.
 */
internal fun Modifier.pageSwipe(
    zones: SwipeZones,
    currentPage: () -> Int,
    lastPage: () -> Int,
    onPage: (Int) -> Unit,
): Modifier = composed {
    val getPage = rememberUpdatedState(currentPage)
    val getLast = rememberUpdatedState(lastPage)
    val setPage = rememberUpdatedState(onPage)
    val origin = remember { FloatArray(2) }
    this
        .onGloballyPositioned {
            val p = it.positionInRoot()
            origin[0] = p.x
            origin[1] = p.y
        }
        .pointerInput(zones) {
            val slop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (zones.contains(Offset(down.position.x + origin[0], down.position.y + origin[1]))) return@awaitEachGesture
                var dx = 0f
                var dy = 0f
                var swiping = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    // Two fingers = pinch or something else, not a page swipe.
                    if (!swiping && event.changes.size > 1) return@awaitEachGesture
                    dx += change.position.x - change.previousPosition.x
                    dy += change.position.y - change.previousPosition.y
                    if (!swiping) {
                        if (abs(dy) > slop && abs(dy) > abs(dx)) return@awaitEachGesture
                        if (abs(dx) > slop * 1.5f && abs(dx) > abs(dy) * 1.5f) {
                            val canMove = if (dx < 0f) getPage.value() < getLast.value() else getPage.value() > 0
                            if (!canMove) return@awaitEachGesture
                            swiping = true
                        }
                    }
                    if (swiping) change.consume()
                    if (!change.pressed) break
                }
                if (swiping) {
                    val threshold = (size.width * 0.10f).coerceAtMost(220f)
                    val page = getPage.value()
                    when {
                        dx < -threshold -> setPage.value((page + 1).coerceAtMost(getLast.value()))
                        dx > threshold -> setPage.value((page - 1).coerceAtLeast(0))
                    }
                }
            }
        }
}
