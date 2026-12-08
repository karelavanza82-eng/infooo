package com.hoisly.launcher.ui.widgets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.data.WidgetSize
import com.hoisly.launcher.data.displayTemperature
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import kotlin.math.ceil

/*
 * "Hiosly 2" widgets and new widgets, ported from the Scriptable (iOS) scripts to Compose.
 * Everything here works offline except the weather one, which uses the app's own Open-Meteo data
 * (no API key): the Scriptable originals needed an OpenWeather key, a Google Sheet or typed-in parameters.
 */

private val Amber = Color(0xFFFFD723)
private val Lime = Color(0xFFCCFF00)
private val Lavender = Color(0xFFB8BDFB)
private val Gold = Color(0xFFFFD700)

/** A ring with a progress arc (0..1) starting at the top, like the progress ring of the Scriptable "Birthday" widget. */
@Composable
private fun ProgressRing(progress: Float, size: Dp, stroke: Dp, color: Color, track: Color, content: @Composable () -> Unit) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val width = stroke.toPx()
            val inset = width / 2
            val arcSize = Size(this.size.width - width, this.size.height - width)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(width))
            drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(inset, inset), arcSize, style = Stroke(width, cap = StrokeCap.Round))
        }
        content()
    }
}

// region Clock · Hiosly 2 = Time Progress (ModularTimeProgress.js)

private class Progress(val day: Float, val week: Float, val month: Float, val year: Float)

private fun progressAt(millis: Long): Progress {
    val t = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    val secondOfDay = t.toLocalTime().toSecondOfDay().toFloat()
    val dayLength = 86_400f
    val date = t.toLocalDate()
    return Progress(
        day = secondOfDay / dayLength,
        // Weeks start on Monday, like the script.
        week = ((date.dayOfWeek.value - 1) * dayLength + secondOfDay) / (7 * dayLength),
        month = ((date.dayOfMonth - 1) * dayLength + secondOfDay) / (date.lengthOfMonth() * dayLength),
        year = ((date.dayOfYear - 1) * dayLength + secondOfDay) / (date.lengthOfYear() * dayLength),
    )
}

/** Time and how far through the day, week, month and year we are. */
@Composable
internal fun TimeProgressWidget(size: WidgetSize) {
    val now by rememberNow(30_000)
    val fg = LocalWidgetForeground.current
    val progress = progressAt(now)
    val time = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
    val clock = time.format(DateTimeFormatter.ofPattern("HH:mm"))
    val date = time.format(DateTimeFormatter.ofPattern("EEE, d MMM", currentLocale()))
    if (size == WidgetSize.Small) {
        Column(Modifier.fillMaxSize().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.progress_today), color = fg.copy(alpha = 0.6f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Spacer(Modifier.weight(1f))
            ProgressRing(progress.day, 100.dp, 9.dp, Amber, fg.copy(alpha = 0.14f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(clock, color = fg, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("${(progress.day * 100).toInt()}%", color = fg.copy(alpha = 0.6f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.weight(1f))
            Text(date, color = fg.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    } else {
        Row(Modifier.fillMaxSize().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(120.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.progress_today), color = fg.copy(alpha = 0.6f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Column {
                    Text(clock, color = fg, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                    Text(date, color = fg.copy(alpha = 0.7f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ProgressBar(stringResource(R.string.progress_day), progress.day, Amber)
                ProgressBar(stringResource(R.string.progress_week), progress.week, Lime)
                ProgressBar(stringResource(R.string.progress_month), progress.month, Lavender)
                ProgressBar(stringResource(R.string.progress_year), progress.year, Color(0xFF00E5FF))
            }
        }
    }
}

@Composable
private fun ProgressBar(label: String, value: Float, color: Color) {
    val fg = LocalWidgetForeground.current
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = fg.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text("${(value * 100).toInt()}%", color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).background(fg.copy(alpha = 0.14f), CircleShape)) {
            Box(Modifier.fillMaxWidth(value.coerceIn(0.02f, 1f)).fillMaxHeight().background(color, CircleShape))
        }
    }
}

// endregion

// region Calendar · Hiosly 2 = Countdown (MyCountdowns.js)

/**
 * Days left until the next event of the system calendar (needs the calendar permission), or until New Year when
 * there is none. The Scriptable original read its dates from a JSON file or a Google Sheet.
 */
@Composable
internal fun CountdownWidget(size: WidgetSize) {
    val now by rememberNow(60_000)
    val fg = LocalWidgetForeground.current
    val environment = LocalWidgetEnvironment.current
    val zone = ZoneId.systemDefault()
    val upcoming = environment.events.filter { it.begin > now }.sortedBy { it.begin }
    val next = upcoming.firstOrNull()
    val today = LocalDate.now(zone)
    val newYear = LocalDate.of(today.year + 1, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
    val yearStart = LocalDate.of(today.year, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
    val target = next?.begin ?: newYear
    val remaining = (target - now).coerceAtLeast(0L)
    val window = if (next != null) 7L * 86_400_000L else (newYear - yearStart)
    val progress = (1f - remaining.toFloat() / window.toFloat()).coerceIn(0f, 1f)
    val hours = remaining < 86_400_000L
    val number = if (hours) ceil(remaining / 3_600_000.0).toInt() else ceil(remaining / 86_400_000.0).toInt()
    val unit = stringResource(
        when {
            hours -> R.string.countdown_hours
            number == 1 -> R.string.countdown_day
            else -> R.string.countdown_days
        },
    )
    val title = next?.title ?: (stringResource(R.string.countdown_new_year) + " " + (today.year + 1))
    val ring: @Composable (Dp) -> Unit = { ringSize ->
        ProgressRing(progress, ringSize, 9.dp, Amber, fg.copy(alpha = 0.14f)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(number.toString(), color = fg, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text(unit, color = fg.copy(alpha = 0.6f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (size == WidgetSize.Small) {
        Column(Modifier.fillMaxSize().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.countdown_title), color = fg.copy(alpha = 0.6f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Spacer(Modifier.weight(1f))
            ring(100.dp)
            Spacer(Modifier.weight(1f))
            Text(title, color = Lime, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        Row(Modifier.fillMaxSize().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            ring(112.dp)
            Spacer(Modifier.width(20.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.countdown_title), color = fg.copy(alpha = 0.6f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(6.dp))
                Text(title, color = Lime, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                val formatter = DateTimeFormatter.ofPattern("EEE d MMM · HH:mm", currentLocale())
                val rows = if (next == null) emptyList() else upcoming.drop(1).take(2)
                if (next != null) {
                    Text(Instant.ofEpochMilli(next.begin).atZone(zone).format(formatter), color = fg.copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 1)
                    rows.forEach {
                        Spacer(Modifier.height(8.dp))
                        Text(it.title, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(Instant.ofEpochMilli(it.begin).atZone(zone).format(formatter), color = fg.copy(alpha = 0.6f), fontSize = 11.sp, maxLines = 1)
                    }
                } else {
                    Text(
                        stringResource(if (environment.calendarAllowed) R.string.calendar_no_events else R.string.calendar_no_permission),
                        color = fg.copy(alpha = 0.6f), fontSize = 12.sp, lineHeight = 15.sp,
                    )
                }
            }
        }
    }
}

// endregion

// region Weather · Hiosly 2 = Minimal Weather (MinimalWeather.js)

/** "It's 24° now in Jakarta." in the script's grey / white / gold, with the day's range and the next hours. */
@Composable
internal fun MinimalWeatherWidget(size: WidgetSize) {
    val weather = LocalWidgetEnvironment.current.weather
    val forecast = weather.forecast
    val place = weather.place
    if (place == null || forecast == null) {
        WeatherPlaceholder(place == null)
        return
    }
    val fg = LocalWidgetForeground.current
    val gray = fg.copy(alpha = 0.55f)
    val city = place.name.substringBefore(',').trim()
    val temperature = displayTemperature(forecast.temperature, weather.fahrenheit)
    val fontSize = if (city.length > 7) 18.sp else 23.sp
    val its = stringResource(R.string.weather_min_its)
    val nowWord = stringResource(R.string.weather_min_now)
    val inWord = stringResource(R.string.weather_min_in)
    val line1 = buildAnnotatedString {
        withStyle(SpanStyle(color = gray)) { append("$its ") }
        withStyle(SpanStyle(color = fg)) { append("$temperature° ") }
        withStyle(SpanStyle(color = gray)) { append(nowWord) }
    }
    val line2 = buildAnnotatedString {
        withStyle(SpanStyle(color = gray)) { append("$inWord ") }
        withStyle(SpanStyle(color = Gold)) { append("$city.") }
    }
    val condition = stringResource(forecast.condition.labelRes).lowercase()
    val high = displayTemperature(forecast.todayMax, weather.fahrenheit)
    val low = displayTemperature(forecast.todayMin, weather.fahrenheit)
    val summary: @Composable () -> Unit = {
      Column {
        Text(line1, fontSize = fontSize, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = fontSize * 1.2f)
        Text(line2, fontSize = fontSize, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = fontSize * 1.2f)
        Spacer(Modifier.height(6.dp))
        Text(condition, color = gray, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
      }
    }
    if (size == WidgetSize.Small) {
        Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.SpaceBetween) {
            summary()
            Row(verticalAlignment = Alignment.CenterVertically) {
                WeatherGlyph(forecast.condition, forecast.isDay, 22.dp, tint = fg)
                Spacer(Modifier.width(8.dp))
                Text("H $high°  L $low°", color = gray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    } else {
        Row(Modifier.fillMaxSize().padding(18.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                summary()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WeatherGlyph(forecast.condition, forecast.isDay, 22.dp, tint = fg)
                    Spacer(Modifier.width(8.dp))
                    Text("H $high°  L $low°", color = gray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly) {
                forecast.upcomingHours(4).forEach { hour ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("%02d".format(hour.time.hour), color = gray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(24.dp))
                        WeatherGlyph(hour.condition, hour.isDay, 18.dp, tint = fg)
                        Spacer(Modifier.width(8.dp))
                        Text("${displayTemperature(hour.temperature, weather.fahrenheit)}°", color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// endregion

// region Quote (MyQuotes.js)

private class QuoteText(val text: String, val author: String)

/** Built in, so the widget works offline; the Scriptable original loaded its quotes from a Google Sheet. */
private val Quotes = listOf(
    QuoteText("Well begun is half done.", "Aristotle"),
    QuoteText("Fall seven times, stand up eight.", "Japanese proverb"),
    QuoteText("The journey of a thousand miles begins with one step.", "Lao Tzu"),
    QuoteText("It always seems impossible until it's done.", "Nelson Mandela"),
    QuoteText("Know thyself.", "Delphic maxim"),
    QuoteText("No man ever steps in the same river twice.", "Heraclitus"),
    QuoteText("We suffer more in imagination than in reality.", "Seneca"),
    QuoteText("The unexamined life is not worth living.", "Socrates"),
    QuoteText("Do what you can, with what you have, where you are.", "Theodore Roosevelt"),
    QuoteText("You have power over your mind, not outside events.", "Marcus Aurelius"),
    QuoteText("He who has a why to live can bear almost any how.", "Friedrich Nietzsche"),
    QuoteText("Waste no more time arguing what a good man should be. Be one.", "Marcus Aurelius"),
    QuoteText("Patience is bitter, but its fruit is sweet.", "Aristotle"),
    QuoteText("The only thing we have to fear is fear itself.", "Franklin D. Roosevelt"),
    QuoteText("Make today count.", "Hiosly"),
)

/** The font colours the script drew from its dark-theme colour pairs, one per day. */
private val QuoteAccents = listOf(
    Color(0xFFFFEB3B), Color(0xFF00FFD5), Color(0xFFDDFFAA), Color(0xFFFFB6C1),
    Color(0xFF00E5FF), Color(0xFFE0FF4F), Color(0xFFF1C8A0), Color(0xFF8BDF64),
)

/** A quote that changes every day. */
@Composable
internal fun QuoteWidget(size: WidgetSize) {
    val now by rememberNow(60_000)
    val fg = LocalWidgetForeground.current
    val day = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    // Small widgets only get the short ones.
    val pool = if (size == WidgetSize.Small) Quotes.filter { it.text.length <= 52 } else Quotes
    val quote = pool[(day % pool.size).toInt()]
    val accent = QuoteAccents[(day % QuoteAccents.size).toInt()]
    Column(Modifier.fillMaxSize().padding(if (size == WidgetSize.Small) 16.dp else 20.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Text("“", color = accent, fontSize = 44.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp)
        Text(
            quote.text,
            color = fg,
            fontSize = if (size == WidgetSize.Small) 16.sp else 22.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = if (size == WidgetSize.Small) 20.sp else 27.sp,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
        Text("— ${quote.author}", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// endregion

// region Colour of the day (WearClrAccHindu.js)

private class DayColor(val name: String, val color: Color, val reason: String)

/** Index 0 = Sunday. Colours and meanings from the script, shortened. */
private val DayColors = listOf(
    DayColor("Red", Color(0xFFFF0000), "Energy, vitality and power. The day of the Sun."),
    DayColor("White", Color(0xFFFFFFFF), "Peace, purity and calm. A day for mental clarity."),
    DayColor("Orange-Red", Color(0xFFFF4500), "Strength, passion and courage. A day for perseverance."),
    DayColor("Green", Color(0xFF00A86B), "Growth, prosperity and renewal. A day for clear communication."),
    DayColor("Yellow", Color(0xFFFFD700), "Knowledge, learning and positivity."),
    DayColor("Light Blue", Color(0xFF87CEFA), "Harmony, devotion and beauty. A day for relationships."),
    DayColor("Black", Color(0xFF000000), "Protection, discipline and endurance."),
)

@Composable
private fun ColorDot(color: Color, size: Dp) {
    Box(Modifier.size(size).background(color, CircleShape).border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape))
}

/** The colour to wear today, and tomorrow's. */
@Composable
internal fun ColorDayWidget(size: WidgetSize) {
    val now by rememberNow(60_000)
    val fg = LocalWidgetForeground.current
    val locale = currentLocale()
    val date = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = DayColors[date.dayOfWeek.value % 7]
    val tomorrowDate = date.plusDays(1)
    val tomorrow = DayColors[tomorrowDate.dayOfWeek.value % 7]
    val dayName = date.dayOfWeek.getDisplayName(JavaTextStyle.FULL, locale)
    if (size == WidgetSize.Small) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.colorday_title), color = fg.copy(alpha = 0.6f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ColorDot(today.color, 70.dp) }
            Column {
                Text(today.name, color = fg, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(dayName, color = fg.copy(alpha = 0.6f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    } else {
        Row(Modifier.fillMaxSize().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.fillMaxHeight().weight(1f), verticalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.colorday_title), color = fg.copy(alpha = 0.6f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ColorDot(today.color, 46.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(today.name, color = fg, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(dayName, color = fg.copy(alpha = 0.6f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(today.reason, color = fg.copy(alpha = 0.75f), fontSize = 12.sp, lineHeight = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(16.dp))
            Column(
                Modifier.fillMaxHeight().width(92.dp).background(fg.copy(alpha = 0.08f), RoundedCornerShape(16.dp)).padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(stringResource(R.string.colorday_tomorrow), color = fg.copy(alpha = 0.6f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                ColorDot(tomorrow.color, 38.dp)
                Spacer(Modifier.height(8.dp))
                Text(tomorrow.name, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2)
            }
        }
    }
}

// endregion
