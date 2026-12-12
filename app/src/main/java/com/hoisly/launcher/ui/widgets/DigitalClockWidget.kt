package com.hoisly.launcher.ui.widgets

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.PathMeasure
import com.hoisly.launcher.ui.shape.ContinuousRoundedShape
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
import kotlin.math.roundToInt
import kotlin.math.max
import kotlin.math.min

/*
 * "Digital Clock": the iOS 27 clock widget (KWGT preset by artfree), rebuilt natively.
 *   - a ring of short ticks that follows the rounded edge of the card,
 *   - huge, tall, condensed digits (the preset's own font, SF Pro Compressed Soft) with round colon dots,
 *   - nothing else: the city code only shows when a city other than the phone's own is picked.
 * Square (Small) and wide (Medium): the ring and the digits stretch to the card. The card itself (Dark, Light, Forest,
 * Glass ...) is the normal widget background and the ink follows [LocalWidgetForeground].
 * The WHOLE widget is one tap target (tap = open the clock); long-press picks the city.
 */

private val TimeFont = FontFamily(Font(R.font.sfpro_compressed_soft, FontWeight.Bold))
private val LabelFont = FontFamily(Font(R.font.ios_sf_bold, FontWeight.Bold))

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
    val now = rememberNow(15_000)
    val measurer = rememberTextMeasurer()
    val ink = LocalWidgetForeground.current
    val is24 = remember { DateFormat.is24HourFormat(context) }

    Canvas(
        Modifier
            .fillMaxSize()
            // Watches only: a tap on the digits or the ring still reaches the home screen and opens the clock.
            .passiveLongPress(entry.id, entry.id) { pickerOpen = true },
    ) {
        val zone = zoneId.takeIf { it.isNotEmpty() }?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
        val time = ZonedDateTime.ofInstant(Instant.ofEpochMilli(now.value), zone)
        drawTickRing(ink)
        drawClock(
            measurer = measurer,
            ink = ink,
            code = if (zoneId.isEmpty()) null else cityCode(zone),
            time = clockText(time, is24),
        )
    }

    if (pickerOpen) {
        AlertDialog(
            onDismissRequest = { pickerOpen = false },
            title = { Text(stringResource(R.string.digital_clock_choose_city)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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

/** Tick spacing along the edge, as a share of the card's short side (60 ticks round a square card). */
private const val TICK_SPACING = 0.0672f
private const val RING_INSET = 0.050f
private const val TICK_LENGTH = 0.046f
private const val TICK_WIDTH = 0.0165f
private const val TICK_ALPHA = 0.60f
private const val DIGIT_CAP = 0.711f
private const val LABEL_ALPHA = 0.40f

private fun DrawScope.drawTickRing(ink: Color) {
    val side = min(size.width, size.height)
    val inset = side * RING_INSET
    val length = side * TICK_LENGTH
    val stroke = side * TICK_WIDTH
    // The same continuous curve as the card, moved inwards: the ticks stay parallel to the edge, corners included.
    val shape = ContinuousRoundedShape((WidgetRadius.toPx() - inset).coerceAtLeast(0f).toDp())
    val outline = shape.createOutline(Size(size.width - 2 * inset, size.height - 2 * inset), layoutDirection, this) as Outline.Generic
    val measure = PathMeasure().apply { setPath(outline.path, false) }
    val total = measure.length
    if (total <= 0f) return
    // Start at the top middle and use a multiple of 4, so all four sides mirror each other.
    val top = Offset(size.width / 2f - inset, 0f)
    var start = 0f
    var best = Float.MAX_VALUE
    for (k in 0 until 1440) {
        val d = total * k / 1440f
        val distance = (measure.getPosition(d) - top).getDistanceSquared()
        if (distance < best) { best = distance; start = d }
    }
    val count = max(6, (total / (side * TICK_SPACING) / 4f).roundToInt()) * 4
    for (i in 0 until count) {
        val d = (start + total * i / count) % total
        val outer = measure.getPosition(d) + Offset(inset, inset)
        val tangent = measure.getTangent(d)
        var normal = Offset(-tangent.y, tangent.x) / tangent.getDistance().coerceAtLeast(0.0001f)
        val toCenter = center - outer
        if (normal.x * toCenter.x + normal.y * toCenter.y < 0f) normal = -normal
        val fade = 0.72f + 0.28f * ((outer.y / size.height).coerceIn(0f, 1f))
        drawLine(ink.copy(alpha = TICK_ALPHA * fade), outer, outer + normal * length, strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawClock(measurer: TextMeasurer, ink: Color, code: String?, time: String) {
    val h = size.height
    val w = size.width
    // Digit height: tall in the square card, a little taller still in the wide one; shrunk only if the width runs out.
    var digitHeight = h * if (w > h * 1.4f) 0.56f else 0.46f
    var layout = measurer.measure(time, TextStyle(fontFamily = TimeFont, fontWeight = FontWeight.Bold, fontSize = (digitHeight / DIGIT_CAP).toSp(), color = ink))
    val maxWidth = w * 0.80f
    if (layout.size.width > maxWidth) {
        digitHeight *= maxWidth / layout.size.width
        layout = measurer.measure(time, TextStyle(fontFamily = TimeFont, fontWeight = FontWeight.Bold, fontSize = (digitHeight / DIGIT_CAP).toSp(), color = ink))
    }
    val baseline = h * 0.5f + digitHeight / 2f
    drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, baseline - layout.firstBaseline))
    if (code != null) {
        val label = measurer.measure(code, TextStyle(fontFamily = LabelFont, fontWeight = FontWeight.Bold, fontSize = (h * 0.074f).toSp(), letterSpacing = (h * 0.006f).toSp(), color = ink.copy(alpha = LABEL_ALPHA)))
        drawText(label, topLeft = Offset(center.x - label.size.width / 2f, h * 0.5f - digitHeight / 2f - label.size.height * 1.25f))
    }
}

// endregion
