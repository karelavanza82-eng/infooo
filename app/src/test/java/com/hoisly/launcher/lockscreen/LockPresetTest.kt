package com.hoisly.launcher.lockscreen

import org.junit.Assert.assertEquals
import org.junit.Test

class LockPresetTest {
    @Test fun unknownIdFallsBackToIosGlass() {
        assertEquals(LockPreset.IOS_GLASS, LockPreset.from("nope"))
        assertEquals(LockPreset.IOS_GLASS, LockPreset.from(""))
    }

    @Test fun everyPresetRoundTripsThroughItsId() {
        LockPreset.values().forEach { assertEquals(it, LockPreset.from(it.id)) }
    }

    @Test fun normalizedKeepsValidPresetAndClipsTexts() {
        val p = LockScreenPreferences(preset = LockPreset.COLOROS_V3.id, ownerName = "x".repeat(80), bannerText = "y".repeat(80)).normalized()
        assertEquals(LockPreset.COLOROS_V3.id, p.preset)
        assertEquals(MAX_LOCK_TEXT, p.ownerName.length)
        assertEquals(MAX_LOCK_TEXT, p.bannerText.length)
        assertEquals(LockPreset.IOS_GLASS.id, LockScreenPreferences(preset = "bad").normalized().preset)
    }

    @Test fun pickerOffersOnlyHoisly1AndHoisly2() {
        assertEquals(listOf(LockPreset.IOS_GLASS, LockPreset.HOISLY_2), LockPreset.picker)
        assertEquals("Hoisly 1", LockPreset.IOS_GLASS.label)
        assertEquals("Hoisly 2", LockPreset.HOISLY_2.label)
        assertEquals(LockPreset.HOISLY_2, LockPreset.from("hoisly_2"))
    }

    @Test fun switchingPresetKeepsEachPresetsOwnClockGeometry() {
        val one = LockScreenPreferences(clockStretchX = 1.2f, clockStretchY = 0.8f, clockWeight = 0.3f, clockGapDp = 40f)
        val two = one.withPreset(LockPreset.HOISLY_2.id)
        assertEquals(LockPreset.HOISLY_2.id, two.preset)
        // Hoisly 2 starts from its own defaults ...
        assertEquals(1f, two.clockStretchX, 0f)
        assertEquals(CLOCK_GAP_AUTO, two.clockGapDp, 0f)
        // ... and the Hoisly 1 values are put away, then come back.
        val back = two.copy(clockStretchY = 1.4f).withPreset(LockPreset.IOS_GLASS.id)
        assertEquals(1.2f, back.clockStretchX, 0f)
        assertEquals(0.8f, back.clockStretchY, 0f)
        assertEquals(40f, back.clockGapDp, 0f)
        assertEquals(1.4f, back.altClockStretchY, 0f)
        assertEquals(one.withPreset(one.preset), one)
    }
}
