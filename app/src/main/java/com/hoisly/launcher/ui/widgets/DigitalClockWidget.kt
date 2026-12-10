package com.hoisly.launcher.ui.widgets

import android.graphics.Typeface
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Small "Digital Clock" widget, drawn like the iOS Clock widget it copies (reference photo):
 *   - a square card with a ring of 60 short ticks running along its rounded edge,
 *   - the city code, small and grey, above the middle,
 *   - the time in big, tall, condensed bold digits (no leading zero, no AM/PM),
 *   - the hour difference to the phone's own time, small and grey, below it.
 * The card itself (Light, Dark, Frosted, Liquid Glass ...) is the normal widget background, so every
 * appearance of the widget gallery works; the ink follows [LocalWidgetForeground].
 * Long-press picks the city; the default is the phone's own time zone.
 */

/** The tall digits. Condensed bold of the system; swap this one line for an SF Condensed font file to match exactly. */
private val TimeFont = FontFamily(Typeface.create("sans-serif-condensed", Typeface.BOLD))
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
            .pointerInput(entry.id) { detectTapGestures(onLongPress = { pickerOpen = true }) },
    ) {
        val zone = zoneId.takeIf { it.isNotEmpty() }?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
        val time = ZonedDateTime.ofInstant(Instant.ofEpochMilli(now.value), zone)
        drawTickRing(ink)
        drawLabels(
            measurer = measurer,
            ink = ink,
            code = cityCode(zone),
            time = clockText(time, is24),
            offset = offsetText(now.value, zone),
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

// region Drawing, laid out on the 170 dp design square

private const val TICK_COUNT = 60
/** Distance of the tick ring's outer end from the card edge, tick length and thickness, as shares of the card side. */
private const val RING_INSET = 0.050f
private const val TICK_LENGTH = 0.040f
private const val TICK_WIDTH = 0.0135f
/** Corner radius of the ring, as a share of the card side. */
private const val RING_CORNER = 0.19f
private const val TICK_ALPHA = 0.62f

/** Vertical centres (share of the card height) of the city code, the digits and the hour difference. */
private const val CODE_CENTER = 0.205f
private const val TIME_CENTER = 0.485f
private const val OFFSET_CENTER = 0.805f
/** Height of the digits as a share of the card height; their width is squeezed to fit. */
private const val DIGIT_HEIGHT = 0.375f
private const val DIGIT_ASPECT_MAX_WIDTH = 0.62f
private const val DIGIT_ASPECT_MAX_WIDTH_LONG = 0.74f
private const val DIGIT_CAP = 0.711f
private const val LABEL_ALPHA = 0.34f

private fun DrawScope.drawTickRing(ink: Color) {
    val side = min(size.width, size.height)
    val half = side * (0.5f - RING_INSET)
    val radius = side * RING_CORNER
    val length = side * TICK_LENGTH
    val stroke = side * TICK_WIDTH
    val color = ink.copy(alpha = TICK_ALPHA)
    val ring = RoundedRing(half, radius)
    for (i in 0 until TICK_COUNT) {
        val p = ring.at(ring.perimeter * i / TICK_COUNT)
        val outer = Offset(center.x + p.x, center.y + p.y)
        val inner = Offset(outer.x - p.nx * length, outer.y - p.ny * length)
        drawLine(color, outer, inner, strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawLabels(measurer: TextMeasurer, ink: Color, code: String, time: String, offset: String) {
    val h = size.height
    val w = size.width
    val labelStyle = TextStyle(
        fontFamily = LabelFont,
        fontWeight = FontWeight.Bold,
        fontSize = (h * 0.074f).toSp(),
        letterSpacing = (h * 0.006f).toSp(),
        color = ink.copy(alpha = LABEL_ALPHA),
    )
    fun centered(text: String, centerY: Float) {
        val layout = measurer.measure(text, labelStyle)
        drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, h * centerY - layout.size.height / 2f))
    }
    centered(code, CODE_CENTER)
    centered(offset, OFFSET_CENTER)

    // The digits: height fixed, width squeezed so a 4 or 5 character time always fits like in the reference.
    val digitHeight = h * DIGIT_HEIGHT
    val timeStyle = TextStyle(
        fontFamily = TimeFont,
        fontWeight = FontWeight.Bold,
        fontSize = (digitHeight / DIGIT_CAP).toSp(),
        color = ink,
    )
    val layout = measurer.measure(time, timeStyle)
    val maxWidth = w * if (time.length >= 5) DIGIT_ASPECT_MAX_WIDTH_LONG else DIGIT_ASPECT_MAX_WIDTH
    val squeeze = min(1f, maxWidth / max(1f, layout.size.width.toFloat()))
    // Condensed digits are narrower than the font's plain ones; squeeze a bit more so they stay tall and slim.
    val scaleX = min(squeeze, SLIM_DIGITS)
    val baseline = h * TIME_CENTER + digitHeight / 2f
    val top = baseline - layout.firstBaseline
    withTransform({ scale(scaleX, 1f, pivot = Offset(center.x, top)) }) {
        drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, top))
    }
}

/** Horizontal squeeze of the digits at most, relative to the condensed font's own width. */
private const val SLIM_DIGITS = 0.82f

/**
 * A rounded square of half side [half] centred on the origin, walked clockwise from the middle of the top edge.
 * [at] gives the point at a distance along it and the outward unit normal there.
 */
private class RoundedRing(private val half: Float, private val radius: Float) {
    class Point(val x: Float, val y: Float, val nx: Float, val ny: Float)

    private val straight = half - radius
    private val arc = (PI.toFloat() / 2f) * radius

    /** Clockwise pieces from the top middle: half top, arc, right, arc, bottom, arc, left, arc, half top. */
    private val lengths = floatArrayOf(straight, arc, 2 * straight, arc, 2 * straight, arc, 2 * straight, arc, straight)
    val perimeter: Float = lengths.sum()

    fun at(distance: Float): Point {
        var d = distance
        for (piece in lengths.indices) {
            if (d <= lengths[piece] || piece == lengths.lastIndex) return pointOn(piece, d.coerceIn(0f, lengths[piece]))
            d -= lengths[piece]
        }
        return Point(0f, -half, 0f, -1f)
    }

    private fun pointOn(piece: Int, d: Float): Point = when (piece) {
        0 -> Point(d, -half, 0f, -1f)
        1 -> corner(straight, -straight, -90f, d)
        2 -> Point(half, -straight + d, 1f, 0f)
        3 -> corner(straight, straight, 0f, d)
        4 -> Point(straight - d, half, 0f, 1f)
        5 -> corner(-straight, straight, 90f, d)
        6 -> Point(-half, straight - d, -1f, 0f)
        7 -> corner(-straight, -straight, 180f, d)
        else -> Point(-straight + d, -half, 0f, -1f)
    }

    /** A point [d] along the quarter circle round ([cx], [cy]) that starts at [startDegrees] (0 = pointing right, clockwise). */
    private fun corner(cx: Float, cy: Float, startDegrees: Float, d: Float): Point {
        val a = Math.toRadians((startDegrees + d / radius * 180f / PI.toFloat()).toDouble())
        val nx = cos(a).toFloat()
        val ny = sin(a).toFloat()
        return Point(cx + nx * radius, cy + ny * radius, nx, ny)
    }
}

// endregion
