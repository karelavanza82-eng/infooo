package com.hoisly.launcher.lockscreen

import java.util.Locale

/** Hours and minutes as shown on the lock screen, already formatted. */
data class ClockParts(val hours: String, val minutes: String)

/** Pure formatting of the lock-screen clock: "09"/"07" in 24-hour mode, "9"/"07" in 12-hour mode. */
fun clockParts(hour: Int, minute: Int, is24Hour: Boolean): ClockParts {
    val h = hour.coerceIn(0, 23)
    val m = minute.coerceIn(0, 59)
    val shown = if (is24Hour) h else (h % 12).let { if (it == 0) 12 else it }
    val hours = if (is24Hour) String.format(Locale.ROOT, "%02d", shown) else shown.toString()
    return ClockParts(hours, String.format(Locale.ROOT, "%02d", m))
}

/** Fonts offered for the clock. [key] is what is stored; unknown keys fall back to [SfBold]. */
enum class ClockFont(val key: String) {
    SfRegular("SF_REGULAR"), SfMedium("SF_MEDIUM"), SfBold("SF_BOLD"),
    InterRegular("INTER_REGULAR"), InterMedium("INTER_MEDIUM"), InterBold("INTER_BOLD"),
    Custom("CUSTOM");

    companion object {
        fun fromKey(key: String): ClockFont = entries.firstOrNull { it.key == key } ?: SfBold
    }
}

/** Horizontal alignment of the date and the clock. [bias] follows Compose: -1 start, 0 centre, 1 end. */
enum class ClockAlign(val key: String, val bias: Float) {
    Start("START", -1f), Center("CENTER", 0f), End("END", 1f);

    companion object {
        fun fromKey(key: String): ClockAlign = entries.firstOrNull { it.key == key } ?: Center
    }
}

/** What a bottom corner button does. */
enum class LockShortcut(val key: String) {
    None("NONE"), Flashlight("FLASHLIGHT"), Camera("CAMERA");

    companion object {
        fun fromKey(key: String, fallback: LockShortcut): LockShortcut = entries.firstOrNull { it.key == key } ?: fallback
    }
}

/** Which part of the lock screen the editor sheet is editing. */
enum class LockEditTarget { Date, Clock, Utilities }

const val WHITE: Long = 0xFFFFFFFF

/** Colour choices shown under the Date and Clock editors, as ARGB longs. */
val LockSwatches: List<Long> = listOf(WHITE, 0xFF000000, 0xFF7ED3FF, 0xFFA8EFB4, 0xFFFFC76B, 0xFFFF7BE5)

/** Spacing sliders run from -40 to 40 dp; the stretch slider from 1x to 2.4x. */
const val MIN_SPACING = -40f
const val MAX_SPACING = 40f
const val MIN_STRETCH = 1f
const val MAX_STRETCH = 2.4f
const val MIN_CLOCK_SIZE = 0.6f
const val MAX_CLOCK_SIZE = 1.2f
