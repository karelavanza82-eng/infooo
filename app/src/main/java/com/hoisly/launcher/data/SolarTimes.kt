package com.hoisly.launcher.data

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.tan

/**
 * Sun and prayer times of one day, in epoch milliseconds. A value is null when the sun never reaches that angle
 * (polar day / night, or very high latitudes for Fajr and Isha).
 *
 * Prayer times follow the Kemenag RI method (Fajr 20°, Isha 18°, Shafi'i Asr, +2 minutes ihtiyat, Imsak 10 minutes
 * before Fajr). [sunrise], [sunset] and [noon] are the plain astronomical times (sun's upper limb, 0.833°).
 */
data class SolarDay(
    val imsak: Long?,
    val fajr: Long?,
    val sunrise: Long?,
    val noon: Long,
    val dhuhr: Long,
    val asr: Long?,
    val sunset: Long?,
    val maghrib: Long?,
    val isha: Long?,
)

/** Pure maths (no Android), computed offline from the place's latitude/longitude: no network and no API key. */
object SolarCalc {
    private const val FAJR_ANGLE = 20.0
    private const val ISHA_ANGLE = 18.0
    private const val SUNRISE_ANGLE = 0.833
    private const val IHTIYAT_MINUTES = 2L
    private const val IMSAK_MINUTES = 10L
    private const val MINUTE = 60_000L

    private class SunPosition(val declination: Double, val equation: Double)

    private fun rad(degrees: Double) = Math.toRadians(degrees)
    private fun deg(radians: Double) = Math.toDegrees(radians)
    private fun fixAngle(a: Double) = a - 360.0 * floor(a / 360.0)
    private fun fixHour(h: Double) = h - 24.0 * floor(h / 24.0)

    /** Julian date at 0h UT of [date]. */
    private fun julian(date: LocalDate): Double {
        var year = date.year
        var month = date.monthValue
        val day = date.dayOfMonth
        if (month <= 2) {
            year -= 1
            month += 12
        }
        val a = floor(year / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (year + 4716)) + floor(30.6001 * (month + 1)) + day + b - 1524.5
    }

    private fun sunPosition(jd: Double): SunPosition {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(rad(g)) + 0.020 * sin(rad(2 * g)))
        val e = 23.439 - 0.00000036 * d
        val ra = deg(atan2(cos(rad(e)) * sin(rad(l)), cos(rad(l)))) / 15.0
        return SunPosition(
            declination = deg(asin(sin(rad(e)) * sin(rad(l)))),
            equation = q / 15.0 - fixHour(ra),
        )
    }

    /** Computes every time of [date] at the given place. [zone] decides the local clock the times are shown in. */
    fun day(date: LocalDate, latitude: Double, longitude: Double, zone: ZoneId = ZoneId.systemDefault()): SolarDay {
        val jd = julian(date) - longitude / (15.0 * 24.0)
        fun midDay(t: Double) = fixHour(12.0 - sunPosition(jd + t).equation)
        fun angleTime(angle: Double, t: Double, counterClockwise: Boolean): Double {
            val declination = sunPosition(jd + t).declination
            val arg = (-sin(rad(angle)) - sin(rad(declination)) * sin(rad(latitude))) / (cos(rad(declination)) * cos(rad(latitude)))
            if (arg.isNaN() || arg < -1.0 || arg > 1.0) return Double.NaN
            val hours = deg(acos(arg)) / 15.0
            return midDay(t) + if (counterClockwise) -hours else hours
        }
        fun asrTime(t: Double): Double {
            val declination = sunPosition(jd + t).declination
            val angle = -deg(atan(1.0 / (1.0 + tan(rad(abs(latitude - declination))))))
            return angleTime(angle, t, false)
        }

        val start = date.atStartOfDay(zone)
        val offsetHours = zone.rules.getOffset(start.plusHours(12).toInstant()).totalSeconds / 3600.0
        // Solar-time hours -> clock hours of the zone, then to epoch milliseconds.
        fun millis(hours: Double): Long? {
            if (hours.isNaN()) return null
            val local = fixHour(hours + offsetHours - longitude / 15.0)
            return start.toInstant().toEpochMilli() + (local * 3_600_000.0).roundToLong()
        }

        val noonHours = midDay(12.0 / 24.0)
        val noon = millis(noonHours)!!
        val fajr = millis(angleTime(FAJR_ANGLE, 5.0 / 24.0, true))?.plus(IHTIYAT_MINUTES * MINUTE)
        val sunrise = millis(angleTime(SUNRISE_ANGLE, 6.0 / 24.0, true))
        val sunset = millis(angleTime(SUNRISE_ANGLE, 18.0 / 24.0, false))
        return SolarDay(
            imsak = fajr?.minus(IMSAK_MINUTES * MINUTE),
            fajr = fajr,
            sunrise = sunrise,
            noon = noon,
            dhuhr = noon + IHTIYAT_MINUTES * MINUTE,
            asr = millis(asrTime(13.0 / 24.0))?.plus(IHTIYAT_MINUTES * MINUTE),
            sunset = sunset,
            maghrib = sunset?.plus(IHTIYAT_MINUTES * MINUTE),
            isha = millis(angleTime(ISHA_ANGLE, 18.0 / 24.0, false))?.plus(IHTIYAT_MINUTES * MINUTE),
        )
    }
}
