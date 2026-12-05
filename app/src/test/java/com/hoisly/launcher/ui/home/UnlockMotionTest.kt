package com.hoisly.launcher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UnlockMotionTest {
    private val w = 1080f
    private val h = 2400f

    @Test
    fun everyElementLandsExactlyAtRest() {
        for (y in listOf(0.05f, 0.14f, 0.34f, 0.6f, 0.9f)) {
            val fx = UnlockMotion.elementFx(1f, 300f, y * h, w, h)
            assertEquals(1f, fx.scale, 1e-4f)
            assertEquals(0f, fx.translationX, 1e-2f)
            assertEquals(0f, fx.translationY, 1e-2f)
            assertEquals(1f, fx.alpha, 1e-4f)
            assertEquals(0f, fx.blurDp, 1e-4f)
        }
        assertEquals(0f, UnlockMotion.dockOffsetPx(1f, h), 1f)
    }

    @Test
    fun startsAboutThreeTimesTooBigAroundTheScreenCentre() {
        val fx = UnlockMotion.elementFx(0f, 270f, 0.25f * h, w, h)
        assertEquals(3f, fx.scale, 1e-4f)
        // scaled about the centre: an element left of / above the centre is pushed further left / up
        assertEquals((3f - 1f) * (270f - w / 2f), fx.translationX, 1e-2f)
        assertEquals((3f - 1f) * (0.25f * h - h / 2f), fx.translationY, 1e-2f)
    }

    @Test
    fun lowerElementsLandBeforeHigherOnes() {
        assertTrue(UnlockMotion.elementDuration(0.9f) <= UnlockMotion.elementDuration(0.5f))
        assertTrue(UnlockMotion.elementDuration(0.5f) < UnlockMotion.elementDuration(0.34f))
        assertTrue(UnlockMotion.elementDuration(0.34f) < UnlockMotion.elementDuration(0.24f))
        assertTrue(UnlockMotion.elementDuration(0.24f) < UnlockMotion.elementDuration(0.14f))
        // halfway through the Home half a low row is done while the very top row (y = 0.08, the last to land)
        // is still visibly zoomed. (A row at y = 0.14 is already at about 1.03x by then, so it is not a fit here.)
        val mid = 0.5f
        assertEquals(1f, UnlockMotion.elementFx(mid, 300f, 0.5f * h, w, h).scale, 1e-3f)
        assertTrue(UnlockMotion.elementFx(mid, 300f, 0.08f * h, w, h).scale > 1.1f)
        assertTrue(
            UnlockMotion.elementFx(mid, 300f, 0.08f * h, w, h).scale >
                UnlockMotion.elementFx(mid, 300f, 0.14f * h, w, h).scale,
        )
    }

    @Test
    fun dockStartsBelowOvershootsUpAndSettles() {
        assertTrue(UnlockMotion.dockOffsetPx(0f, h) > 0.08f * h)
        var minOffset = Float.MAX_VALUE
        var p = 0f
        while (p <= 1f) { minOffset = minOf(minOffset, UnlockMotion.dockOffsetPx(p, h)); p += 0.01f }
        assertTrue("dock should overshoot above its rest position", minOffset < 0f)
        assertTrue("overshoot stays small", minOffset > -0.03f * h)
    }
}
