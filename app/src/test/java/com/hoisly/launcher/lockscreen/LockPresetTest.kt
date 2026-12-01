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
}
