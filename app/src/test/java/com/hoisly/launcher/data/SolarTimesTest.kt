package com.hoisly.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class SolarTimesTest {
    private val jakarta = ZoneId.of("Asia/Jakarta")

    private fun minutesOfDay(millis: Long, zone: ZoneId): Int =
        ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis), zone).let { it.hour * 60 + it.minute }

    @Test
    fun jakartaDecemberTimesAreInTheExpectedOrderAndRange() {
        val d = SolarCalc.day(LocalDate.of(2026, 12, 8), -6.2088, 106.8456, jakarta)
        val order = listOf(d.imsak, d.fajr, d.sunrise, d.dhuhr, d.asr, d.maghrib, d.isha)
        order.forEach { assertNotNull(it) }
        assertEquals(order, order.sortedBy { it })
        // Subuh about 04:05-04:15, Dzuhur about 11:40-11:55, Maghrib about 17:55-18:15, Isya about 19:10-19:25.
        assertTrue(minutesOfDay(d.fajr!!, jakarta) in (4 * 60 + 2)..(4 * 60 + 15))
        assertTrue(minutesOfDay(d.dhuhr, jakarta) in (11 * 60 + 38)..(11 * 60 + 56))
        assertTrue(minutesOfDay(d.maghrib!!, jakarta) in (17 * 60 + 55)..(18 * 60 + 15))
        assertTrue(minutesOfDay(d.isha!!, jakarta) in (19 * 60 + 8)..(19 * 60 + 28))
    }

    @Test
    fun imsakIsTenMinutesBeforeFajr() {
        val d = SolarCalc.day(LocalDate.of(2026, 3, 21), -6.2088, 106.8456, jakarta)
        assertEquals(10 * 60_000L, d.fajr!! - d.imsak!!)
    }

    @Test
    fun dayLengthNearTheEquatorIsAboutTwelveHours() {
        val d = SolarCalc.day(LocalDate.of(2026, 3, 21), 0.0, 106.8456, jakarta)
        val hours = (d.sunset!! - d.sunrise!!) / 3_600_000.0
        assertTrue(hours in 11.9..12.3)
        // Solar noon sits between sunrise and sunset.
        assertTrue(d.noon > d.sunrise!! && d.noon < d.sunset!!)
    }

    @Test
    fun polarNightHasNoSunriseOrSunset() {
        val d = SolarCalc.day(LocalDate.of(2026, 12, 21), 78.2, 15.6, ZoneId.of("Europe/Oslo"))
        assertNull(d.sunrise)
        assertNull(d.sunset)
    }
}
