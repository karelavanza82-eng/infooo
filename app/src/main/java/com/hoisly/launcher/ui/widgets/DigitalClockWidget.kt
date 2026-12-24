package com.hoisly.launcher.ui.widgets

import com.hoisly.launcher.ui.theme.rememberIosFling
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R
import com.hoisly.launcher.data.WidgetEntry
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.min

/*
 * "Digital Clock": the iOS 27 clock widget (KWGT preset by artfree), rebuilt natively.
 *   - 60 ticks round the card that point at the centre and fade as a seconds sweep,
 *   - huge, tall, condensed digits (the preset's own font, SF Pro Compressed Soft) with round colon dots,
 *   - nothing else: the city code only shows when a city other than the phone's own is picked.
 * Square (Small) and wide (Medium): the ring and the digits stretch to the card. The card itself (Dark, Light, Forest,
 * Glass ...) is the normal widget background and the ink follows [LocalWidgetForeground].
 * The WHOLE widget is one tap target (tap = open the clock); long-press picks the city.
 */

private val TimeFont = FontFamily(Font(R.font.sfpro_compressed_soft, FontWeight.Bold))
private val LabelFont = FontFamily(Font(R.font.sfui_text_bold, FontWeight.Bold))

/** A city the widget can show: label in the picker, 3 letter code on the card, time zone. */
private class ClockCity(val name: String, val code: String, val zone: String)

private val Cities = listOf(
    ClockCity("Hamilton", "HAM", "Atlantic/Bermuda"),
    ClockCity("Jakarta", "JKT", "Asia/Jakarta"),
    ClockCity("London", "LON", "Europe/London"),
    ClockCity("Paris", "PAR", "Europe/Paris"),
    ClockCity("New York", "NYC", "America/New_York"),
    ClockCity("Los Angeles", "LAX", "America/Los_Angeles"),
    ClockCity("Tokyo", "TYO", "Asia/Tokyo"),
    ClockCity("Singapore", "SIN", "Asia/Singapore"),
    ClockCity("Dubai", "DXB", "Asia/Dubai"),
    ClockCity("Riyadh", "RUH", "Asia/Riyadh"),
    ClockCity("Sydney", "SYD", "Australia/Sydney"),
)

/** Zone stored for "the phone's own time zone". */
private const val LOCAL = ""

@Composable
internal fun DigitalClockWidget(entry: WidgetEntry) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("digital_clock_widget", 0) }
    var zoneId by remember(entry.id) { mutableStateOf(prefs.getString("${entry.id}_zone", LOCAL).orEmpty()) }
    var pickerOpen by remember(entry.id) { mutableStateOf(false) }
    val now = rememberNow(50)
    val measurer = rememberTextMeasurer()
    val ink = LocalWidgetForeground.current
    val is24 = remember { DateFormat.is24HourFormat(context) }

    Spacer(
        Modifier
            .fillMaxSize()
            // Watches only: a tap on the digits or the ring still reaches the home screen and opens the clock.
            .drawWithCache {
                val ticks = buildTicks()
                onDrawBehind {
                    // The time is read while drawing only: the sweep redraws without recomposing.
                    val zone = zoneId.takeIf { it.isNotEmpty() }?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
                    val millis = now.value
                    val time = ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis), zone)
                    drawTickRing(ticks, ink, (millis % 60_000L) / 1000f)
                    drawClock(measurer, ink, if (zoneId.isEmpty()) null else cityCode(zone), clockText(time, is24))
                }
            },
    )

    if (WidgetColors.cityRequest == entry.id) {
        WidgetColors.cityRequest = null
        pickerOpen = true
    }

    if (pickerOpen) {
        com.hoisly.launcher.ui.glass.GlassAlertDialog(
            onDismissRequest = { pickerOpen = false },
            title = { Text(stringResource(R.string.digital_clock_choose_city)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState(), flingBehavior = rememberIosFling()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val choose = { id: String ->
                        zoneId = id
                        prefs.edit().putString("${entry.id}_zone", id).apply()
                        pickerOpen = false
                    }
                    Text(
                        stringResource(R.string.digital_clock_local),
                        Modifier.fillMaxWidth().clickable { choose(LOCAL) }.padding(vertical = 10.dp),
                    )
                    Cities.forEach { city ->
                        Text(
                            "${city.name} (${city.code})",
                            Modifier.fillMaxWidth().clickable { choose(city.zone) }.padding(vertical = 10.dp),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pickerOpen = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/** 3 letter city code: the known one for the zone, else the first letters of the zone's city. */
private fun cityCode(zone: ZoneId): String =
    Cities.firstOrNull { it.zone == zone.id }?.code
        ?: zone.id.substringAfterLast('/').replace('_', ' ').filter { it.isLetter() }.take(3).uppercase().ifEmpty { "---" }

/** "4:13" in 12 hour time (no leading zero, no AM/PM, as in the reference), "16:13" in 24 hour time. */
private fun clockText(time: ZonedDateTime, is24: Boolean): String {
    val minute = time.minute.toString().padStart(2, '0')
    return if (is24) "${time.hour.toString().padStart(2, '0')}:$minute" else "${(time.hour % 12).let { if (it == 0) 12 else it }}:$minute"
}

/** Hours (and minutes, for half-hour zones) the shown time differs from the phone's own time: "-1", "+7", "+5:30", "0". */
private fun offsetText(nowMillis: Long, zone: ZoneId): String {
    val instant = Instant.ofEpochMilli(nowMillis)
    val minutes = (zone.rules.getOffset(instant).totalSeconds - ZoneId.systemDefault().rules.getOffset(instant).totalSeconds) / 60
    if (minutes == 0) return "0"
    val sign = if (minutes > 0) "+" else "-"
    val hours = abs(minutes) / 60
    val rest = abs(minutes) % 60
    return if (rest == 0) "$sign$hours" else "$sign$hours:${rest.toString().padStart(2, '0')}"
}

// region Drawing

/** Geometry measured on the reference widget, as shares of the card's short side. */
private const val TICKS = 60
/* The tick centres sit on a rounded square 0.43 of the side away from the middle, with a small corner. */
private const val RING_INSET = 0.070f
private const val RING_CORNER = 0.055f
/** Line length without its round caps: with them a tick is 0.048 of the side. */
private const val TICK_LENGTH = 0.031f
private const val TICK_WIDTH = 0.017f
private const val TICK_MIN_ALPHA = 0.04f
private const val DIGIT_HEIGHT = 0.357f
private const val LABEL_ALPHA = 0.40f

/* sfpro_compressed_soft: the digits are 0.975 em tall and their middle sits 0.229 em above the baseline. */
private const val DIGIT_EM = 0.975f
private const val DIGIT_MIDDLE_EM = 0.229f

private class Tick(val outer: Offset, val inner: Offset)

/** 60 ticks, one every 6 degrees from 12 o'clock, each pointing at the centre. Solved exactly, no path sampling. */
private fun CacheDrawScope.buildTicks(): List<Tick> {
    val side = min(size.width, size.height)
    val halfW = size.width / 2f - side * RING_INSET
    val halfH = size.height / 2f - side * RING_INSET
    val corner = side * RING_CORNER
    val middle = Offset(size.width / 2f, size.height / 2f)
    return List(TICKS) { i ->
        val angle = 2.0 * PI * i / TICKS
        // Angles are taken in "square" space, so a wide card gets the same ring, stretched.
        val raw = Offset((sin(angle) * size.width).toFloat(), (-cos(angle) * size.height).toFloat())
        val direction = raw / raw.getDistance()
        val x = abs(direction.x)
        val y = abs(direction.y)
        var t = min(halfW / x.coerceAtLeast(0.0001f), halfH / y.coerceAtLeast(0.0001f))
        val cornerX = halfW - corner
        val cornerY = halfH - corner
        if (t * x > cornerX && t * y > cornerY) {
            // The ray ends on the corner's arc.
            val along = x * cornerX + y * cornerY
            val discriminant = along * along - (cornerX * cornerX + cornerY * cornerY - corner * corner)
            t = along + sqrt(discriminant.coerceAtLeast(0f))
        }
        val half = side * TICK_LENGTH / 2f
        Tick(middle + direction * (t + half), middle + direction * (t - half))
    }
}

/**
 * The seconds sweep of the reference: the tick the second hand just passed is solid and the ones behind it fade out
 * over one minute. The next tick fades in during the last second before it is reached, so nothing jumps.
 */
private fun DrawScope.drawTickRing(ticks: List<Tick>, ink: Color, second: Float) {
    val stroke = min(size.width, size.height) * TICK_WIDTH
    ticks.forEachIndexed { i, tick ->
        val age = (second - i + TICKS) % TICKS
        val alpha = if (age > TICKS - 1) {
            TICK_MIN_ALPHA + (1f - TICK_MIN_ALPHA) * (age - (TICKS - 1))
        } else {
            1f - (1f - TICK_MIN_ALPHA) * (age / (TICKS - 1))
        }
        drawLine(ink.copy(alpha = ink.alpha * alpha), tick.outer, tick.inner, strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawClock(measurer: TextMeasurer, ink: Color, code: String?, time: String) {
    val h = size.height
    val w = size.width
    var digitHeight = h * if (w > h * 1.4f) 0.44f else DIGIT_HEIGHT
    fun measure() = measurer.measure(time, TextStyle(fontFamily = TimeFont, fontWeight = FontWeight.Bold, fontSize = (digitHeight / DIGIT_EM).toSp(), color = com.hoisly.launcher.ui.icon.LabelColor.apply(ink)))
    var layout = measure()
    val maxWidth = w * 0.68f
    if (layout.size.width > maxWidth) {
        digitHeight *= maxWidth / layout.size.width
        layout = measure()
    }
    val baseline = h * 0.5f + DIGIT_MIDDLE_EM * digitHeight / DIGIT_EM
    drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, baseline - layout.firstBaseline))
    if (code != null) {
        val label = measurer.measure(code, TextStyle(fontFamily = LabelFont, fontWeight = FontWeight.Bold, fontSize = (h * 0.074f).toSp(), letterSpacing = (h * 0.006f).toSp(), color = com.hoisly.launcher.ui.icon.LabelColor.apply(ink.copy(alpha = LABEL_ALPHA))))
        drawText(label, topLeft = Offset(center.x - label.size.width / 2f, h * 0.5f - digitHeight / 2f - label.size.height * 1.25f))
    }
}

// endregion
