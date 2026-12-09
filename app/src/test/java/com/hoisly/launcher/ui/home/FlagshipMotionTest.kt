package com.hoisly.launcher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Flagship Glide maths, rebuilt from the reference recording (keystone window, one progress value). */
class FlagshipMotionTest {
    private val steps = 400
    private val w0 = 0.16f
    private val h0 = 0.074f

    private fun sweep(f: (Float) -> Float): List<Float> = (0..steps).map { f(it / steps.toFloat()) }

    @Test
    fun startsExactlyOnTheIconAndLandsOnTheFullScreen() {
        assertEquals(0f, AppMotion.flagshipMove(0f), 1e-6f)
        assertEquals(1f, AppMotion.flagshipMove(1f), 1e-6f)
        assertEquals(w0, AppMotion.flagshipWidthFrac(0f, w0), 1e-6f)
        assertEquals(1f, AppMotion.flagshipWidthFrac(1f, w0), 1e-4f)
        assertEquals(h0, AppMotion.flagshipHeightFrac(0f, h0), 1e-6f)
        assertEquals(1f, AppMotion.flagshipHeightFrac(1f, h0), 1e-6f)
        // Plain rectangle on the icon and on the full screen, so nothing is left uncovered when the real app appears.
        assertEquals(0f, AppMotion.flagshipKeystone(0f), 1e-6f)
        assertEquals(0f, AppMotion.flagshipKeystone(1f), 1e-6f)
        assertEquals(1f, AppMotion.flagshipIconAlpha(0f), 1e-6f)
        assertEquals(0f, AppMotion.flagshipCardAlpha(0f), 1e-6f)
        assertEquals(1f, AppMotion.flagshipIconScale(0f), 1e-6f)
    }

    @Test
    fun noCurveEverOvershootsOrGoesBackwards() {
        for (curve in listOf(
            sweep { AppMotion.flagshipMove(it) },
            sweep { AppMotion.flagshipWidthFrac(it, w0) },
            sweep { AppMotion.flagshipHeightFrac(it, h0) },
        )) {
            for (i in 1 until curve.size) assertTrue("went backwards at $i", curve[i] >= curve[i - 1] - 1e-6f)
            assertTrue(curve.all { it in -1e-6f..1.0001f })
        }
    }

    @Test
    fun timeEasingsAreMonotoneAndNeverOvershoot() {
        for (e in listOf(AppMotion.flagshipOpenEasing, AppMotion.flagshipCloseEasing)) {
            val v = sweep { e.transform(it) }
            assertEquals(0f, v.first(), 1e-4f)
            assertEquals(1f, v.last(), 1e-4f)
            for (i in 1 until v.size) assertTrue(v[i] >= v[i - 1] - 1e-5f)
            assertTrue(v.all { it <= 1.0001f })
        }
    }

    @Test
    fun paceIsEvenFromStartToFinish() {
        // Position follows size one to one, and the time easing never rushes: its speed stays within a narrow band.
        for (i in 0..steps) {
            val g = i / steps.toFloat()
            assertEquals(g, AppMotion.flagshipMove(g), 1e-6f)
        }
        for (e in listOf(AppMotion.flagshipOpenEasing, AppMotion.flagshipCloseEasing)) {
            val v = sweep { e.transform(it) }
            val speeds = (1 until v.size).map { (v[it] - v[it - 1]) * steps }
            assertTrue("peak speed ${speeds.max()}", speeds.max() < 1.6f)
        }
    }

    @Test
    fun measuredFramesAreReproduced() {
        // TikTok icon, frame 12 of the recording: height 619 px of 1248, top inset ~ 12.2 % of the height per side.
        val g = 0.456f
        val h = AppMotion.flagshipHeightFrac(g, h0) * 1248f
        assertEquals(619f, h, 3f)
        val wMid = AppMotion.flagshipWidthFrac(g, 92f / 576f) * 576f
        val inset = AppMotion.FLAGSHIP_KEY_INSET * h * AppMotion.flagshipKeystone(g)
        assertEquals(230f, wMid - inset, 8f)   // measured top width
        assertEquals(381f, wMid + inset, 8f)   // measured bottom width
        // The centre has travelled about half way at that point (measured 0.49).
        assertEquals(0.49f, AppMotion.flagshipMove(g), 0.05f)
    }

    @Test
    fun homeBlursQuicklyAndClearsAgain() {
        assertEquals(0f, AppMotion.homeBlur(1, 0f), 1e-6f)
        assertEquals(1f, AppMotion.homeBlur(1, 0.85f), 1e-6f)
        assertEquals(1f, AppMotion.homeBlur(1, 1f), 1e-6f)
        assertEquals(0f, AppMotion.homeBlur(0, 1f), 1e-6f)
        assertTrue(AppMotion.homeShrink(1) <= 0f)
    }
}
