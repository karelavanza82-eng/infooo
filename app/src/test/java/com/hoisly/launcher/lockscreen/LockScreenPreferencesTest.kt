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
    }
}
