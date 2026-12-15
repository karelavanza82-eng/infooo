package com.hoisly.launcher.lockscreen

import org.junit.Assert.assertEquals
import org.junit.Test

class LockClockLayoutTest {
    private val delta = 0.01f

    @Test
    fun fitKeepsTheProportionsOfTheDigits() {
        val (w, h) = LockClockLayout.fit(400f, 300f, 200f, 100f)
        assertEquals(400f, w, delta)
        assertEquals(200f, h, delta)
    }

    @Test
    fun defaultStretchGivesTheOldLook() {
        val (w, h) = LockClockLayout.size(400f, 300f, 200f, 100f, 1f, 1f, 1000f, 1000f)
        assertEquals(400f, w, delta)
        assertEquals(200f, h, delta)
    }

    @Test
    fun sizeNeverExceedsTheScreen() {
        val (w, h) = LockClockLayout.size(400f, 300f, 200f, 100f, 1.6f, 1.6f, 500f, 250f)
        assertEquals(500f, w, delta)
        assertEquals(250f, h, delta)
    }

    @Test
    fun draggingTheCornerMovesTheRightEdgeWithTheFinger() {
        // Centred box: the width changes by twice the horizontal move, the height by the vertical move.
        val (sx, sy) = LockClockLayout.stretchAfterDrag(400f, 200f, 400f, 200f, 50f, 20f, 1000f, 1000f)
        assertEquals(1.25f, sx, delta)
        assertEquals(1.1f, sy, delta)
    }

    @Test
    fun dragIsKeptInsideTheAllowedRange() {
        val small = LockClockLayout.stretchAfterDrag(400f, 200f, 400f, 200f, -5000f, -5000f, 1000f, 1000f)
        assertEquals(MIN_CLOCK_STRETCH, small.first, delta)
        assertEquals(MIN_CLOCK_STRETCH, small.second, delta)
        val big = LockClockLayout.stretchAfterDrag(400f, 200f, 400f, 200f, 5000f, 5000f, 1000f, 1000f)
        assertEquals(MAX_CLOCK_STRETCH, big.first, delta)
        assertEquals(MAX_CLOCK_STRETCH, big.second, delta)
    }

    @Test
    fun preferencesKeepWeightAndStretchInRange() {
        val n = LockScreenPreferences(clockWeight = 9f, clockStretchX = 0f, clockStretchY = 9f).normalized()
        assertEquals(MAX_CLOCK_WEIGHT, n.clockWeight, delta)
        assertEquals(MIN_CLOCK_STRETCH, n.clockStretchX, delta)
        assertEquals(MAX_CLOCK_STRETCH, n.clockStretchY, delta)
        assertEquals(0f, LockScreenPreferences().clockWeight, delta)
    }
}
