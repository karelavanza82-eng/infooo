package com.hoisly.launcher.controlcenter

import org.junit.Assert.assertEquals
import org.junit.Test

class CcLayoutTest {
    @Test
    fun storedNameRoundTrips() {
        CcLayout.entries.forEach { assertEquals(it, CcLayout.fromStored(it.name)) }
    }

    @Test
    fun unknownOrMissingFallsBackToOriginalLayout() {
        assertEquals(CcLayout.Ios, CcLayout.fromStored(null))
        assertEquals(CcLayout.Ios, CcLayout.fromStored("nope"))
    }
}
