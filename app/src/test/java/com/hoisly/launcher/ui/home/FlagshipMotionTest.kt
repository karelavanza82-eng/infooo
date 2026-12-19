package com.hoisly.launcher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Flagship Glide maths (icon grows into the window, critically damped spring time easing, rebuilt from the interactive preview). */
class FlagshipMotionTest {
    private val steps = 400

    private fun sweep(f: (Float) -> Float): List<Float> = (0..steps).map { f(it / steps.toFloat()) }

    @Test
    fun springStartsAtRestAndLandsExactly() {
        for (e in listOf(AppMotion.flagshipOpenEasing, AppMotion.flagshipCloseEasing)) {
            assertEquals(0f, e.transform(0f), 1e-6f)
            assertEquals(1f, e.transform(1f), 1e-5f)
        }
    }

    @Test
    fun curveIsStableNeverOvershootsAndNeverGoesBack() {
        for (e in listOf(AppMotion.flagshipOpenEasing, AppMotion.flagshipCloseEasing)) {
            val v = sweep { e.transform(it) }
            assertTrue(v.all { it >= 0f && it <= 1f })
            for (i in 1 until v.size) assertTrue("went backwards at $i", v[i] >= v[i - 1] - 1e-6f)
            // Soft landing: almost there well before the last frame, and the speed never jumps around.
            assertTrue(v[(steps * 0.85f).toInt()] > 0.97f)
            val speeds = (1 until v.size).map { (v[it] - v[it - 1]) * steps }
            assertTrue("peak speed ${speeds.max()}", speeds.max() < 2.8f)
        }
    }

    @Test
    fun springIsQuickEarly() {
        val v = sweep { AppMotion.flagshipOpenEasing.transform(it) }
        // Leaves the icon fast: almost half way after a quarter of the time.
        assertTrue(v[steps / 4] > 0.45f)
    }

    @Test
    fun cardAndLogoFollowTheIcon() {
        assertEquals(0f, AppMotion.flagshipCardAlpha(0f), 1e-6f)
        assertEquals(1f, AppMotion.flagshipCardAlpha(1f), 1e-6f)
        // Translucent while it is small, solid from about half way.
        assertTrue(AppMotion.flagshipCardAlpha(0.2f) < 0.9f)
        assertEquals(1f, AppMotion.flagshipCardAlpha(0.5f), 1e-4f)
        assertEquals(1f, AppMotion.flagshipLogoScale(0f), 1e-6f)
        assertEquals(1.45f, AppMotion.flagshipLogoScale(1f), 1e-5f)
        assertEquals(1f, AppMotion.flagshipIconAlpha(0f), 1e-6f)
    }

    @Test
    fun homeBlursAndShrinksWithTheWindow() {
        assertEquals(0f, AppMotion.homeBlur(1, 0f), 1e-6f)
        assertEquals(1f, AppMotion.homeBlur(1, 0.65f), 1e-6f)
        assertEquals(1f, AppMotion.homeBlur(1, 1f), 1e-6f)
        assertEquals(0f, AppMotion.homeBlur(0, 1f), 1e-6f)
        assertEquals(0.075f, AppMotion.homeShrink(1), 1e-6f)
    }

    @Test
    fun durationsAreThePreviewPace() {
        assertEquals(520, AppMotion.openBaseMs(1))
        assertEquals(460, AppMotion.closeBaseMs(2))
    }
}
