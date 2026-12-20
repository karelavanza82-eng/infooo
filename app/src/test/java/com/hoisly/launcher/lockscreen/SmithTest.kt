package com.hoisly.launcher.lockscreen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmithTest {
    @Test
    fun textOutsideBracesStaysAndBadTokensStay() {
        assertEquals("hai ✨ {Q}", smithResolve("hai ✨ {Q}", 0L, null))
        assertEquals("tanpa token", smithResolve("tanpa token", 0L, null))
    }

    @Test
    fun dateTokensFollowTheGivenTime() {
        // 2026-06-21 (mid year, so every time zone gives the same year)
        assertEquals("📅 2026", smithResolve("📅 {yyyy}", 1_782_000_000_000L, null))
    }

    @Test
    fun liveTokensAreDashesWithoutLiveData() {
        assertEquals("--%", smithResolve("{bat}", 0L, null))
    }

    @Test
    fun smithKindsFitTheirOwnSlotSizeOnly() {
        assertTrue(kindFits("smr_ab12cd34", false))
        assertFalse(kindFits("smr_ab12cd34", true))
        assertTrue(kindFits("smt_ab12cd34", true))
        assertFalse(kindFits("smt_ab12cd34", false))
        assertEquals(listOf("smt_ab12cd34", "bat"), decodeSlots("t:smt_ab12cd34,r:bat").map { it.kind })
    }
}
