package com.hoisly.launcher.lockscreen

import org.junit.Assert.assertEquals
import org.junit.Test

class LockPresetTest {
    @Test fun unknownIdFallsBackToIosGlass() {
        assertEquals(LockPreset.IOS_GLASS, LockPreset.from("nope"))
        assertEquals(LockPreset.IOS_GLASS, LockPreset.from(""))
    }

    @Test fun everyPresetRoundTripsThroughItsId() {
        LockPreset.values().filter { it != LockPreset.HOISLY_2 && it != LockPreset.HOISLY_3 }
            .forEach { assertEquals(it, LockPreset.from(it.id)) }
    }

    @Test fun normalizedKeepsValidPresetAndClipsTexts() {
        val p = LockScreenPreferences(preset = LockPreset.COLOROS_V3.id, ownerName = "x".repeat(80), bannerText = "y".repeat(80)).normalized()
        assertEquals(LockPreset.COLOROS_V3.id, p.preset)
        assertEquals(MAX_LOCK_TEXT, p.ownerName.length)
        assertEquals(MAX_LOCK_TEXT, p.bannerText.length)
        assertEquals(LockPreset.IOS_GLASS.id, LockScreenPreferences(preset = "bad").normalized().preset)
    }

    @Test fun pickerOffersOnlyHoisly1AndRemovedPresetsFallBack() {
        assertEquals(listOf(LockPreset.IOS_GLASS), LockPreset.picker)
        assertEquals("Hoisly 1", LockPreset.IOS_GLASS.label)
        assertEquals(LockPreset.IOS_GLASS, LockPreset.from("hoisly_2"))
        assertEquals(LockPreset.IOS_GLASS, LockPreset.from("hoisly_3"))
        assertEquals(LockPreset.IOS_GLASS.id, LockScreenPreferences(preset = "hoisly_2").normalized().preset)
        assertEquals(LockPreset.IOS_GLASS.id, LockScreenPreferences(preset = "hoisly_3").normalized().preset)
    }

    @Test fun parkedClockSlotsSurviveEncoding() {
        val map = mapOf(LockPreset.HOISLY_3.id to ClockSlot(0.7f, 1.1f, 0.25f, 90f), LockPreset.IOS_GLASS.id to ClockSlot())
        assertEquals(map, ClockSlot.decodeAll(ClockSlot.encodeAll(map)))
        assertEquals(null, ClockSlot.decodeAll(null))
    }

    @Test fun hoisly3WidgetTextsAreClipped() {
        val w = Hoisly3Widget(days = "9".repeat(80), title = "T".repeat(80)).normalized()
        assertEquals(MAX_H3_TEXT, w.days.length)
        assertEquals(MAX_H3_TEXT, w.title.length)
        assertEquals("Bahrain GP", Hoisly3Widget().title)
    }

    @Test fun clockWidgetAutoIsTheHoisly3RowOnlyOnHoisly3() {
        assertEquals("h3_row", resolveClockWidget(LOCK_CLOCK_WIDGET_AUTO, h3 = true))
        assertEquals(LOCK_WIDGET_NONE, resolveClockWidget(LOCK_CLOCK_WIDGET_AUTO, h3 = false))
        assertEquals("ring_day", resolveClockWidget("ring_day", h3 = true))
        assertEquals("h3_prayer", resolveClockWidget("h3_prayer", h3 = false))
    }

    @Test fun everyWidgetCanGoInEverySlot() {
        val p = LockScreenPreferences(lockWidgetKind = "h3_countdown", clockWidget = "info").normalized()
        assertEquals("h3_countdown", p.lockWidgetKind)
        assertEquals("info", p.clockWidget)
        val none = LockScreenPreferences(lockWidgetKind = LOCK_WIDGET_NONE, clockWidget = LOCK_WIDGET_NONE).normalized()
        assertEquals(LOCK_WIDGET_NONE, none.lockWidgetKind)
        assertEquals(LOCK_WIDGET_NONE, none.clockWidget)
        val bad = LockScreenPreferences(lockWidgetKind = "x", clockWidget = "y").normalized()
        assertEquals("info", bad.lockWidgetKind)
        assertEquals(LOCK_CLOCK_WIDGET_AUTO, bad.clockWidget)
    }
}
