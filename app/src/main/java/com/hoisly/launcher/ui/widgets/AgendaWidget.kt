package com.hoisly.launcher.ui.widgets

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.lerp
import com.hoisly.launcher.R
import com.hoisly.launcher.data.CalendarEvent
import com.hoisly.launcher.data.CalendarEvents
import com.hoisly.launcher.data.WidgetSize
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle as JavaTextStyle
import java.util.Date

/*
 * "Agenda": today's date plus the events of the coming weeks, read from the phone calendar by itself (holidays,
 * birthdays, meetings). Nothing is typed in by hand. Each row: date, colour bar, title and when.
 */

private val SfBold = FontFamily(Font(R.font.ios_sf_bold, FontWeight.Bold))
private val SfRegular = FontFamily(Font(R.font.ios_sf_regular, FontWeight.Normal))
private val WeekdayRed = Color(0xFFFF453A)
private const val AGENDA_DAYS = 45
private val RowHeight = 34.dp

/** All-day events are stored as UTC midnight, timed events as real instants. */
private fun firstDay(event: CalendarEvent): LocalDate =
    Instant.ofEpochMilli(event.begin).atZone(if (event.allDay) ZoneOffset.UTC else ZoneId.systemDefault()).toLocalDate()

private fun lastDay(event: CalendarEvent): LocalDate =
    Instant.ofEpochMilli(event.end - 1).atZone(if (event.allDay) ZoneOffset.UTC else ZoneId.systemDefault()).toLocalDate()

@Composable
internal fun AgendaWidget(size: WidgetSize) {
    val context = LocalContext.current.applicationContext
    val now by rememberNow(60_000)
    val date = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
    val locale = currentLocale()
    val ink = LocalWidgetForeground.current
    val environment = LocalWidgetEnvironment.current
    val weekday = date.dayOfWeek.getDisplayName(JavaTextStyle.FULL, locale).uppercase(locale)
    val month = date.month.getDisplayName(JavaTextStyle.FULL, locale).uppercase(locale)
    // Re-read every minute, so a new or edited event shows up without touching the widget.
    val loaded by produceState(emptyList<CalendarEvent>(), now, environment.calendarAllowed) {
        value = CalendarEvents.upcoming(context, limit = 40, days = AGENDA_DAYS)
    }
    val events = loaded.filter { !lastDay(it).isBefore(date) }

    val list: @Composable (Modifier, Int) -> Unit = { modifier, rows ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            when {
                !environment.calendarAllowed -> Text(
                    stringResource(R.string.calendar_no_permission), color = ink.copy(alpha = 0.8f),
                    fontSize = 13.sp, fontFamily = SfBold, lineHeight = 16.sp,
                )
                events.isEmpty() -> Text(
                    stringResource(R.string.widget_agenda_empty), color = ink.copy(alpha = 0.55f),
                    fontSize = 14.sp, fontFamily = SfBold,
                )
                else -> events.take(rows).forEach { EventRow(it, date) }
            }
        }
    }

    val header: @Composable () -> Unit = {
        Text(weekday, color = WeekdayRed, fontSize = 13.sp, fontFamily = SfBold, maxLines = 1)
        Text(date.dayOfMonth.toString(), color = ink, fontSize = 44.sp, fontFamily = SfRegular, fontWeight = FontWeight.Light, lineHeight = 46.sp)
        Text(month, color = ink.copy(alpha = 0.55f), fontSize = 11.sp, fontFamily = SfBold, maxLines = 1)
    }

    when (size) {
        WidgetSize.Small -> Column(Modifier.fillMaxSize().padding(14.dp)) {
            Text("$weekday ${date.dayOfMonth}", color = WeekdayRed, fontSize = 13.sp, fontFamily = SfBold, maxLines = 1)
            Spacer(Modifier.height(8.dp))
            list(Modifier.fillMaxWidth().weight(1f), 3)
        }
        WidgetSize.Medium -> Row(Modifier.fillMaxSize().padding(14.dp)) {
            Column(Modifier.width(96.dp).fillMaxHeight()) { header() }
            list(Modifier.weight(1f).fillMaxHeight(), 4)
        }
        WidgetSize.Large -> Column(Modifier.fillMaxSize().padding(18.dp)) {
            header()
            Spacer(Modifier.height(10.dp))
            list(Modifier.fillMaxWidth().weight(1f), 6)
        }
    }
}

/** The event's colour made readable on the current card: lighter on dark cards, a bit deeper on light ones. */
@Composable
private fun readable(event: CalendarEvent): Color {
    val base = Color(event.color or 0xFF000000.toInt())
    return if (LocalWidgetForeground.current.luminance() > 0.5f) lerp(base, Color.White, 0.28f) else lerp(base, Color.Black, 0.22f)
}

@Composable
private fun EventRow(event: CalendarEvent, today: LocalDate) {
    val ink = LocalWidgetForeground.current
    val locale = currentLocale()
    val day = maxOf(firstDay(event), today)
    val shortDay = day.format(DateTimeFormatter.ofPattern("EEE", locale))
    val time = if (event.allDay) "" else " · " + java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(Date(event.begin))
    val dayLabel = day.format(DateTimeFormatter.ofPattern("d MMM", locale))
    Row(Modifier.fillMaxWidth().height(RowHeight), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).height(28.dp).background(readable(event), RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(7.dp))
        Column(Modifier.weight(1f)) {
            Text(event.title, color = ink, fontSize = 13.sp, lineHeight = 15.sp, fontFamily = SfBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$shortDay, $dayLabel$time", color = ink.copy(alpha = 0.6f), fontSize = 11.sp, lineHeight = 13.sp, fontFamily = SfBold, maxLines = 1)
        }
    }
}
