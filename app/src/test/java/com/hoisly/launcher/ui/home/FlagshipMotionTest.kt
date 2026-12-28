package com.hoisly.launcher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Flagship Glide = port of IosLaunchAnimator (spring omega 17, zeta 0.78 open / 1.0 close, 80 % scale = 1x). */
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
    fun springsMatchHtmlAndHeightTrailsWidth() {
        assertEquals(0f, AppMotion.htmlSpringX(0f), 1e-6f)
        assertEquals(1f, AppMotion.htmlSpringX(1f), 1e-5f)
        assertEquals(1f, AppMotion.htmlSpringY(1f), 1e-5f)
        for (i in 1..50) {
            val f = i / 100f
            assertTrue(AppMotion.htmlSpringY(f) < AppMotion.htmlSpringX(f))
        }
    }

    @Test
    fun windowHelpersMatchTheHtml() {
        assertEquals(0f, AppMotion.flagshipScrimAlpha(0f), 1e-6f)
        assertEquals(0.6f, AppMotion.flagshipScrimAlpha(1f), 1e-6f)
        assertEquals(1f, AppMotion.flagshipIconAlpha(0f), 1e-6f)
        assertEquals(0f, AppMotion.flagshipIconAlpha(0.34f), 1e-6f)
    }

    @Test
    fun homeStaysStillAndSharp() {
        assertEquals(0f, AppMotion.homeBlur(1, 0f), 1e-6f)
        assertEquals(0f, AppMotion.homeBlur(1, 0.5f), 1e-6f)
        assertEquals(0f, AppMotion.homeBlur(1, 1.05f), 1e-6f)
        assertEquals(0f, AppMotion.homeBlur(0, 1f), 1e-6f)
        assertEquals(0f, AppMotion.homeShrink(1), 1e-6f)
    }

    @Test
    fun defaultSpeedMatchesVideoAndFullSpeedMatchesHtml() {
        assertEquals(3000, AppMotion.openMs(1, 50))
        assertEquals(600f, AppMotion.openMs(1, 100).toFloat(), 2f)
        assertEquals(6000, AppMotion.openMs(1, 10))
    }
}
