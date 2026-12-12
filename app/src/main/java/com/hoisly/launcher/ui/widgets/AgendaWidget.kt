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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.lerp
import com.hoisly.launcher.R
import com.hoisly.launcher.data.CalendarEvent
import com.hoisly.launcher.data.WidgetSize
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle as JavaTextStyle
import java.util.Date

/*
 * "Agenda": the iOS 27 Calendar Events widget (KWGT preset by Parell), rebuilt natively.
 *   - red weekday in capitals, the day number big and thin,
 *   - all-day events as coloured pills with a round icon (like Christmas Eve / Christmas Day in the preset),
 *   - timed events as a block with a coloured bar on the left, the title and "09:00-10:30" under it.
 * Square (Small) shows the events under the date, wide (Medium) puts the date on the left and the events on the right.
 * Colours come from each event's own calendar colour. The card (Dark / Light / Forest / Glass...) is the normal widget
 * background and the whole widget is one tap target (see HomeCallbacks).
 */

private val SfBold = FontFamily(Font(R.font.ios_sf_bold, FontWeight.Bold))
private val SfRegular = FontFamily(Font(R.font.ios_sf_regular, FontWeight.Normal))
private val WeekdayRed = Color(0xFFFF453A)
private val PillIcons: List<ImageVector> = listOf(Icons.Rounded.Star, Icons.Rounded.CardGiftcard, Icons.Rounded.CalendarMonth)

@Composable
internal fun AgendaWidget(size: WidgetSize) {
    val today by rememberNow(60_000)
    val date = Instant.ofEpochMilli(today).atZone(ZoneId.systemDefault()).toLocalDate()
    val locale = currentLocale()
    val ink = LocalWidgetForeground.current
    val environment = LocalWidgetEnvironment.current
    val weekday = date.dayOfWeek.getDisplayName(JavaTextStyle.FULL, locale).uppercase(locale)
    val day = date.dayOfMonth.toString()

    val events: @Composable (Modifier, Dp) -> Unit = { modifier, budget ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.Bottom)) {
            when {
                !environment.calendarAllowed -> Text(
                    stringResource(R.string.calendar_no_permission), color = ink.copy(alpha = 0.8f),
                    fontSize = 13.sp, fontFamily = SfBold, lineHeight = 16.sp,
                )
                environment.events.isEmpty() -> Text(
                    stringResource(R.string.widget_agenda_empty), color = ink.copy(alpha = 0.55f),
                    fontSize = 14.sp, fontFamily = SfBold,
                )
                else -> {
                    var used = 0.dp
                    environment.events.forEachIndexed { index, event ->
                        val h = if (event.allDay) PillHeight else BlockHeight
                        if (used + h > budget) return@forEachIndexed
                        used += h + 5.dp
                        if (event.allDay) EventPill(event, index) else EventBlock(event)
                    }
                }
            }
        }
    }

    if (size == WidgetSize.Small) {
        Column(Modifier.fillMaxSize().padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)) {
            Text(weekday, color = WeekdayRed, fontSize = 14.sp, fontFamily = SfBold, maxLines = 1, letterSpacing = 0.2.sp)
            Text(day, color = ink, fontSize = 42.sp, fontFamily = SfRegular, fontWeight = FontWeight.Light, lineHeight = 44.sp)
            Spacer(Modifier.height(4.dp))
            events(Modifier.fillMaxWidth().weight(1f), 82.dp)
        }
    } else {
        Row(Modifier.fillMaxSize().padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)) {
            Column(Modifier.width(104.dp).fillMaxHeight()) {
                Text(weekday, color = WeekdayRed, fontSize = 14.sp, fontFamily = SfBold, maxLines = 1, letterSpacing = 0.2.sp)
                Text(day, color = ink, fontSize = 58.sp, fontFamily = SfRegular, fontWeight = FontWeight.Light, lineHeight = 60.sp)
            }
            events(Modifier.weight(1f).fillMaxHeight(), 140.dp)
        }
    }
}

private val PillHeight = 28.dp
private val BlockHeight = 38.dp

/** The event's colour made readable on the current card: lighter on dark cards, a bit deeper on light ones. */
@Composable
private fun readable(event: CalendarEvent): Color {
    val base = Color(event.color or 0xFF000000.toInt())
    return if (LocalWidgetForeground.current.luminance() > 0.5f) lerp(base, Color.White, 0.28f) else lerp(base, Color.Black, 0.22f)
}

@Composable
private fun EventPill(event: CalendarEvent, index: Int) {
    val tone = readable(event)
    Row(
        Modifier.fillMaxWidth().height(PillHeight).background(tone.copy(alpha = 0.20f), CircleShape).padding(start = 3.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(22.dp).background(tone, CircleShape), contentAlignment = Alignment.Center) {
            Icon(PillIcons[index % PillIcons.size], null, tint = Color.Black.copy(alpha = 0.82f), modifier = Modifier.size(13.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(event.title, color = tone, fontSize = 13.sp, fontFamily = SfBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EventBlock(event: CalendarEvent) {
    val tone = readable(event)
    // SHORT time already follows the phone's 12 / 24 hour setting.
    val timeFormat = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT)
    val range = timeFormat.format(Date(event.begin)) + "–" + timeFormat.format(Date(event.end))
    Row(
        Modifier.fillMaxWidth().height(BlockHeight).background(tone.copy(alpha = 0.16f), RoundedCornerShape(8.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.padding(start = 4.dp).width(3.dp).fillMaxHeight(0.72f).background(tone, RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(7.dp))
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(event.title, color = tone, fontSize = 13.sp, fontFamily = SfBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(range, color = tone.copy(alpha = 0.7f), fontSize = 11.sp, fontFamily = SfBold, maxLines = 1)
        }
    }
}
