package com.hoisly.launcher.lockscreen

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.data.Forecast
import com.hoisly.launcher.data.WeatherRepository
import com.hoisly.launcher.data.atNow
import com.hoisly.launcher.ui.widgets.LOCK_WIDGET_COLOR_ID
import com.hoisly.launcher.ui.widgets.WidgetColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * The extra lock-screen widgets of the iOS 16 reference (rain, precipitation chart, date, zone clock, alarm).
 * Every value is read live: weather from [WeatherRepository] (Open-Meteo), date / time / alarm from the system.
 * When a source is not available (no weather place chosen, no forecast yet) the widget says so instead of
 * showing a made-up number.
 */
private val SfRegular = FontFamily(Font(R.font.ios_sf_regular, FontWeight.Normal))

@Composable
private fun inkColor(): Color = WidgetColors.text(LOCK_WIDGET_COLOR_ID) ?: Color.White

@Composable
private fun rememberNowMillis(intervalMs: Long): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(intervalMs) { while (true) { now = System.currentTimeMillis(); delay(intervalMs) } }
    return now
}

// ---------------------------------------------------------------- shared cards

@Composable
private fun CircleCard(modifier: Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.size(64.dp).wallpaperGlass(CircleShape, tint = Color.Black.copy(alpha = 0.18f), border = Color.White.copy(alpha = 0.20f)),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun WideCard(modifier: Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier.width(150.dp).height(64.dp)
            .wallpaperGlass(shape, tint = Color.Black.copy(alpha = 0.18f), border = Color.White.copy(alpha = 0.20f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) { content() }
}

// ---------------------------------------------------------------- weather data

/** What the rain widgets need from the forecast, all in percent (null = not known). */
internal data class LockRain(
    val hasForecast: Boolean,
    val today: Int?,
    val now: Int?,
    val hours: List<Int>,
)

internal fun rainOf(forecast: Forecast?, nowMillis: Long = System.currentTimeMillis()): LockRain {
    if (forecast == null) return LockRain(false, null, null, emptyList())
    val current = forecast.atNow(nowMillis)
    val upcoming = current.upcomingHours(24, nowMillis).filter { it.precipChance >= 0 }
    val placeNow = LocalDateTime.ofEpochSecond(nowMillis / 1000, 0, ZoneOffset.ofTotalSeconds(forecast.utcOffsetSeconds))
    val today = upcoming.filter { it.time.toLocalDate() == placeNow.toLocalDate() }.maxOfOrNull { it.precipChance }
    return LockRain(true, today, upcoming.firstOrNull()?.precipChance, upcoming.map { it.precipChance })
}

@Composable
private fun rememberLockRain(): LockRain {
    val weather = rememberLockWeather()
    val context = LocalContext.current
    val forecast = weather.forecast
    // A forecast cached by an older version has no rain chances: fetch once more to get them.
    val tried = remember { BooleanArray(1) }
    val missing = forecast != null && forecast.hourly.firstOrNull()?.precipChance == -1
    LaunchedEffect(missing) {
        if (missing && !tried[0]) {
            tried[0] = true
            runCatching { WeatherRepository.get(context).refresh() }
        }
    }
    val tick = rememberNowMillis(60_000L)
    return remember(forecast, tick) { rainOf(forecast, tick) }
}

// ---------------------------------------------------------------- rain widgets

/** Wide "RAIN / Today 50%" widget with a bar that fills with the chance. */
@Composable
fun LockRainWide(modifier: Modifier = Modifier) {
    val ink = inkColor()
    val rain = rememberLockRain()
    val chance = rain.today
    WideCard(modifier) {
        Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.WaterDrop, null, tint = ink, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text("HUJAN", color = ink, maxLines = 1, style = TextStyle(fontFamily = LockSfBold, fontSize = 13.sp, lineHeight = 14.sp))
            }
            Text(
                when {
                    !rain.hasForecast -> "Atur cuaca"
                    chance == null -> "—"
                    else -> "Hari ini $chance%"
                },
                color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = LockSfMedium, fontSize = 15.sp, lineHeight = 16.sp),
            )
            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(ink.copy(alpha = 0.28f))) {
                Box(Modifier.fillMaxWidth(((chance ?: 0) / 100f).coerceIn(0f, 1f)).height(5.dp).clip(CircleShape).background(ink))
            }
        }
    }
}

/** Round widget with the rain chance of the current hour as a ring and the number inside. */
@Composable
fun LockRainRing(modifier: Modifier = Modifier) {
    val ink = inkColor()
    val rain = rememberLockRain()
    val chance = rain.now
    CircleCard(modifier) {
        Canvas(Modifier.size(58.dp)) {
            val w = 4.dp.toPx()
            val inset = w / 2f
            val arcSize = Size(size.width - w, size.height - w)
            drawArc(ink.copy(alpha = 0.22f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
            drawArc(ink, -90f, 360f * ((chance ?: 0) / 100f), false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (chance == null) "—" else "$chance", color = ink,
                style = TextStyle(fontFamily = LockSfBold, fontSize = 19.sp, lineHeight = 20.sp),
            )
            Icon(Icons.Rounded.WaterDrop, null, tint = ink.copy(alpha = 0.85f), modifier = Modifier.size(10.dp))
        }
    }
}

/** Wide bar chart of the rain chance of every hour of the next 24 hours. */
@Composable
fun LockPrecipChart(modifier: Modifier = Modifier) {
    val ink = inkColor()
    val rain = rememberLockRain()
    WideCard(modifier) {
        Column(Modifier.fillMaxHeight()) {
            Text("HUJAN 24 JAM", color = ink, maxLines = 1, style = TextStyle(fontFamily = LockSfBold, fontSize = 11.sp, lineHeight = 12.sp))
            Spacer(Modifier.height(4.dp))
            if (rain.hours.isEmpty()) {
                Text(
                    if (rain.hasForecast) "—" else "Atur cuaca", color = ink.copy(alpha = 0.8f),
                    style = TextStyle(fontFamily = LockSfMedium, fontSize = 13.sp),
                )
            } else {
                Canvas(Modifier.fillMaxWidth().height(32.dp)) {
                    val n = rain.hours.size
                    val slot = size.width / n
                    val bar = (slot * 0.55f).coerceAtLeast(1.5f)
                    rain.hours.forEachIndexed { i, pct ->
                        val h = (size.height * pct / 100f).coerceAtLeast(1.5f)
                        drawRoundRect(
                            ink.copy(alpha = if (pct == 0) 0.30f else 0.95f),
                            Offset(slot * i + (slot - bar) / 2f, size.height - h), Size(bar, h), CornerRadius(bar / 2f),
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- date + zone clock

/** Round "MON / 6" widget. */
@Composable
fun LockDateCircle(modifier: Modifier = Modifier) {
    val ink = inkColor()
    val now = rememberNowMillis(30_000L)
    val day = remember(now) { SimpleDateFormat("EEE", Locale.getDefault()).format(Date(now)).uppercase(Locale.getDefault()).take(4) }
    val number = remember(now) { Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.DAY_OF_MONTH) }
    CircleCard(modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(day, color = ink.copy(alpha = 0.85f), maxLines = 1, style = TextStyle(fontFamily = LockSfBold, fontSize = 11.sp, lineHeight = 12.sp))
            Text("$number", color = ink, maxLines = 1, style = TextStyle(fontFamily = LockSfMedium, fontSize = 26.sp, lineHeight = 28.sp))
        }
    }
}

/** Round clock showing the phone's time zone code ("WIB") above the time. */
@Composable
fun LockZoneClock(modifier: Modifier = Modifier) {
    val ink = inkColor()
    val context = LocalContext.current
    val now = rememberNowMillis(15_000L)
    val is24 = android.text.format.DateFormat.is24HourFormat(context)
    val zone = remember(now) {
        val tz = TimeZone.getDefault()
        tz.getDisplayName(tz.inDaylightTime(Date(now)), TimeZone.SHORT, Locale.getDefault()).take(5).uppercase(Locale.getDefault())
    }
    val time = remember(now, is24) { SimpleDateFormat(if (is24) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(now)) }
    val suffix = remember(now, is24) { if (is24) "" else SimpleDateFormat("a", Locale.getDefault()).format(Date(now)).uppercase(Locale.getDefault()) }
    CircleCard(modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(zone, color = ink.copy(alpha = 0.85f), maxLines = 1, style = TextStyle(fontFamily = LockSfBold, fontSize = 9.sp, lineHeight = 10.sp))
            Text(time, color = ink, maxLines = 1, style = TextStyle(fontFamily = LockSfMedium, fontSize = 17.sp, lineHeight = 18.sp, letterSpacing = (-0.3).sp))
            if (suffix.isNotEmpty()) Text(suffix, color = ink.copy(alpha = 0.85f), maxLines = 1, style = TextStyle(fontFamily = LockSfBold, fontSize = 9.sp, lineHeight = 10.sp))
        }
    }
}

// ---------------------------------------------------------------- alarm

private fun readNextAlarm(context: Context): Long? =
    runCatching { context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime }.getOrNull()

/** The next alarm of the system clock, kept up to date while the lock screen is composed. */
@Composable
private fun rememberNextAlarm(): Long? {
    val context = LocalContext.current
    var trigger by remember { mutableStateOf(readNextAlarm(context)) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) { trigger = readNextAlarm(c) }
        }
        context.registerReceiver(receiver, IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED))
        trigger = readNextAlarm(context)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return trigger
}

/** Text-only "No Alarm" / next alarm widget (the inline style of the reference, no card). */
@Composable
fun LockAlarmWidget(modifier: Modifier = Modifier) {
    val ink = inkColor()
    val context = LocalContext.current
    val trigger = rememberNextAlarm()
    val text = remember(trigger) {
        if (trigger == null) "Tidak ada alarm" else {
            val timeText = android.text.format.DateFormat.getTimeFormat(context).format(Date(trigger))
            val same = Calendar.getInstance().apply { timeInMillis = trigger }.get(Calendar.DAY_OF_YEAR) ==
                Calendar.getInstance().get(Calendar.DAY_OF_YEAR) && trigger - System.currentTimeMillis() < 24 * 3_600_000L
            if (same) timeText else SimpleDateFormat("EEE", Locale.getDefault()).format(Date(trigger)) + " " + timeText
        }
    }
    Column(modifier.width(112.dp)) {
        Icon(if (trigger == null) Icons.Rounded.AlarmOff else Icons.Rounded.Alarm, null, tint = ink, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            text, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start,
            style = TextStyle(fontFamily = SfRegular, fontSize = 16.sp, lineHeight = 19.sp, letterSpacing = (-0.3).sp),
        )
    }
}

// ---------------------------------------------------------------- dispatcher

/** Draws the widget with the stored id [kind]. [level] / [charging] feed the battery based ones. */
@Composable
internal fun LockWidgetItem(kind: String, level: Int, charging: Boolean, modifier: Modifier = Modifier) {
    when (kind) {
        "info" -> LockBatteryStrip(level, charging, modifier)
        "ring_battery", "ring_storage", "ring_day" -> LockRingWidget(kind, level, charging, modifier)
        "rain_wide" -> LockRainWide(modifier)
        "rain_ring" -> LockRainRing(modifier)
        "precip_chart" -> LockPrecipChart(modifier)
        "date_circle" -> LockDateCircle(modifier)
        "clock_circle" -> LockZoneClock(modifier)
        "alarm" -> LockAlarmWidget(modifier)
    }
}
