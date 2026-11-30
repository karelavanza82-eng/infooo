package com.hoisly.launcher.lockscreen

import org.junit.Assert.assertEquals
import org.junit.Test

class LockScreenModelTest {
    @Test
    fun twentyFourHourClockPadsHours() {
        assertEquals(ClockParts("09", "07"), clockParts(9, 7, true))
        assertEquals(ClockParts("23", "59"), clockParts(23, 59, true))
    }

    @Test
    fun twelveHourClockHasNoLeadingZeroAndMidnightIsTwelve() {
        assertEquals(ClockParts("12", "05"), clockParts(0, 5, false))
        assertEquals(ClockParts("12", "00"), clockParts(12, 0, false))
        assertEquals(ClockParts("1", "30"), clockParts(13, 30, false))
    }

    @Test
    fun outOfRangeTimeIsClamped() {
        assertEquals(ClockParts("23", "00"), clockParts(99, -4, true))
    }

    @Test
    fun unknownStoredKeysFallBackToDefaults() {
        assertEquals(ClockFont.SfBold, ClockFont.fromKey("nope"))
        assertEquals(ClockFont.InterMedium, ClockFont.fromKey("INTER_MEDIUM"))
        assertEquals(ClockAlign.Center, ClockAlign.fromKey("nope"))
        assertEquals(1f, ClockAlign.fromKey("END").bias, 0f)
        assertEquals(LockShortcut.Camera, LockShortcut.fromKey("nope", LockShortcut.Camera))
    }

    @Test
    fun preferencesAreClampedToUsableRanges() {
        val p = LockScreenPreferences(
            clockOpacity = 5f, dateOpacity = -1f, clockSize = 9f, clockStretch = 0f,
            verticalSpacing = 500f, horizontalSpacing = -500f, wallpaperBlur = 99f, dim = 2f,
        ).normalized()
        assertEquals(1f, p.clockOpacity, 0f)
        assertEquals(0.1f, p.dateOpacity, 0f)
        assertEquals(MAX_CLOCK_SIZE, p.clockSize, 0f)
        assertEquals(MIN_STRETCH, p.clockStretch, 0f)
        assertEquals(MAX_SPACING, p.verticalSpacing, 0f)
        assertEquals(MIN_SPACING, p.horizontalSpacing, 0f)
        assertEquals(24f, p.wallpaperBlur, 0f)
        assertEquals(0.6f, p.dim, 0f)
    }
}
