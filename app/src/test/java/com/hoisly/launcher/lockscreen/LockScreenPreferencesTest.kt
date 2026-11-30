package com.hoisly.launcher.lockscreen

import org.junit.Assert.assertEquals
import org.junit.Test

class LockScreenPreferencesTest {
    @Test fun normalizeClampsEditorValues() {
        val prefs = LockScreenPreferences(
            clockOpacity = 4f,
            dateOpacity = -2f,
            clockSize = 9f,
            clockStretch = 0f,
            wallpaperBlur = 90f,
            dim = 2f,
            notificationLimit = 20,
        ).normalized()
        assertEquals(1f, prefs.clockOpacity, 0f)
        assertEquals(0.1f, prefs.dateOpacity, 0f)
        assertEquals(MAX_CLOCK_SIZE, prefs.clockSize, 0f)
        assertEquals(MIN_STRETCH, prefs.clockStretch, 0f)
        assertEquals(24f, prefs.wallpaperBlur, 0f)
        assertEquals(0.6f, prefs.dim, 0f)
        assertEquals(6, prefs.notificationLimit)
        assertEquals("WEATHER", prefs.belowClockWidget)
    }

    @Test fun notificationLimitDefaultsAndMinimumAreSafe() {
        assertEquals(3, LockScreenPreferences().notificationLimit)
        assertEquals(1, LockScreenPreferences(notificationLimit = 0).normalized().notificationLimit)
        assertEquals("WEATHER", LockScreenPreferences(belowClockWidget = "invalid").normalized().belowClockWidget)
    }
}
