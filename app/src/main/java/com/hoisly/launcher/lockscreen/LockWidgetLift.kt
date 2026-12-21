package com.hoisly.launcher.lockscreen

import android.content.Context
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/** Vertical widget position per preset, in dp. Positive = raised, negative = lowered. */
internal object LockWidgetLift {
    private val keys = listOf("slots", "h2", "h3", "c1", "c2", "c3")
    private val values = keys.associateWith { mutableFloatStateOf(0f) }

    /** Which slot layout is on screen (set by the root, used by the editor drag). */
    var active = "slots"
    /** Highest lift for Hoisly 1 before the widgets would hit the clock. */
    var slotsMax by mutableStateOf(460f)

    private fun range(k: String) = when (k) {
        "slots" -> 0f..slotsMax
        "h2" -> -120f..160f
        "h3" -> -220f..0f
        "c1" -> 0f..170f
        "c2" -> 0f..130f
        else -> -110f..0f
    }

    fun get(k: String): Float = values.getValue(k).floatValue.coerceIn(range(k))
    fun dragBy(k: String, upDp: Float) { values.getValue(k).floatValue = (get(k) + upDp).coerceIn(range(k)) }

    private fun prefs(c: Context) = c.getSharedPreferences("lock_widget_lift", Context.MODE_PRIVATE)
    fun load(c: Context) = keys.forEach { values.getValue(it).floatValue = prefs(c).getFloat(it, 0f) }
    fun save(c: Context) = prefs(c).edit().apply { keys.forEach { putFloat(it, values.getValue(it).floatValue) } }.apply()
}

/** ColorOS presets have no edit mode: long-press the widget block and drag it. */
internal fun Modifier.liftable(key: String): Modifier = composed {
    val context = LocalContext.current
    offset { IntOffset(0, -LockWidgetLift.get(key).dp.roundToPx()) }.pointerInput(key) {
        detectDragGesturesAfterLongPress(
            onDragEnd = { LockWidgetLift.save(context) },
            onDragCancel = { LockWidgetLift.save(context) },
        ) { change, drag -> change.consume(); LockWidgetLift.dragBy(key, -drag.y.toDp().value) }
    }
}
