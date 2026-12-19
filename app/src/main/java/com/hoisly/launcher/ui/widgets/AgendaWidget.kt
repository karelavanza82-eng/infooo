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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit

/*
 * "Agenda" (iOS 27 Calendar Events): red weekday, very large day number, then each event as a tinted block with a
 * colour bar, its title and its time. Events are read from the phone calendar by itself.
 */

private val SfBold = FontFamily(Font(R.font.ios_bold_tann, FontWeight.Bold))
private val SfRegular = FontFamily(Font(R.font.ios_sf_regular, FontWeight.Normal))
private val WeekdayRed = Color(0xFFFF453A)
private const val AGENDA_DAYS = 45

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
    // Re-read every minute, so a new or edited event shows up without touching the widget.
    val loaded by produceState(emptyList<CalendarEvent>(), now, environment.calendarAllowed) {
        value = CalendarEvents.upcoming(context, limit = 40, days = AGENDA_DAYS)
    }
    val events = loaded.filter { !lastDay(it).isBefore(date) }

    val list: @Composable (Modifier, Int) -> Unit = { modifier, rows ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            when {
                !environment.calendarAllowed -> Text(
                    stringResource(R.string.calendar_no_permission), color = ink.copy(alpha = 0.8f),
                    fontSize = 13.sp, fontFamily = SfBold, lineHeight = 16.sp,
                )
                events.isEmpty() -> Text(
                    stringResource(R.string.widget_agenda_empty), color = ink.copy(alpha = 0.55f),
                    fontSize = 14.sp, fontFamily = SfBold,
                )
                else -> events.take(rows).forEach { EventBlock(it, date) }
            }
        }
    }

    val header: @Composable (TextUnit) -> Unit = { daySize ->
        Text(weekday, color = WeekdayRed, fontSize = 14.sp, lineHeight = 17.sp, fontFamily = SfBold, maxLines = 1)
        Text(date.dayOfMonth.toString(), color = ink, fontSize = daySize, lineHeight = daySize * 1.06f, fontFamily = SfBold, maxLines = 1)
    }

    // The card is a fixed design size, so the system font size must not push the blocks out of it.
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
        when (size) {
            WidgetSize.Small -> Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
                header(42.sp)
                Spacer(Modifier.height(6.dp))
                list(Modifier.fillMaxWidth().weight(1f), 2)
            }
            WidgetSize.Medium -> Row(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 18.dp)) {
                Column(Modifier.width(126.dp).fillMaxHeight()) { header(72.sp) }
                list(Modifier.weight(1f).fillMaxHeight(), 3)
            }
            WidgetSize.Large, WidgetSize.Tall, WidgetSize.TallLarge, WidgetSize.Pill, WidgetSize.Strip -> Column(Modifier.fillMaxSize().padding(20.dp)) {
                header(64.sp)
                Spacer(Modifier.height(10.dp))
                list(Modifier.fillMaxWidth().weight(1f), 6)
            }
        }
    }
}

@Composable
private fun EventBlock(event: CalendarEvent, today: LocalDate) {
    val context = LocalContext.current
    val onDark = LocalWidgetForeground.current.luminance() > 0.5f
    val base = Color(event.color or 0xFF000000.toInt())
    val titleColor = if (onDark) lerp(base, Color.White, 0.18f) else lerp(base, Color.Black, 0.45f)
    val timeColor = if (onDark) base.copy(alpha = 0.8f) else lerp(base, Color.Black, 0.12f).copy(alpha = 0.75f)
    val day = maxOf(firstDay(event), today)
    val pattern = if (android.text.format.DateFormat.is24HourFormat(context)) "H:mm" else "h:mm"
    val clock = DateTimeFormatter.ofPattern(pattern, currentLocale()).withZone(ZoneId.systemDefault())
    val time = if (event.allDay) stringResource(R.string.calendar_all_day)
    else clock.format(Instant.ofEpochMilli(event.begin)) + "-" + clock.format(Instant.ofEpochMilli(event.end))
    val whenText = if (day == today) time
    else day.format(DateTimeFormatter.ofPattern("d MMM", currentLocale())) + if (event.allDay) "" else " · $time"
    Column(
        Modifier
            .fillMaxWidth()
            .height(35.dp)
            .background(base.copy(alpha = if (onDark) 0.18f else 0.12f), RoundedCornerShape(3.dp))
            .drawBehind {
                drawRoundRect(
                    base, topLeft = Offset(1.dp.toPx(), 2.dp.toPx()),
                    size = Size(3.dp.toPx(), size.height - 4.dp.toPx()), cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
            }
            .padding(start = 9.dp, end = 4.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(event.title, color = titleColor, fontSize = 14.sp, lineHeight = 16.sp, fontFamily = SfBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(whenText, color = timeColor, fontSize = 12.sp, lineHeight = 15.sp, fontFamily = SfBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
