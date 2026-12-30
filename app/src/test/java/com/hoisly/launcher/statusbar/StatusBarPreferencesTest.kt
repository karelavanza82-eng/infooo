package com.hoisly.launcher.statusbar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class StatusBarPreferencesTest {
    @Test
    fun emptyStoreIsOffWithDefaults() {
        assertEquals(StatusBarPreferences(), StatusBarPreferences.fromStored(emptyMap<String, Any>()))
        org.junit.Assert.assertTrue(StatusBarPreferences.fromStored(emptyMap<String, Any>()).enabled)
    }

    @Test
    fun roundTripsEveryValue() {
        val custom = StatusBarPreferences(
            enabled = true, colorMode = StatusBarColorMode.White, showSilent = false, showSignal = false,
            showNetworkLabel = false, showWifi = false, showBattery = false, hideInLandscape = false, hideSystemIcons = true,
            clockScale = 0.9f, clockPadding = 18f, clockVerticalOffset = 2f,
            scale = 1.2f, sidePadding = 30f, verticalOffset = -4f,
            duoScale = 1.35f, duoPadding = 12f, duoVerticalOffset = 5f, clockWeight = 700,
            clockDuoScale = 1.25f, clockDuoPadding = 30f, clockDuoVerticalOffset = -3f, clockDuoWeight = 500,
            batteryTheme = 4, wifiTheme = 3, signalTheme = 1, clockTheme = 0, airplaneTheme = 4,
            signalStyle = 1, wifiStyle = 1, batteryStyle = 1, duoMode = true,
        )
        assertEquals(custom, StatusBarPreferences.fromStored(custom.storedValues()))
    }

    @Test
    fun invalidValuesFallBackAndNumbersAreClamped() {
        val parsed = StatusBarPreferences.fromStored(
            mapOf("sb_color_mode" to "Neon", "sb_scale" to 9f, "sb_side_padding" to Float.NaN, "sb_clock_weight" to 650, "sb_enabled" to "yes"),
        )
        assertEquals(StatusBarColorMode.Auto, parsed.colorMode)
        assertEquals(StatusBarPreferences.SCALE_RANGE.endInclusive, parsed.scale)
        assertEquals(StatusBarPreferences.DEFAULT_SIDE_PADDING, parsed.sidePadding)
        assertEquals(StatusBarPreferences.DEFAULT_CLOCK_WEIGHT, parsed.clockWeight)
        assertFalse(parsed.enabled)
    }

    @Test
    fun upgradeKeepsTheOldSingleLayoutForEverySet() {
        // Prefs saved before the sets were split only have the legacy keys.
        val parsed = StatusBarPreferences.fromStored(
            mapOf("sb_scale" to 1.2f, "sb_side_padding" to 30f, "sb_vertical_offset" to -4f),
        )
        assertEquals(1.2f, parsed.scale)
        assertEquals(1.2f, parsed.clockScale)
        assertEquals(1.2f, parsed.duoScale)
        assertEquals(30f, parsed.clockPadding)
        assertEquals(30f, parsed.duoPadding)
        assertEquals(-4f, parsed.clockVerticalOffset)
        assertEquals(-4f, parsed.duoVerticalOffset)
    }

    @Test
    fun clockNormalAndDuoSetsAreIndependent() {
        val base = StatusBarPreferences()
        val changed = base.copy(duoScale = 1.4f, duoPadding = 9f, duoVerticalOffset = -6f)
        assertEquals(base.clockScale, changed.clockScale)
        assertEquals(base.scale, changed.scale)
        assertEquals(base.sidePadding, changed.sidePadding)
        val reloaded = StatusBarPreferences.fromStored(changed.copy(clockScale = 0.8f).storedValues())
        assertEquals(0.8f, reloaded.clockScale)
        assertEquals(base.scale, reloaded.scale)
        assertEquals(1.4f, reloaded.duoScale)
    }

    @Test
    fun duoClockSetIsIndependentAndStartsFromTheNormalClock() {
        val upgraded = StatusBarPreferences.fromStored(mapOf("sb_clock_scale" to 1.1f, "sb_clock_vertical" to 2f, "sb_clock_weight" to 700))
        assertEquals(1.1f, upgraded.clockDuoScale)
        assertEquals(2f, upgraded.clockDuoVerticalOffset)
        assertEquals(700, upgraded.clockDuoWeight)
        assertEquals(StatusBarPreferences.DEFAULT_SIDE_PADDING, upgraded.clockDuoPadding)
        val changed = upgraded.copy(clockDuoScale = 1.4f)
        assertEquals(upgraded.clockScale, changed.clockScale)
    }

    @Test
    fun elementSizesAreIndependentAndSurviveStorage() {
        val changed = StatusBarPreferences().withElementScale("bluetooth", false, 1.4f).withElementScale("vpn", true, 0.8f)
        val reloaded = StatusBarPreferences.fromStored(changed.storedValues())
        assertEquals(1.4f, reloaded.elementScale("bluetooth", false), 0f)
        assertEquals(1f, reloaded.elementScale("bluetooth", true), 0f)
        assertEquals(1f, reloaded.elementScale("alarm", false), 0f)
        assertEquals(0.8f, reloaded.elementScale("vpn", true), 0f)
    }

    @Test
    fun elementOffsetsAreIndependentPerIconAndModeAndSurviveStorage() {
        val changed = StatusBarPreferences()
            .withElementOffsetX("location", false, 6f)
            .withElementOffsetY("location", false, -3f)
            .withElementOffsetX("battery", true, 99f) // clamped to the range
        val reloaded = StatusBarPreferences.fromStored(changed.storedValues())
        assertEquals(6f, reloaded.elementOffsetX("location", false), 0f)
        assertEquals(-3f, reloaded.elementOffsetY("location", false), 0f)
        assertEquals(0f, reloaded.elementOffsetX("location", true), 0f)
        assertEquals(0f, reloaded.elementOffsetX("wifi", false), 0f)
        assertEquals(StatusBarPreferences.ELEMENT_OFFSET_X_RANGE.endInclusive, reloaded.elementOffsetX("battery", true), 0f)
    }
}
