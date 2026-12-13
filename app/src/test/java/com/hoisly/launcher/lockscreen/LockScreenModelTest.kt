package com.hoisly.launcher.lockscreen

import org.junit.Assert.assertEquals
import org.junit.Test

class LockScreenModelTest {
    @Test
    fun twentyFourHourClockPadsHours() {
        assertEquals(ClockParts("09", "07"), clockParts(9, 7, true))
        assertEquals(ClockParts("23", "59"), clockParts(23, 59, true))
    }

    @Test
    fun twelveHourClockAlsoPadsHoursAndMidnightIsTwelve() {
        assertEquals(ClockParts("12", "05"), clockParts(0, 5, false))
        assertEquals(ClockParts("12", "00"), clockParts(12, 0, false))
        assertEquals(ClockParts("01", "30"), clockParts(13, 30, false))
        assertEquals("03:50", clockParts(15, 50, false).text)
        assertEquals("03:01", clockParts(3, 1, false).text)
        assertEquals("04:23", clockParts(4, 23, false).text)
    }

    @Test
    fun outOfRangeTimeIsClamped() {
        assertEquals(ClockParts("23", "00"), clockParts(99, -4, true))
    }

    @Test
    fun mediaTimeFormatsMinutesAndSeconds() {
        assertEquals("3:05", mediaTime(185_000L))
        assertEquals("0:00", mediaTime(-5L))
    }
}
