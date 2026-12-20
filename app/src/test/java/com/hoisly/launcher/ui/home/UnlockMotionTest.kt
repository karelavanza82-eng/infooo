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
    fun startsFullScreenAroundTheScreenCentre() {
        val fx = UnlockMotion.elementFx(0f, 270f, 0.25f * h, w, h)
        // v127: the first frame is ~6x, so one app fills the whole screen before it shrinks into the grid.
        assertEquals(6f, fx.scale, 1e-4f)
        // scaled about the centre: an element left of / above the centre is pushed further left / up
        assertEquals((6f - 1f) * (270f - w / 2f), fx.translationX, 1e-2f)
        assertEquals((6f - 1f) * (0.25f * h - h / 2f), fx.translationY, 1e-2f)
    }

    @Test
    fun fallsFromFullScreenWithoutGoingBackUp() {
        var prev = Float.MAX_VALUE
        var sec = 0f
        // until the first dip the zoom only ever decreases (no hump where the lifted start meets the measured curve)
        while (sec <= 0.12f) {
            val z = UnlockMotion.zoomAt(sec, 0.45f, 0f)
            assertTrue("zoom rose at $sec s: $z > $prev", z <= prev + 1e-4f)
            prev = z; sec += 0.002f
        }
    }

    @Test
    fun lowerElementsLandBeforeHigherOnes() {
        assertTrue(UnlockMotion.elementDuration(0.9f) <= UnlockMotion.elementDuration(0.5f))
        assertTrue(UnlockMotion.elementDuration(0.5f) < UnlockMotion.elementDuration(0.34f))
        assertTrue(UnlockMotion.elementDuration(0.34f) < UnlockMotion.elementDuration(0.24f))
        assertTrue(UnlockMotion.elementDuration(0.24f) < UnlockMotion.elementDuration(0.14f))
        // early in the Home half the very top row (y = 0.08, the last to land) is still visibly zoomed and
        // further out than the row below it, while a low row has already reached 1x and is bouncing back.
        val early = 0.28f
        assertTrue(UnlockMotion.elementFx(early, 300f, 0.08f * h, w, h).scale > 1.1f)
        assertTrue(
            UnlockMotion.elementFx(early, 300f, 0.08f * h, w, h).scale >
                UnlockMotion.elementFx(early, 300f, 0.14f * h, w, h).scale,
        )
        assertTrue(UnlockMotion.elementFx(early, 300f, 0.5f * h, w, h).scale < 1.05f)
    }

    @Test
    fun elementsBounceBelowRestAndSettle() {
        assertEquals(1f, UnlockMotion.bounce(0f), 1e-4f)
        assertEquals(0f, UnlockMotion.bounce(1f), 1e-4f)
        var lowest = Float.MAX_VALUE
        var u = 0f
        while (u <= 1f) { lowest = minOf(lowest, UnlockMotion.bounce(u)); u += 0.005f }
        // 3x start: the element dips to about 0.92x - visibly "mentul", but not wobbly.
        val dipScale = 1f + 2f * lowest
        assertTrue("should dip below 1x (was $dipScale)", dipScale < 0.97f)
        assertTrue("dip stays gentle (was $dipScale)", dipScale > 0.85f)
        // it reaches 1x for the first time around the middle of its own duration
        assertTrue(UnlockMotion.bounce(0.4f) > 0f)
        assertTrue(UnlockMotion.bounce(0.6f) < 0f)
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

    @Test
    fun springDefaultPlaysLikeZeroPercentOfAppSpeedAndLowerIsSlower() {
        // default 20 % == 0 % of the app animation speed
        assertEquals(UnlockMotion.speedFactor(0), UnlockMotion.springFactor(20), 1e-4f)
        assertTrue(UnlockMotion.springFactor(0) > UnlockMotion.springFactor(20))
        assertTrue(UnlockMotion.springFactor(10) > UnlockMotion.springFactor(20))
        assertTrue(UnlockMotion.springFactor(60) < UnlockMotion.springFactor(20))
        assertEquals(0.5f, UnlockMotion.springFactor(100), 1e-4f)
    }

    @Test
    fun badgesStayHiddenWhileBigAndAreBackWhenSettled() {
        assertEquals(0f, UnlockMotion.badgeGate(0f), 1e-4f)
        assertEquals(0f, UnlockMotion.badgeGate(0.1f), 1e-4f)
        assertEquals(1f, UnlockMotion.badgeGate(1f), 1e-4f)
        var prev = 0f
        var p = 0f
        while (p <= 1f) { val g = UnlockMotion.badgeGate(p); assertTrue(g >= prev - 1e-4f); prev = g; p += 0.01f }
    }

    @Test
    fun startIsSmoothNotHeld() {
        // the first 3 frames at 60 Hz leave the start zoom gradually: no sudden drop between two frames
        val z = (0..6).map { UnlockMotion.zoomAt(it / 60f * 0.4f, 0.45f, 0f) }
        for (i in 1 until z.size) assertTrue(z[i] <= z[i - 1] + 1e-4f)
    }

    @Test
    fun iconsAreNeverBlurredSoNoOffscreenBlurPassRuns() {
        var p = 0f
        while (p <= 1f) {
            assertEquals(0f, UnlockMotion.elementFx(p, 270f, 0.45f * h, w, h).blurDp, 1e-4f)
            p += 0.02f
        }
    }

    @Test
    fun middleBlockMovesTogetherAndOtherRowsFollowLater() {
        val rowYs = floatArrayOf(0.0872f, 0.2198f, 0.3537f, 0.4863f, 0.6181f, 0.7521f)
        // columns 2 and 3 (dx = -.25 / +.25): the three middle rows start at exactly the same moment
        for (dx in listOf(-0.25f, 0.25f)) {
            val d2 = UnlockMotion.delayFor(rowYs[2], dx)
            assertEquals(d2, UnlockMotion.delayFor(rowYs[3], dx), 1e-6f)
            assertEquals(d2, UnlockMotion.delayFor(rowYs[4], dx), 1e-6f)
            // the row above and the row below follow about one reference frame (0.025 s measured) later, the widget row later still
            assertEquals(d2 + 0.025f, UnlockMotion.delayFor(rowYs[1], dx), 2e-3f)
            assertEquals(d2 + 0.025f, UnlockMotion.delayFor(rowYs[5], dx), 2e-3f)
            assertTrue(UnlockMotion.delayFor(rowYs[0], dx) > UnlockMotion.delayFor(rowYs[1], dx) + 0.03f)
        }
        // outer columns trail the middle ones a little
        assertTrue(UnlockMotion.delayFor(rowYs[3], 0.75f) > UnlockMotion.delayFor(rowYs[3], 0.25f))
    }
}
