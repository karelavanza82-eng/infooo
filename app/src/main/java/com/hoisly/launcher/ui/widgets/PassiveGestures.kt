package com.hoisly.launcher.ui.widgets

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Why tapping the TEXT of the clock widgets did nothing: a child that runs `detectTapGestures` consumes the touch, so the
 * home screen (which owns "tap a widget") never saw a tap that landed on the child's area. This long-press detector only
 * WATCHES: it never consumes anything, so a tap anywhere on the widget (digits, ring, date, empty space) reaches the home.
 *
 * It fires a little before the home's own long-press and tells it through [WidgetCustomizeBridge], so the widget's own
 * settings open instead of the generic widget menu.
 */
internal fun Modifier.passiveLongPress(key: Any?, widgetId: String, onLongPress: () -> Unit): Modifier = pointerInput(key) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val timeout = (viewConfiguration.longPressTimeoutMillis - 40L).coerceAtLeast(120L)
        val slop = viewConfiguration.touchSlop
        val stillHeld = withTimeoutOrNull<Boolean>(timeout) {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull false
                if (!change.pressed) return@withTimeoutOrNull false
                if ((change.position - down.position).getDistance() > slop) return@withTimeoutOrNull false
            }
            @Suppress("UNREACHABLE_CODE")
            false
        }
        // null = the timeout ran out while the finger was still down and still: a long press.
        if (stillHeld == null) {
            WidgetCustomizeBridge.mark(widgetId)
            onLongPress()
        }
    }
}

/** Lets a widget claim a long press for its own settings, so the home screen does not also open its generic menu. */
internal object WidgetCustomizeBridge {
    @Volatile private var lastId: String? = null
    @Volatile private var at = 0L

    fun mark(id: String) { lastId = id; at = SystemClock.uptimeMillis() }

    /** True when the widget itself handled a long press a moment ago; reading it clears it. */
    fun consumeIfHandled(id: String): Boolean {
        val handled = id == lastId && SystemClock.uptimeMillis() - at < 1500L
        if (handled) lastId = null
        return handled
    }
}
