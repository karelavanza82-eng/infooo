package com.hoisly.launcher.statusbar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuoRingGeometryTest {
    private val g = DuoRingGeometry.TOP_GAP

    @Test fun gapIsSymmetricAroundTheTop() {
        val left = DuoRingGeometry.angleAt(DuoRingGeometry.leftLength(g) - 0.001f, g)
        val right = DuoRingGeometry.angleAt(DuoRingGeometry.leftLength(g), g)
        assertEquals(DuoRingGeometry.TOP - g / 2f, left, 0.01f)
        assertEquals(DuoRingGeometry.TOP + g / 2f, right, 0.01f)
    }

    @Test fun arcEndsWhereTheOldRingEnded() {
        val end = DuoRingGeometry.angleAt(DuoRingGeometry.total(g), g)
        assertEquals(DuoRingGeometry.START + DuoRingGeometry.SWEEP, end, 0.01f)
    }

    @Test fun noGapMatchesTheOriginalRing() {
        assertEquals(200f, DuoRingGeometry.angleAt(45f, 0f), 0.01f)
    }

    @Test fun fillExcludesTheGap() {
        assertEquals(DuoRingGeometry.total(g) / 2f, DuoRingGeometry.fillLength(50f, g, 0f), 0.01f)
        assertEquals(DuoRingGeometry.total(g), DuoRingGeometry.fillLength(100f, g, 0f), 0.01f)
    }

    @Test fun emptyBatteryKeepsAMinimumArc() {
        assertEquals(22f, DuoRingGeometry.fillLength(0f, g, 22f), 0.01f)
    }

    @Test fun headsetArcFillsFromTheLeftAndStaysAtTheBottom() {
        val (start, sweep) = DuoRingGeometry.headsetFill(50f, 1f)
        assertEquals(38f, sweep, 0.01f)
        assertEquals(90f, start, 0.01f)
        val closed = DuoRingGeometry.headsetFill(100f, 0f)
        assertTrue(closed.second == 0f)
    }
}
