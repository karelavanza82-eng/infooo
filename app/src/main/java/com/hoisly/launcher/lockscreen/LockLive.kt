package com.hoisly.launcher.lockscreen

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.hoisly.launcher.data.CalendarEvent
import com.hoisly.launcher.data.CalendarEvents
import com.hoisly.launcher.data.SolarCalc
import com.hoisly.launcher.data.WeatherCondition
import com.hoisly.launcher.data.WeatherPlace
import com.hoisly.launcher.data.WeatherRepository
import com.hoisly.launcher.data.atNow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos

/** The next calendar event as the widgets show it. */
internal class EventLine(val start: String, val range: String, val title: String, val today: Boolean)

/**
 * Everything the lock-screen widgets show. The defaults are the SAMPLE the gallery draws; [rememberLockLive] fills the
 * real values (null = unknown right now: no permission, no place, offline).
 */
internal class LockLive(
    val level: Int = 50,
    val charging: Boolean = false,
    val timeText: String = "9:38",
    val dayText: String = "Sat 19",
    val alarmText: String? = "6:00",
    val deviceName: String = "Phone",
    val nowMillis: Long = System.currentTimeMillis(),
    val is24: Boolean = true,
    val tempC: Double? = 23.0,
    val minC: Double? = 15.0,
    val maxC: Double? = 26.0,
    val fahrenheit: Boolean = false,
    val condition: WeatherCondition? = WeatherCondition.PartlyCloudy,
    val aqi: Int? = 24,
    val precip: Int? = 25,
    val uv: Int? = 6,
    val sunText: String? = "19:32",
    val sunIsRise: Boolean = false,
    val calendarAllowed: Boolean = true,
    val event: EventLine? = EventLine("11:00", "11:00-12:00", "Design Review", true),
    val steps: Long? = 3300L,
    val standHours: Int = 6,
) {
    /** Estimates from the step counter (Android has no Activity rings): ~0.04 kcal and ~1 min per 110 steps. */
    val kcal: Int? get() = steps?.let { (it * 0.04).toInt() }
    val minutes: Int? get() = steps?.let { (it / 110L).toInt() }

    companion object {
        fun sample() = LockLive()
    }
}

// ------------------------------------------------------------------ moon (computed locally, always real)

internal class MoonInfo(val illumination: Float, val waxing: Boolean, val name: String, val nextName: String, val nextDays: Int)

internal fun moonInfo(nowMillis: Long): MoonInfo {
    val period = 29.530588853
    val reference = 947_182_440_000L // new moon 2000-01-06 18:14 UTC
    val age = (((nowMillis - reference) / 86_400_000.0) % period + period) % period
    val illumination = ((1.0 - cos(2.0 * PI * age / period)) / 2.0).toFloat()
    val name = when {
        age < 1.0 -> "New Moon"
        age < 6.38 -> "Waxing Crescent"
        age < 8.38 -> "First Quarter"
        age < 13.76 -> "Waxing Gibbous"
        age < 15.76 -> "Full Moon"
        age < 21.14 -> "Waning Gibbous"
        age < 23.14 -> "Last Quarter"
        age < 28.53 -> "Waning Crescent"
        else -> "New Moon"
    }
    val half = period / 2.0
    val toFull = if (age < half) half - age else period - age + half
    val toNew = period - age
    val fullNext = toFull < toNew
    return MoonInfo(illumination, age < half, name, if (fullNext) "Full Moon" else "New Moon", Math.ceil(if (fullNext) toFull else toNew).toInt())
}

// ------------------------------------------------------------------ precipitation chance, UV, air quality (Open-Meteo)

internal class LockExtras(val key: String, val precip: Int?, val uv: Int?, val aqi: Int?, val fetchedAt: Long)

internal object LockExtrasRepo {
    val state: StateFlow<LockExtras?> get() = mutable
    private val mutable = MutableStateFlow<LockExtras?>(null)

    /** Fetches the numbers for the place unless they are fresh (20 min). Failures keep the old numbers. */
    suspend fun refresh(lat: Double, lon: Double) = withContext(Dispatchers.IO) {
        val key = String.format(Locale.ROOT, "%.2f,%.2f", lat, lon)
        val old = mutable.value
        if (old != null && old.key == key && System.currentTimeMillis() - old.fetchedAt < 20 * 60_000L) return@withContext
        val forecast = download("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&hourly=precipitation_probability,uv_index&timezone=auto&forecast_days=1")
        val air = download("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lon&current=us_aqi&timezone=auto")
        if (forecast == null && air == null) return@withContext
        var precip: Int? = old?.takeIf { it.key == key }?.precip
        var uv: Int? = old?.takeIf { it.key == key }?.uv
        var aqi: Int? = old?.takeIf { it.key == key }?.aqi
        runCatching {
            val root = JSONObject(forecast ?: return@runCatching)
            val hourly = root.getJSONObject("hourly")
            val hour = (((System.currentTimeMillis() / 1000L + root.optInt("utc_offset_seconds")) % 86_400L) / 3600L).toInt()
            hourly.optJSONArray("precipitation_probability")?.let { if (hour < it.length() && !it.isNull(hour)) precip = it.getInt(hour) }
            hourly.optJSONArray("uv_index")?.let { if (hour < it.length() && !it.isNull(hour)) uv = Math.round(it.getDouble(hour)).toInt() }
        }
        runCatching {
            val current = JSONObject(air ?: return@runCatching).getJSONObject("current")
            if (!current.isNull("us_aqi")) aqi = Math.round(current.getDouble("us_aqi")).toInt()
        }
        mutable.value = LockExtras(key, precip, uv, aqi, System.currentTimeMillis())
    }

    private fun download(url: String): String? = runCatching {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) null
            else connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}

// ------------------------------------------------------------------ steps today (step counter sensor)

private class StepDay(val steps: Long, val standHours: Int)

@Composable
private fun rememberStepsToday(enabled: Boolean): StepDay? {
    val context = LocalContext.current
    var state by remember { mutableStateOf<StepDay?>(null) }
    DisposableEffect(context, enabled) {
        val prefs = context.applicationContext.getSharedPreferences("lock_steps", Context.MODE_PRIVATE)
        val granted = Build.VERSION.SDK_INT < 29 || context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = if (enabled && granted) manager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) else null
        if (sensor != null && prefs.getString("day", "") == LocalDate.now().toString()) {
            state = StepDay(prefs.getLong("count", 0L), Integer.bitCount(prefs.getInt("mask", 0)))
        }
        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            override fun onSensorChanged(event: SensorEvent) {
                val total = event.values.firstOrNull()?.takeIf { it.isFinite() && it >= 0f }?.toLong() ?: return
                val today = LocalDate.now().toString()
                var count = prefs.getLong("count", 0L)
                var last = prefs.getLong("last", -1L)
                var mask = prefs.getInt("mask", 0)
                if (prefs.getString("day", "") != today) { count = 0L; last = -1L; mask = 0 }
                if (last >= 0L && total >= last) {
                    val delta = total - last
                    count += delta
                    if (delta > 0L) mask = mask or (1 shl LocalTime.now().hour)
                }
                last = total
                prefs.edit().putString("day", today).putLong("count", count).putLong("last", last).putInt("mask", mask).apply()
                state = StepDay(count, Integer.bitCount(mask))
            }
        }
        val registered = sensor != null && runCatching { manager!!.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL) }.getOrDefault(false)
        onDispose { if (registered) manager?.unregisterListener(listener) }
    }
    return state
}

// ------------------------------------------------------------------ assembling the live values

private fun nextAlarmText(context: Context, is24: Boolean): String? {
    val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
    val at = runCatching { am.nextAlarmClock?.triggerTime }.getOrNull() ?: return null
    return clockText(at, is24)
}

internal fun clockText(millis: Long, is24: Boolean): String =
    SimpleDateFormat(if (is24) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(millis))

/**
 * The live values of the widgets in the slots. [kinds] = the widgets that are on the lock screen; only the data they need
 * is read (step sensor, calendar, weather), so a plain lock screen costs nothing.
 */
@Composable
internal fun rememberLockLive(kinds: Set<String>): LockLive {
    val context = LocalContext.current
    val battery = rememberBattery(context)
    val name = remember(context) { deviceTypeName(context) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000L - now % 60_000L + 50L)
        }
    }
    val is24 = DateFormat.is24HourFormat(context)
    val needsWeather = kinds.any { it in setOf("tmp", "aqi", "pre", "uv", "wea", "sun") }
    val repo = remember(context) { WeatherRepository.get(context) }
    val weather by repo.state.collectAsState()
    val extras by LockExtrasRepo.state.collectAsState()
    LaunchedEffect(needsWeather) {
        if (!needsWeather) return@LaunchedEffect
        while (true) {
            runCatching {
                if (repo.state.value.place == null) {
                    if (repo.hasLocationPermission()) repo.setPlace(WeatherPlace("", Double.NaN, Double.NaN, current = true))
                } else repo.refreshIfStale()
                val place = repo.state.value.place
                if (place != null && !place.latitude.isNaN()) LockExtrasRepo.refresh(place.latitude, place.longitude)
            }
            delay(10 * 60_000L)
        }
    }
    var events by remember { mutableStateOf(emptyList<CalendarEvent>()) }
    val calendarAllowed = CalendarEvents.hasPermission(context)
    LaunchedEffect(now / 60_000L, kinds.contains("cal")) {
        if (kinds.contains("cal")) events = CalendarEvents.upcoming(context, 3, 2)
    }
    val steps = rememberStepsToday(kinds.contains("act"))

    val place = weather.place
    val forecast = weather.forecast?.atNow(now)
    val zone = ZoneId.systemDefault()
    val sun = if (place != null && !place.latitude.isNaN()) {
        runCatching {
            val today = SolarCalc.day(LocalDate.now(zone), place.latitude, place.longitude, zone)
            val rise = today.sunrise
            val set = today.sunset
            when {
                rise != null && now < rise -> clockText(rise, is24) to true
                set != null && now < set -> clockText(set, is24) to false
                else -> SolarCalc.day(LocalDate.now(zone).plusDays(1), place.latitude, place.longitude, zone).sunrise?.let { clockText(it, is24) to true }
            }
        }.getOrNull()
    } else null
    val event = events.firstOrNull()?.let { e ->
        val today = Instant.ofEpochMilli(e.begin).atZone(zone).toLocalDate() == LocalDate.now(zone) || e.begin <= now
        EventLine(
            start = if (e.allDay) "All day" else clockText(e.begin, is24),
            range = if (e.allDay) "All day" else clockText(e.begin, is24) + "-" + clockText(e.end, is24),
            title = e.title.ifBlank { "Event" },
            today = today,
        )
    }
    val day = SimpleDateFormat("EEE d", Locale.getDefault()).format(Date(now))
    return LockLive(
        level = battery.first, charging = battery.second,
        timeText = clockText(now, is24), dayText = day, alarmText = nextAlarmText(context, is24), deviceName = name,
        nowMillis = now, is24 = is24,
        tempC = forecast?.temperature, minC = forecast?.todayMin, maxC = forecast?.todayMax,
        fahrenheit = weather.fahrenheit, condition = forecast?.condition,
        aqi = extras?.aqi, precip = extras?.precip, uv = extras?.uv,
        sunText = sun?.first, sunIsRise = sun?.second ?: true,
        calendarAllowed = calendarAllowed, event = event,
        steps = steps?.steps, standHours = steps?.standHours ?: 0,
    )
}
