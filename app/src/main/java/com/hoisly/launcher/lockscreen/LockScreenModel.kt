package com.hoisly.launcher.lockscreen

import java.util.Locale

/** Hours and minutes as shown on the lock screen, already formatted. */
data class ClockParts(val hours: String, val minutes: String) {
    /** "03:50" — the exact text the glass clock draws (hours always two digits). */
    val text: String get() = "$hours:$minutes"
}

/**
 * Pure formatting of the lock-screen clock: hours and minutes are ALWAYS two digits ("09:07", "03:01"),
 * in 24-hour mode as well as in 12-hour mode, so the glass clock never changes its width at 9:59 -> 10:00.
 */
fun clockParts(hour: Int, minute: Int, is24Hour: Boolean): ClockParts {
    val h = hour.coerceIn(0, 23)
    val m = minute.coerceIn(0, 59)
    val shown = if (is24Hour) h else (h % 12).let { if (it == 0) 12 else it }
    val hours = String.format(Locale.ROOT, "%02d", shown)
    return ClockParts(hours, String.format(Locale.ROOT, "%02d", m))
}

/** Remaining-time label of the music widget, "m:ss". */
fun mediaTime(milliseconds: Long): String {
    val seconds = (milliseconds / 1000L).coerceAtLeast(0L)
    return String.format(Locale.ROOT, "%d:%02d", seconds / 60L, seconds % 60L)
}
