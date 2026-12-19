package com.hoisly.launcher.lockscreen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LockWidgetSlotsTest {
    @Test fun plainByDefault() {
        assertTrue(decodeSlots("").isEmpty())
        assertTrue(decodeSlots("junk").isEmpty())
    }

    @Test fun roundTakesOneAreaAndWideTakesTwo() {
        val a = addSlot(emptyList(), false)!!
        val b = addSlot(a, true)!!
        assertEquals(3, slotAreas(b))
    }

    @Test fun neverMoreThanFourAreas() {
        val two = addSlot(addSlot(emptyList(), true)!!, true)!!
        assertEquals(4, slotAreas(two))
        assertNull(addSlot(two, false))
        val threeRound = addSlot(addSlot(addSlot(emptyList(), false)!!, false)!!, false)!!
        assertNull(addSlot(threeRound, true))
        assertEquals(4, slotAreas(addSlot(threeRound, false)!!))
    }

    @Test fun widgetMustFitTheSlotSize() {
        val round = listOf(LockSlot(false))
        assertEquals("bat", setSlotKind(round, 0, "bat")[0].kind)
        // "wea" only exists as a text widget, so a round slot refuses it
        assertEquals("", setSlotKind(round, 0, "wea")[0].kind)
    }

    @Test fun saveAndLoadKeepsSlots() {
        val slots = listOf(LockSlot(false, "bat"), LockSlot(true, "clk"), LockSlot(false))
        assertEquals(slots, decodeSlots(encodeSlots(slots)))
    }

    @Test fun removeSlotFreesItsAreas() {
        val slots = listOf(LockSlot(true, "clk"), LockSlot(false))
        assertEquals(1, slotAreas(removeSlot(slots, 0)))
    }

    @Test fun overflowingSavedDataIsCut() {
        assertEquals(4, slotAreas(decodeSlots("t:,t:,r:")))
    }
}
