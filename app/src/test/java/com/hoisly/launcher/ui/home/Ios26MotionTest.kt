package com.hoisly.launcher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Ios26MotionTest {
    private val e = FloatArray(3)

    @Test
    fun open_starts_on_icon_and_ends_full_screen() {
        Ios26Motion.edgeProgress(0f, closing = false, out = e)
        assertEquals(0f, e[0], 1e-4f); assertEquals(0f, e[1], 1e-4f); assertEquals(0f, e[2], 1e-4f)
        Ios26Motion.edgeProgress(1f, closing = false, out = e)
        assertEquals(1f, e[0], 1e-4f); assertEquals(1f, e[1], 1e-4f); assertEquals(1f, e[2], 1e-4f)
    }

    @Test
    fun open_lead_edge_is_ahead_of_sides_and_trailing_edge() {
        for (p in listOf(0.1f, 0.2f, 0.3f, 0.4f)) {
            Ios26Motion.edgeProgress(p, closing = false, out = e)
            assertTrue("lead >= side at $p", e[0] >= e[1])
            assertTrue("side >= trail at $p", e[1] >= e[2])
        }
    }

    @Test
    fun close_trailing_edge_returns_first() {
        Ios26Motion.edgeProgress(0.6f, closing = true, out = e)
        assertTrue(e[2] < e[0])
        Ios26Motion.edgeProgress(1f, closing = true, out = e)
        assertEquals(1f, e[0], 1e-4f)
        Ios26Motion.edgeProgress(0f, closing = true, out = e)
        assertEquals(0f, e[2], 1e-4f)
    }

    @Test
    fun keystone_is_gone_at_both_ends() {
        assertEquals(0f, Ios26Motion.keystone(0f), 1e-4f)
        assertEquals(0f, Ios26Motion.keystone(1f), 1e-4f)
        assertTrue(Ios26Motion.keystone(0.4f) > 0.5f)
    }

    @Test
    fun upper_half_icons_are_mirrored_dock_icons_are_not() {
        assertTrue(Ios26Motion.mirrored(200f, 2000f))
        assertFalse(Ios26Motion.mirrored(1900f, 2000f))
    }
}
