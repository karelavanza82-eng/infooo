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
    fun openBouncesPastFullScreenButStaysUnderTheCap() {
        val v = sweep { AppMotion.flagshipOpenEasing.transform(it) }
        val peak = v.max()
        assertTrue("peak $peak", peak > 1.005f && peak < 1.06f)
    }

    @Test
    fun closeNeverOvershootsAndNeverGoesBack() {
        val v = sweep { AppMotion.flagshipCloseEasing.transform(it) }
        assertTrue(v.all { it >= 0f && it <= 1.0001f })
        for (i in 1 until v.size) assertTrue("went backwards at $i", v[i] >= v[i - 1] - 1e-6f)
    }

    @Test
    fun windowHelpersMatchTheMorphView() {
        assertEquals(0f, AppMotion.flagshipScrimAlpha(0f), 1e-6f)
        assertEquals(0.22f, AppMotion.flagshipScrimAlpha(1f), 1e-6f)
        assertEquals(1f, AppMotion.flagshipIconAlpha(0f), 1e-6f)
        assertEquals(0f, AppMotion.flagshipIconAlpha(0.2f), 1e-6f)
        assertEquals(0f, AppMotion.flagshipPreviewAlpha(0.04f), 1e-6f)
        assertEquals(1f, AppMotion.flagshipPreviewAlpha(0.36f), 1e-6f)
    }

    @Test
    fun homeBlursLinearlyAndShrinksFivePercent() {
        assertEquals(0f, AppMotion.homeBlur(1, 0f), 1e-6f)
        assertEquals(0.5f, AppMotion.homeBlur(1, 0.5f), 1e-6f)
        assertEquals(1f, AppMotion.homeBlur(1, 1.05f), 1e-6f)
        assertEquals(0f, AppMotion.homeBlur(0, 1f), 1e-6f)
        assertEquals(0.05f, AppMotion.homeShrink(1), 1e-6f)
    }

    @Test
    fun eightyPercentIsOneTimesAndTenPercentIsSlowMotion() {
        assertEquals(600, SignatureMotion.durationMs(AppMotion.openBaseMs(1), 50))
        assertEquals(3000, SignatureMotion.durationMs(AppMotion.openBaseMs(1), 10))
        assertTrue(SignatureMotion.durationMs(600, 100) < 600)
    }
}
