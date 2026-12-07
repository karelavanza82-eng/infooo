package com.hoisly.launcher.lockscreen

import org.junit.Assert.assertEquals
import org.junit.Test

class LockScreenPreferencesTest {
    @Test fun clockBrightnessIsClamped() {
        assertEquals(1f, LockScreenPreferences(clockBrightness = 4f).normalized().clockBrightness, 0f)
        assertEquals(0f, LockScreenPreferences(clockBrightness = -2f).normalized().clockBrightness, 0f)
    }

    @Test fun defaultsAreTheFixedGlassLook() {
        val d = LockScreenPreferences()
        assertEquals(DEFAULT_CLOCK_BRIGHTNESS, d.clockBrightness, 0f)
        assertEquals("", d.wallpaperUri)
        assertEquals(false, d.aodEnabled)
        assertEquals(true, d.copy(aodEnabled = true).normalized().aodEnabled)
    }

    @Test fun clockDimensionsAreClamped() {
        val normalized = LockScreenPreferences(clockWidthFraction = 2f, clockHeightFraction = -1f).normalized()
        assertEquals(MAX_CLOCK_WIDTH_FRACTION, normalized.clockWidthFraction, 0f)
        assertEquals(MIN_CLOCK_HEIGHT_FRACTION, normalized.clockHeightFraction, 0f)
        assertEquals(DEFAULT_CLOCK_WIDTH_FRACTION, LockScreenPreferences().clockWidthFraction, 0f)
        assertEquals(DEFAULT_CLOCK_HEIGHT_FRACTION, LockScreenPreferences().clockHeightFraction, 0f)
    }

    @Test fun clockOffsetIsClampedAndOnlyMovesDown() {
        assertEquals(MAX_CLOCK_OFFSET_Y, LockScreenPreferences(clockOffsetY = 999f).normalized().clockOffsetY, 0f)
        assertEquals(MIN_CLOCK_OFFSET_Y, LockScreenPreferences(clockOffsetY = -40f).normalized().clockOffsetY, 0f)
        assertEquals(DEFAULT_CLOCK_OFFSET_Y, LockScreenPreferences().clockOffsetY, 0f)
    }
}
