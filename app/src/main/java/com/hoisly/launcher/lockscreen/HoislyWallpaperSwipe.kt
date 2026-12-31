package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Mode edit: geser widget ke atas / bawah = pindah posisi. Tidak merebut sentuhan lain. */
internal fun Modifier.hoislyEditGestures(
    enabled: Boolean,
    slots: () -> List<Rect>,
    onWidgetsTop: (Boolean) -> Unit,
): Modifier = if (!enabled) this else pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
        val onWidget = slots().any { it.inflate(24f).contains(down.position) }
        var end = down.position
        while (true) {
            val c = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id } ?: break
            end = c.position
            if (!c.pressed) break
        }
        val d = end - down.position
        val min = 64.dp.toPx()
        if (onWidget && abs(d.y) > min && abs(d.y) > abs(d.x)) onWidgetsTop(d.y < 0f)
    }
}
