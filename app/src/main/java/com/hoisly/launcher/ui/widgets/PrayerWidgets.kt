package com.hoisly.launcher.ui.widgets

import com.hoisly.launcher.ui.shape.iosCorner
import androidx.annotation.StringRes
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.data.SolarDay
import com.hoisly.launcher.data.WidgetSize
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * "Prayer Time": today's six times (Imsak, Subuh, Dzuhur, Ashar, Maghrib, Isya) with a live countdown to the next one.
 * Computed offline from the place of the weather widget with the Kemenag RI method (see SolarCalc): no API key and no
 * internet needed. The countdown ticks every second while the screen is on.
 */

/** Deep green card, like the reference widget. */
internal fun prayerBrush(): Brush = Brush.verticalGradient(listOf(Color(0xFF3D7F63), Color(0xFF2A5F48)))

internal val PrayerStroke = Color(0xFF9BE8C6).copy(alpha = 0.40f)

private class PrayerRow(@StringRes val name: Int, val time: Long?)

private fun rowsOf(day: SolarDay) = listOf(
    PrayerRow(R.string.prayer_imsak, day.imsak),
    PrayerRow(R.string.prayer_fajr, day.fajr),
    PrayerRow(R.string.prayer_dhuhr, day.dhuhr),
    PrayerRow(R.string.prayer_asr, day.asr),
    PrayerRow(R.string.prayer_maghrib, day.maghrib),
    PrayerRow(R.string.prayer_isha, day.isha),
)

private fun countdown(millis: Long): String {
    val seconds = (millis.coerceAtLeast(0L) + 999L) / 1000L
    return String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, (seconds / 60) % 60, seconds % 60)
}

@Composable
private fun LocationHeader(name: String, fontSize: Int) {
    val fg = LocalWidgetForeground.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.NearMe, null, tint = fg, modifier = Modifier.size((fontSize + 2).dp))
        Spacer(Modifier.width(8.dp))
        Text(name, color = fg, fontSize = fontSize.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PrayerLine(row: PrayerRow, highlighted: Boolean, accent: Color, fontSize: Int, formatter: DateTimeFormatter, modifier: Modifier = Modifier) {
    val fg = LocalWidgetForeground.current
    Row(
        modifier
            .fillMaxWidth()
            .then(if (highlighted) Modifier.background(fg.copy(alpha = 0.14f), iosCorner(8.dp)).padding(horizontal = 6.dp, vertical = 1.dp) else Modifier),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(row.name), color = fg, fontSize = fontSize.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(formatClock(row.time, formatter), color = accent, fontSize = fontSize.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun PrayerList(rows: List<PrayerRow>, nextIndex: Int, passedCount: Int, accent: Color, fontSize: Int, formatter: DateTimeFormatter, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.SpaceEvenly) {
        rows.forEachIndexed { i, row ->
            PrayerLine(row, i == nextIndex, accent, fontSize, formatter, Modifier.graphicsLayer { alpha = if (i < passedCount) 0.5f else 1f })
        }
    }
}

/** Today's prayer times and a live countdown to the next one, in three sizes. */
@Composable
internal fun PrayerWidget(size: WidgetSize) {
    val now by rememberNow(1_000)
    val solar = rememberSolar(now)
    val fg = LocalWidgetForeground.current
    if (solar == null) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center) {
            Icon(Icons.Rounded.NearMe, null, tint = fg, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.weather_set_location), color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        return
    }
    val formatter = rememberClockFormatter()
    // Mint on the green card; a darker green when the widget is light.
    val accent = if (fg.luminance() > 0.5f) Color(0xFFA9F0CF) else Color(0xFF1B6B4A)
    val todayRows = rowsOf(solar.today)
    val todayNext = todayRows.indexOfFirst { it.time != null && it.time > now }
    // After Isya the list switches to tomorrow's times, with the first one (Imsak) as the coming prayer,
    // like prayer apps do; before that the passed ones are dimmed and the coming one is highlighted.
    val tomorrowRows = rowsOf(solar.tomorrow)
    val afterIsya = todayNext < 0
    val rows = if (afterIsya) tomorrowRows else todayRows
    val nextIndex = if (afterIsya) tomorrowRows.indexOfFirst { it.time != null } else todayNext
    val next: PrayerRow? = rows.getOrNull(nextIndex)
    val passedCount = if (afterIsya) 0 else todayNext
    val remaining = next?.time?.let { it - now }
    val countdownText = remaining?.let(::countdown) ?: "--:--:--"
    val divider: @Composable () -> Unit = {
        Box(Modifier.fillMaxWidth().height(1.dp).background(accent.copy(alpha = 0.55f)))
    }

    when (size) {
        // The reference widget: location, a thin line and the six times, the coming one highlighted.
        WidgetSize.Small -> Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { LocationHeader(solar.placeName, 15) }
                Text(countdownText, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Spacer(Modifier.height(7.dp))
            divider()
            PrayerList(rows, nextIndex, passedCount, accent, 13, formatter, Modifier.weight(1f))
        }
        WidgetSize.Medium -> Row(Modifier.fillMaxSize().padding(16.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                LocationHeader(solar.placeName, 15)
                Column {
                    Text(stringResource(R.string.prayer_next).uppercase(), color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Text(next?.let { stringResource(it.name) } ?: "--", color = fg, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(formatClock(next?.time, formatter), color = accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Text(countdownText, color = fg, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Spacer(Modifier.width(16.dp))
            PrayerList(rows, nextIndex, passedCount, accent, 14, formatter, Modifier.width(150.dp).fillMaxHeight())
        }
        WidgetSize.Large, WidgetSize.Tall, WidgetSize.TallLarge, WidgetSize.Pill, WidgetSize.Strip -> Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp)) {
            LocationHeader(solar.placeName, 18)
            Spacer(Modifier.height(10.dp))
            divider()
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.prayer_next).uppercase(), color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Text(next?.let { stringResource(it.name) } ?: "--", color = fg, fontSize = 32.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(formatClock(next?.time, formatter), color = accent, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Text(countdownText, color = fg, fontSize = 40.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(12.dp))
            PrayerList(rows, nextIndex, passedCount, accent, 18, formatter, Modifier.weight(1f))
        }
    }
}
