package com.hoisly.launcher.lockscreen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockWidgetCatalogTest {
    @Test fun parseKeepsOrderAndDropsUnknownAndDuplicates() {
        assertEquals(listOf("rain_wide", "date_circle"), LockWidgetCatalog.parse("rain_wide, bogus,date_circle,rain_wide"))
        assertEquals(emptyList<String>(), LockWidgetCatalog.parse("-"))
    }

    @Test fun widthBudgetIsEnforced() {
        // 150 + 8 + 64 = 222 fits, a third round widget (222 + 8 + 64) does not.
        assertTrue(LockWidgetCatalog.fits(listOf("rain_wide", "rain_ring")))
        assertFalse(LockWidgetCatalog.fits(listOf("rain_wide", "rain_ring", "date_circle")))
        assertTrue(LockWidgetCatalog.fits(listOf("date_circle", "clock_circle", "rain_ring")))
        assertFalse(LockWidgetCatalog.fits(listOf("info", "alarm")))
    }

    @Test fun canAddRespectsBudgetAndDuplicates() {
        assertTrue(LockWidgetCatalog.canAdd(listOf("rain_wide"), "rain_ring"))
        assertFalse(LockWidgetCatalog.canAdd(listOf("rain_wide", "rain_ring"), "date_circle"))
        assertFalse(LockWidgetCatalog.canAdd(listOf("rain_wide"), "rain_wide"))
        assertFalse(LockWidgetCatalog.canAdd(emptyList(), "nope"))
    }

    @Test fun encodeMarksAnEmptyChoice() {
        assertEquals("-", LockWidgetCatalog.encode(emptyList()))
        assertEquals("info,ring_day", LockWidgetCatalog.encode(listOf("info", "ring_day")))
        // The widget that no longer fits is skipped, the earlier ones stay.
        assertEquals("info,date_circle", LockWidgetCatalog.encode(listOf("info", "alarm", "date_circle")))
    }

    @Test fun preferencesFallBackToTheLegacySingleWidget() {
        val legacy = LockScreenPreferences(lockWidgetKind = "ring_day").normalized()
        assertEquals(listOf("ring_day"), legacy.widgetList)
        val chosen = LockScreenPreferences(lockWidgets = "rain_wide,rain_ring,date_circle").normalized()
        assertEquals(listOf("rain_wide", "rain_ring"), chosen.widgetList)
        assertEquals(emptyList<String>(), LockScreenPreferences(lockWidgets = "-").normalized().widgetList)
    }
}
