package com.hoisly.launcher.ui.icon

import com.hoisly.launcher.settings.SettingsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PackColorTest {
    @Test
    fun defaultIsNoneAndAddsNothingToTheCacheKey() {
        assertTrue(PackColor.None.isNone)
        assertEquals("", PackColor.None.key)
    }

    @Test
    fun anyAdjustmentChangesTheCacheKey() {
        val a = PackColor(tintAmount = 1f)
        assertFalse(a.isNone)
        assertNotEquals(a.key, a.copy(hue = 30f).key)
        assertNotEquals(a.key, a.copy(tint = 0xFFFF5A5F.toInt()).key)
    }

    @Test
    fun settingsAreClamped() {
        val s = SettingsState(packHue = 999f, packSaturation = -3f, packBrightness = 9f, packTintAmount = Float.NaN).sanitized()
        assertEquals(180f, s.packHue)
        assertEquals(0f, s.packSaturation)
        assertEquals(0.5f, s.packBrightness)
        assertEquals(0f, s.packTintAmount)
    }
}
