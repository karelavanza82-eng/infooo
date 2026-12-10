package com.hoisly.launcher.lockscreen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationCenterPreferencesTest {
    @Test fun seeThroughIsOnByDefault() {
        assertTrue(NotificationCenterPreferences().seeThroughPull)
    }

    @Test fun valuesAreClamped() {
        val n = NotificationCenterPreferences(clockBrightness = 9f, clockOffsetY = -500f, clockStyle = "x", preset = "y").normalized()
        assertEquals(MAX_CLOCK_BRIGHTNESS, n.clockBrightness, 0f)
        assertEquals(NotificationCenterPreferences.MIN_NC_CLOCK_OFFSET_Y, n.clockOffsetY, 0f)
        assertEquals("preset", n.clockStyle)
        assertEquals(LockPreset.IOS_GLASS.id, n.preset)
    }

    @Test fun applyToOverridesLookButKeepsLockScreenOwnFields() {
        val lock = LockScreenPreferences(enabled = true, aodEnabled = true, showMusic = true, showHello = false, ncZoneTopDp = 50f)
        val nc = NotificationCenterPreferences(showMusic = false, showHello = true)
        val merged = nc.applyTo(lock)
        assertEquals(false, merged.showMusic)
        assertEquals(true, merged.showHello)
        // Not part of the NC look: stays the lock screen's.
        assertEquals(true, merged.enabled)
        assertEquals(true, merged.aodEnabled)
        assertEquals(50f, merged.ncZoneTopDp, 0f)
        // And the lock screen itself is untouched.
        assertEquals(true, lock.showMusic)
        assertEquals(false, lock.showHello)
    }

    @Test fun closingKeepsWallpaperAndGlobalAreOnByDefault() {
        val d = NotificationCenterPreferences()
        assertTrue(d.closeKeepsWallpaper)
        assertTrue(d.homeSpring)
        assertTrue(d.globalEnabled)
        assertTrue(d.globalLandscape)
    }

    @Test fun pullFeelIsClamped() {
        val n = NotificationCenterPreferences(
            pullGain = 99f, openThreshold = -1f, flingThresholdDp = 1f, startSlopFactor = 50f,
            springStiffness = 0f, globalStripHeightDp = 500f,
        ).normalized()
        assertEquals(NotificationCenterPreferences.MAX_PULL_GAIN, n.pullGain, 0f)
        assertEquals(NotificationCenterPreferences.MIN_OPEN_THRESHOLD, n.openThreshold, 0f)
        assertEquals(NotificationCenterPreferences.MIN_FLING_DP, n.flingThresholdDp, 0f)
        assertEquals(NotificationCenterPreferences.MAX_START_SLOP, n.startSlopFactor, 0f)
        assertEquals(NotificationCenterPreferences.MIN_STIFFNESS, n.springStiffness, 0f)
        assertEquals(NotificationCenterPreferences.MAX_STRIP_HEIGHT_DP, n.globalStripHeightDp, 0f)
    }

    @Test fun landscapeHasItsOwnSwipeAreaAndSeeThrough() {
        val n = NotificationCenterPreferences(
            globalStripHeightDp = 20f, globalStripHeightLandscapeDp = 500f, globalStripWidthLandscapePercent = 1f,
            seeThroughPull = true, seeThroughPullLandscape = false,
        ).normalized()
        assertEquals(20f, n.stripHeightDpFor(landscape = false), 0f)
        assertEquals(NotificationCenterPreferences.MAX_STRIP_HEIGHT_DP, n.stripHeightDpFor(landscape = true), 0f)
        assertEquals(NotificationCenterPreferences.MIN_STRIP_WIDTH_LANDSCAPE_PERCENT, n.globalStripWidthLandscapePercent, 0f)
        assertTrue(n.seeThroughFor(landscape = false))
        assertEquals(false, n.seeThroughFor(landscape = true))
    }

    @Test fun defaultsMatchNormalFeel() {
        assertEquals(NcFeel.NORMAL, NotificationCenterPreferences().matchingFeel())
        assertEquals(NcFeel.SLOW, NotificationCenterPreferences().withFeel(NcFeel.SLOW).matchingFeel())
    }

    @Test fun slowFeelIsHeavierThanFast() {
        val slow = NcFeel.SLOW
        val fast = NcFeel.FAST
        assertTrue(slow.pullGain < fast.pullGain)
        assertTrue(slow.openThreshold > fast.openThreshold)
        assertTrue(slow.flingThresholdDp > fast.flingThresholdDp)
        assertTrue(slow.stiffness < fast.stiffness)
    }

    @Test fun shouldStayOpenFollowsFlingThenDistance() {
        assertTrue(shouldStayOpen(0.1f, 2000f, 0.3f, 900f))
        assertEquals(false, shouldStayOpen(0.9f, -2000f, 0.3f, 900f))
        assertTrue(shouldStayOpen(0.5f, 0f, 0.3f, 900f))
        assertEquals(false, shouldStayOpen(0.2f, 0f, 0.3f, 900f))
    }
}
