package com.hoisly.launcher.ui.performance

import com.hoisly.launcher.ui.performance.PerformanceTimeline.Phase
import com.hoisly.launcher.ui.performance.PerformanceTimeline.MORPH_MS
import com.hoisly.launcher.ui.performance.PerformanceTimeline.SUCK_MS
import com.hoisly.launcher.ui.performance.PerformanceTimeline.TOTAL_MS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceTimelineTest {
    @Test
    fun phasesFollowEachOtherAndStopAtTheEnd() {
        assertEquals(Phase.Idle, PerformanceTimeline.phase(-1))
        assertEquals(Phase.Morph, PerformanceTimeline.phase(0))
        assertEquals(Phase.Suck, PerformanceTimeline.phase(MORPH_MS))
        assertEquals(Phase.Wave, PerformanceTimeline.phase(MORPH_MS + SUCK_MS))
        assertEquals(Phase.Idle, PerformanceTimeline.phase(TOTAL_MS))
    }

    @Test
    fun morphIsQuickAndSuckAndWaveAreShort() {
        assertTrue(MORPH_MS in 1000..2000)
        assertTrue(SUCK_MS in 600..1200)
        assertTrue(PerformanceTimeline.WAVE_MS in 800..1400)
    }

    @Test
    fun islandKeepsItsShapeDuringTheMorphAndNeverOvershoots() {
        assertEquals(0f, PerformanceTimeline.blob(0), 0f)
        assertEquals(1f, PerformanceTimeline.blob(MORPH_MS - 1), 0f)
        var last = 0f
        for (ms in 0L..600L step 16L) {
            val v = PerformanceTimeline.blob(ms)
            assertTrue("blob is not monotonic at $ms", v >= last)
            assertTrue(v <= 1f)
            last = v
        }
        assertEquals(0f, PerformanceTimeline.blob(TOTAL_MS - 1), 0.001f)
    }

    @Test
    fun screenIsUntouchedWhileTheIslandMorphsAndAtTheEnd() {
        assertEquals(0f, PerformanceTimeline.pull(0), 0f)
        assertEquals(0f, PerformanceTimeline.pull(MORPH_MS - 1), 0f)
        assertEquals(0f, PerformanceTimeline.pull(TOTAL_MS - 1), 0.001f)
        assertEquals(0f, PerformanceTimeline.pull(TOTAL_MS), 0f)
    }

    @Test
    fun screenIsFullyPulledInBetweenTheSuckAndTheWave() {
        assertEquals(1f, PerformanceTimeline.pull(MORPH_MS + SUCK_MS - 1), 0.01f)
        assertEquals(1f, PerformanceTimeline.pull(MORPH_MS + SUCK_MS), 0.001f)
    }

    @Test
    fun pullOnlyRisesDuringTheSuckAndOnlyFallsDuringTheWave() {
        var last = 0f
        for (ms in MORPH_MS until MORPH_MS + SUCK_MS step 10L) {
            val v = PerformanceTimeline.pull(ms)
            assertTrue("pull fell during the suck at $ms", v >= last)
            last = v
        }
        for (ms in MORPH_MS + SUCK_MS until TOTAL_MS step 10L) {
            val v = PerformanceTimeline.pull(ms)
            assertTrue("pull rose during the wave at $ms", v <= last)
            last = v
        }
    }

    @Test
    fun ringTravelsOnlyDuringTheWave() {
        assertEquals(-1f, PerformanceTimeline.ring(MORPH_MS + SUCK_MS - 1), 0f)
        assertEquals(0f, PerformanceTimeline.ring(MORPH_MS + SUCK_MS), 0.001f)
        assertTrue(PerformanceTimeline.ring(TOTAL_MS - 1) > 0.99f)
        assertEquals(-1f, PerformanceTimeline.ring(TOTAL_MS), 0f)
    }

    @Test
    fun lightFadesOutBeforeTheSuckStarts() {
        assertEquals(0f, PerformanceTimeline.glow(0), 0f)
        assertEquals(1f, PerformanceTimeline.glow(900), 0f)
        assertEquals(0f, PerformanceTimeline.glow(MORPH_MS), 0f)
    }

    @Test
    fun statusBarLeavesWithTheSuckAndComesBackAfterTheWave() {
        val mid = MORPH_MS + SUCK_MS / 2
        assertTrue(PerformanceTimeline.statusBarPull(mid) > PerformanceTimeline.pull(mid))
        val early = MORPH_MS + SUCK_MS + 150
        assertEquals(1f, PerformanceTimeline.statusBarPull(early), 0.001f)
        assertEquals(0f, PerformanceTimeline.statusBarPull(TOTAL_MS - 1), 0.001f)
    }

    @Test
    fun flashPeaksWhenTheAreaIsASpeckAndIsGoneEarlyInTheWave() {
        assertEquals(0f, PerformanceTimeline.flash(MORPH_MS - 1), 0f)
        assertEquals(1f, PerformanceTimeline.flash(MORPH_MS + SUCK_MS), 0.01f)
        assertEquals(0f, PerformanceTimeline.flash(MORPH_MS + SUCK_MS + (PerformanceTimeline.WAVE_MS * 6) / 10), 0f)
    }

    @Test
    fun hazeStartsBeforeTheAreaCollapses() {
        val half = MORPH_MS + SUCK_MS / 2
        assertTrue(PerformanceTimeline.intensity(half) > 3f * PerformanceTimeline.pull(half))
    }

    @Test
    fun performanceIslandMatchesTheBroadHorizontalLensGeometry() {
        val out = FloatArray(5)
        PerformanceTimeline.blobBox(400f, 30f, 680f, 100f, 0f, out)
        assertEquals(400f, out[0], 0.01f)
        assertEquals(100f, out[3], 0.01f)
        assertEquals(35f, out[4], 0.01f)
        PerformanceTimeline.blobBox(400f, 30f, 680f, 100f, 1f, out)
        val w = out[2] - out[0]
        val h = out[3] - out[1]
        assertTrue("capsule should widen without becoming oversized", w > 280f * 1.45f && w < 280f * 1.60f)
        assertTrue("glass bowl should stay shallow", h > 70f * 2.8f && h < 70f * 3.2f)
        assertTrue("shape should remain a broad horizontal capsule", h / w in 0.45f..0.55f)
        assertEquals(h / 2f, out[4], 0.01f)
        assertEquals(540f, (out[0] + out[2]) / 2f, 0.01f)
    }

    @Test
    fun impactBouncesExactlyOnceAndSettlesAtRest() {
        assertEquals(1f, PerformanceTimeline.snap(MORPH_MS + SUCK_MS), 0.001f)
        assertEquals(0f, PerformanceTimeline.snap(TOTAL_MS - 1), 0.003f)
        var min = 1f
        var crossings = 0
        var side = 1
        for (ms in MORPH_MS + SUCK_MS until TOTAL_MS step 4L) {
            val v = PerformanceTimeline.snap(ms)
            min = minOf(min, v)
            // Only count real swings (more than 1% of the pull): the last tiny ripples of the settle are invisible.
            val now = if (v > 0.01f) 1 else if (v < -0.01f) -1 else side
            if (now != side) crossings++
            side = now
        }
        assertTrue("overshoot is too big: $min", min > -0.15f)
        assertTrue("no overshoot at all: $min", min < -0.03f)
        assertEquals("it must pass rest exactly once", 1, crossings)
    }

    @Test
    fun performanceIslandNeverMorphsIntoAnOval() {
        assertEquals(0f, PerformanceTimeline.oval(0), 0f)
        assertEquals(0f, PerformanceTimeline.oval(MORPH_MS - 1), 0f)
        assertEquals(0f, PerformanceTimeline.oval(TOTAL_MS), 0f)
    }
}
