package com.hoisly.launcher.lockscreen

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationCenterSubjectTest {
    private val solid = 0xFF112233.toInt()

    @Test fun fullyOpaquePictureHasNoTransparency() {
        assertFalse(subjectHasTransparency(IntArray(16) { solid }))
    }

    @Test fun oneClearPixelCounts() {
        val px = IntArray(16) { solid }
        px[5] = 0
        assertTrue(subjectHasTransparency(px))
    }

    @Test fun almostInvisiblePixelCountsAsClear() {
        val px = IntArray(16) { solid }
        px[3] = (5 shl 24) or 0x00112233
        assertTrue(subjectHasTransparency(px))
    }

    @Test fun emptyProbeIsNotTransparent() {
        assertFalse(subjectHasTransparency(IntArray(0)))
    }
}
