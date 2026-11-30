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

/**
 * Fonts offered for the clock. [key] is what is stored; unknown keys fall back to [SfBold].
 *
 * Beyond the bundled .ttf files (SF, Inter), the rest are drawn from Android's own built-in
 * system type families (no font files, no network needed: [android.graphics.Typeface.create]
 * resolves "sans-serif-condensed" etc. straight from the OS) and from style variations
 * (bold/italic) of those families, so the picker offers 20+ clearly distinct looks.
 */
enum class ClockFont(val key: String) {
    SfRegular("SF_REGULAR"), SfMedium("SF_MEDIUM"), SfBold("SF_BOLD"),
    InterRegular("INTER_REGULAR"), InterMedium("INTER_MEDIUM"), InterBold("INTER_BOLD"),

    SansSerif("SYS_SANS"), SansSerifItalic("SYS_SANS_ITALIC"),
    SansSerifLight("SYS_SANS_LIGHT"), SansSerifMedium("SYS_SANS_MEDIUM"),
    SansSerifBlack("SYS_SANS_BLACK"), SansSerifThin("SYS_SANS_THIN"),
    SansSerifCondensed("SYS_SANS_CONDENSED"), SansSerifCondensedBold("SYS_SANS_CONDENSED_BOLD"),
    SansSerifCondensedLight("SYS_SANS_CONDENSED_LIGHT"), SansSerifCondensedMedium("SYS_SANS_CONDENSED_MEDIUM"),
    SansSerifSmallCaps("SYS_SANS_SMALLCAPS"),

    Serif("SYS_SERIF"), SerifBold("SYS_SERIF_BOLD"), SerifItalic("SYS_SERIF_ITALIC"),
    SerifMonospace("SYS_SERIF_MONOSPACE"),

    Monospace("SYS_MONOSPACE"), MonospaceBold("SYS_MONOSPACE_BOLD"),

    Casual("SYS_CASUAL"), Cursive("SYS_CURSIVE"),

    SansSerifCondensedBlackItalic("SYS_SANS_CONDENSED_BLACK_ITALIC"),

    Custom("CUSTOM");

    companion object {
        fun fromKey(key: String): ClockFont = entries.firstOrNull { it.key == key } ?: SfBold
    }
}

/**
 * The Android system type-family name and [android.graphics.Typeface] style a [ClockFont]
 * resolves to, for every entry that is not one of the bundled .ttf files or [ClockFont.Custom].
 */
fun ClockFont.systemFamilyAndStyle(): Pair<String, Int>? = when (this) {
    ClockFont.SansSerif -> "sans-serif" to android.graphics.Typeface.NORMAL
    ClockFont.SansSerifItalic -> "sans-serif" to android.graphics.Typeface.ITALIC
    ClockFont.SansSerifLight -> "sans-serif-light" to android.graphics.Typeface.NORMAL
    ClockFont.SansSerifMedium -> "sans-serif-medium" to android.graphics.Typeface.NORMAL
    ClockFont.SansSerifBlack -> "sans-serif-black" to android.graphics.Typeface.NORMAL
    ClockFont.SansSerifThin -> "sans-serif-thin" to android.graphics.Typeface.NORMAL
    ClockFont.SansSerifCondensed -> "sans-serif-condensed" to android.graphics.Typeface.NORMAL
    ClockFont.SansSerifCondensedBold -> "sans-serif-condensed" to android.graphics.Typeface.BOLD
    ClockFont.SansSerifCondensedLight -> "sans-serif-condensed-light" to android.graphics.Typeface.NORMAL
    ClockFont.SansSerifCondensedMedium -> "sans-serif-condensed-medium" to android.graphics.Typeface.NORMAL
    ClockFont.SansSerifCondensedBlackItalic -> "sans-serif-condensed" to (android.graphics.Typeface.BOLD_ITALIC)
    ClockFont.SansSerifSmallCaps -> "sans-serif-smallcaps" to android.graphics.Typeface.NORMAL
    ClockFont.Serif -> "serif" to android.graphics.Typeface.NORMAL
    ClockFont.SerifBold -> "serif" to android.graphics.Typeface.BOLD
    ClockFont.SerifItalic -> "serif" to android.graphics.Typeface.ITALIC
    ClockFont.SerifMonospace -> "serif-monospace" to android.graphics.Typeface.NORMAL
    ClockFont.Monospace -> "monospace" to android.graphics.Typeface.NORMAL
    ClockFont.MonospaceBold -> "monospace" to android.graphics.Typeface.BOLD
    ClockFont.Casual -> "casual" to android.graphics.Typeface.NORMAL
    ClockFont.Cursive -> "cursive" to android.graphics.Typeface.NORMAL
    else -> null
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

/** Direct vertical offset of the whole clock element, adjusted inline in the Font & Color sheet. */
const val MIN_CLOCK_OFFSET = -80f
const val MAX_CLOCK_OFFSET = 80f

/** Compatibility target enum for older lockscreen editor references during migration. */
enum class LockEditTarget { Date, Clock, Utilities }
