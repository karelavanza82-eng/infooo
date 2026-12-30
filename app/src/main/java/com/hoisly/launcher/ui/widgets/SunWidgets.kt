package com.hoisly.launcher.ui.widgets

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.data.SolarCalc
import com.hoisly.launcher.data.SolarDay
import com.hoisly.launcher.data.WidgetSize
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * "Sun Progress": a live countdown to the next sunrise / sunset and the path of the sun today. Everything is computed
 * offline from the place of the weather widget (see SolarCalc), so there is no API key and it keeps working without
 * internet. The clock ticks every second while the screen is on.
 */

/** Today's and tomorrow's solar times at the weather place; shared by the sun and the prayer widgets. */
internal class SolarInfo(val placeName: String, val today: SolarDay, val tomorrow: SolarDay, val dayStart: Long)

/** Null until the user has picked a place (or allowed the current location) for the weather. */
@Composable
internal fun rememberSolar(now: Long): SolarInfo? {
    val place = LocalWidgetEnvironment.current.weather.place
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return remember(date, place?.latitude, place?.longitude, place?.name) {
        if (place == null || place.latitude.isNaN() || place.longitude.isNaN()) null
        else SolarInfo(
            placeName = place.name.substringBefore(',').trim(),
            today = SolarCalc.day(date, place.latitude, place.longitude, zone),
            tomorrow = SolarCalc.day(date.plusDays(1), place.latitude, place.longitude, zone),
            dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli(),
        )
    }
}

/** Jakarta, until the user picks a place, so the default Home Screen widget is never empty. */
@Composable
private fun rememberDefaultSolar(now: Long): SolarInfo? {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return remember(date, zone) {
        SolarInfo(
            placeName = "Jakarta",
            today = SolarCalc.day(date, -6.2, 106.8, zone),
            tomorrow = SolarCalc.day(date.plusDays(1), -6.2, 106.8, zone),
            dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli(),
        )
    }
}

/** 24-hour or 12-hour clock like the phone's own setting. */
@Composable
internal fun rememberClockFormatter(): DateTimeFormatter {
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    return remember(is24) { DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a") }
}

internal fun formatClock(millis: Long?, formatter: DateTimeFormatter): String =
    if (millis == null) "--:--" else Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(formatter)

/** Sky behind the widget: bluish by day, dark navy at night (at the weather place). */
@Composable
internal fun sunSkyBrush(): Brush {
    val now by rememberNow(60_000)
    val today = rememberSolar(now)?.today
    val rise = today?.sunrise
    val set = today?.sunset
    val day = if (rise != null && set != null) now in rise until set else true
    return Brush.verticalGradient(
        if (day) listOf(Color(0xFF3E5E80), Color(0xFF7391AA)) else listOf(Color(0xFF0F1626), Color(0xFF2A3350)),
    )
}

@Composable
private fun SunGlyph(glyphSize: Dp, color: Color) {
    Canvas(Modifier.size(glyphSize)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val d = size.minDimension
        drawCircle(color, d * 0.19f, center)
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            val dx = cos(a).toFloat()
            val dy = sin(a).toFloat()
            drawLine(
                color,
                Offset(center.x + dx * d * 0.33f, center.y + dy * d * 0.33f),
                Offset(center.x + dx * d * 0.48f, center.y + dy * d * 0.48f),
                d * 0.08f,
                StrokeCap.Round,
            )
        }
    }
}

/** The sun's height over the whole day as a smooth wave with the horizon line; the dot is the sun right now. */
@Composable
private fun SunCurve(day: SolarDay, now: Long, dayStart: Long, modifier: Modifier) {
    val fg = LocalWidgetForeground.current
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val horizon = h * 0.6f
        val amplitude = h * 0.34f
        fun fraction(t: Long) = (t - dayStart) / 86_400_000f
        val twoPi = (2.0 * PI).toFloat()
        val noon = fraction(day.noon)
        val rise = day.sunrise
        val set = day.sunset
        // The wave crosses the horizon exactly at sunrise and sunset.
        val cosHalf = if (rise != null && set != null) cos(PI.toFloat() * (fraction(set) - fraction(rise))) else 0f
        val peak = max(1f - cosHalf, 0.3f)
        fun yAt(f: Float): Float {
            val v = (cos(twoPi * (f - noon)) - cosHalf) / peak
            return horizon - amplitude * v.coerceIn(-1.6f, 1.2f)
        }
        val path = Path()
        val steps = 72
        for (i in 0..steps) {
            val f = i / steps.toFloat()
            if (i == 0) path.moveTo(w * f, yAt(f)) else path.lineTo(w * f, yAt(f))
        }
        val stroke = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(path, fg.copy(alpha = 0.22f), style = stroke)
        clipRect(top = 0f, bottom = horizon) { drawPath(path, fg.copy(alpha = 0.62f), style = stroke) }
        drawLine(fg.copy(alpha = 0.75f), Offset(0f, horizon), Offset(w, horizon), 1.5.dp.toPx())
        val nowFraction = fraction(now).coerceIn(0f, 1f)
        val dot = Offset(w * nowFraction, yAt(nowFraction))
        drawCircle(fg.copy(alpha = 0.18f), 14.dp.toPx(), dot)
        drawCircle(fg.copy(alpha = 0.32f), 10.dp.toPx(), dot)
        drawCircle(fg, 6.dp.toPx(), dot)
    }
}

@Composable
private fun SolarPlaceholder() {
    val fg = LocalWidgetForeground.current
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center) {
        SunGlyph(28.dp, fg)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.weather_set_location), color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Time left as "10j 02m" ("10h 02m" outside Indonesian), so it can't be read as a clock time. */
private fun hoursMinutes(millis: Long, locale: Locale = Locale.getDefault()): String {
    val minutes = ceil(millis.coerceAtLeast(0L) / 60_000.0).toLong()
    val hourUnit = if (locale.language == "in" || locale.language == "id") "j" else "h"
    return if (minutes >= 60) String.format(Locale.ROOT, "%d%s %02dm", minutes / 60, hourUnit, minutes % 60)
    else String.format(Locale.ROOT, "%dm", minutes)
}

private fun daylight(millis: Long): String {
    val minutes = (millis.coerceAtLeast(0L) / 60_000L)
    return String.format(Locale.ROOT, "%dh %02dm", minutes / 60, minutes % 60)
}

/** Live countdown to the next sunrise / sunset and the sun's path today, in three sizes. */
@Composable
internal fun SunProgressWidget(size: WidgetSize) {
    val now by rememberNow(1_000)
    val solar = rememberSolar(now) ?: rememberDefaultSolar(now)
    if (solar == null) {
        SolarPlaceholder()
        return
    }
    val fg = LocalWidgetForeground.current
    val clock = rememberClockFormatter()
    val today = solar.today
    val sunrise = today.sunrise
    val sunset = today.sunset
    // (is it the sunset?, when) of the next sun event; after sunset it is tomorrow's sunrise.
    val next: Pair<Boolean, Long>? = when {
        sunrise != null && now < sunrise -> false to sunrise
        sunset != null && now < sunset -> true to sunset
        else -> solar.tomorrow.sunrise?.let { false to it }
    }
    val label = stringResource(if (next?.first == true) R.string.sun_sunset else R.string.sun_sunrise)
    val countdown = next?.let { hoursMinutes(it.second - now) } ?: "--"
    val footer = next?.let { stringResource(if (it.first) R.string.sun_sunset_label else R.string.sun_sunrise_label) + " : " + formatClock(it.second, clock) } ?: ""
    val dayLength = if (sunrise != null && sunset != null) sunset - sunrise else null

    val header: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SunGlyph(if (size == WidgetSize.Small) 22.dp else 26.dp, fg)
            Spacer(Modifier.width(8.dp))
            Text(label, color = fg, fontSize = if (size == WidgetSize.Small) 18.sp else 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, maxLines = 1)
        }
    }

    when (size) {
        WidgetSize.Small -> Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(start = 16.dp, end = 12.dp, top = 14.dp)) {
                header()
                Text(countdown, color = fg, fontSize = 36.sp, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = 42.sp)
            }
            SunCurve(today, now, solar.dayStart, Modifier.weight(1f).fillMaxWidth())
            Text(footer, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 16.dp, end = 12.dp, bottom = 12.dp))
        }
        WidgetSize.Medium -> Row(Modifier.fillMaxSize()) {
            Column(Modifier.width(150.dp).fillMaxHeight().padding(start = 16.dp, top = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Column {
                    header()
                    Text(countdown, color = fg, fontSize = 40.sp, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = 46.sp)
                }
                Text(footer, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                SunCurve(today, now, solar.dayStart, Modifier.fillMaxSize())
                Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 12.dp, end = 16.dp, bottom = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatClock(sunrise, clock), color = fg.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(formatClock(sunset, clock), color = fg.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
        WidgetSize.Large, WidgetSize.Tall, WidgetSize.TallLarge, WidgetSize.Pill, WidgetSize.Strip -> Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
                header()
                Text(countdown, color = fg, fontSize = 60.sp, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = 68.sp)
                Text(solar.placeName, color = fg.copy(alpha = 0.7f), fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            SunCurve(today, now, solar.dayStart, Modifier.weight(1f).fillMaxWidth())
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                SunStat(stringResource(R.string.sun_sunrise_label), formatClock(sunrise, clock))
                SunStat(stringResource(R.string.sun_noon_label), formatClock(today.noon, clock))
                SunStat(stringResource(R.string.sun_sunset_label), formatClock(sunset, clock))
            }
            // How much of the daylight has passed.
            val passed = if (sunrise != null && sunset != null) ((now - sunrise).toFloat() / (sunset - sunrise).toFloat()).coerceIn(0f, 1f) else 0f
            Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 18.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.sun_daylight), color = fg.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(dayLength?.let(::daylight) ?: "--", color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(6.dp).background(fg.copy(alpha = 0.16f), CircleShape)) {
                    Box(Modifier.fillMaxWidth(passed.coerceAtLeast(0.02f)).fillMaxHeight().background(fg, CircleShape))
                }
            }
        }
    }
}

@Composable
private fun SunStat(label: String, value: String) {
    val fg = LocalWidgetForeground.current
    Column {
        Text(label, color = fg.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(value, color = fg, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
