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

    @Test fun pickerOffersHoisly1Hoisly2AndHoisly3() {
        assertEquals(listOf(LockPreset.IOS_GLASS, LockPreset.HOISLY_2, LockPreset.HOISLY_3), LockPreset.picker)
        assertEquals("Hoisly 3", LockPreset.HOISLY_3.label)
        assertEquals(LockPreset.HOISLY_3, LockPreset.from("hoisly_3"))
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
        assertEquals(1.4f, back.parkedClocks.getValue(LockPreset.HOISLY_2.id).stretchY, 0f)
        assertEquals(one.withPreset(one.preset), one)
    }

    @Test fun threePresetsEachKeepTheirOwnClockGeometry() {
        val one = LockScreenPreferences(clockStretchX = 1.2f, clockGapDp = 40f)
        val three = one.withPreset(LockPreset.HOISLY_3.id).copy(clockStretchX = 0.7f, clockGapDp = 90f)
        val two = three.withPreset(LockPreset.HOISLY_2.id)
        // Hoisly 2 was never touched: defaults, not the values of Hoisly 1 or 3.
        assertEquals(1f, two.clockStretchX, 0f)
        assertEquals(CLOCK_GAP_AUTO, two.clockGapDp, 0f)
        val backToThree = two.withPreset(LockPreset.HOISLY_3.id)
        assertEquals(0.7f, backToThree.clockStretchX, 0f)
        assertEquals(90f, backToThree.clockGapDp, 0f)
        val backToOne = backToThree.withPreset(LockPreset.IOS_GLASS.id)
        assertEquals(1.2f, backToOne.clockStretchX, 0f)
        assertEquals(40f, backToOne.clockGapDp, 0f)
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
