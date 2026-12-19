package com.hoisly.launcher.lockscreen

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.cos
import kotlin.math.sin

/*
 * Hoisly 1 lock screen: 4 widget slots under the notifications + a PREVIEW-ONLY gallery of the stock widgets.
 * Nothing can be added to the lock screen yet: tapping a slot only opens the gallery so the slots can be tested.
 *
 * Sizes: a round widget takes 1 slot, a text widget takes 2 slots. 4 round = 4 widgets; text + round can only make 3 widgets.
 */

// ------------------------------------------------------------------ the 4 slots

/**
 * The row of 4 slots (thick outline + thick plus when empty). A round widget takes 1 slot, a text widget takes 2.
 * Tapping a slot (empty or filled) opens the gallery for that slot.
 */
@Composable
internal fun LockWidgetSlots(onSlot: (Int) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    remember(context) { LockWidgetSlotsPrefs.init(context) }
    val cells by LockWidgetSlotsPrefs.state.collectAsState()
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        var i = 0
        while (i < 4) {
            val index = i
            val item = Stock[cells[index]]
            if (item == null) {
                val shape = RoundedCornerShape(24.dp)
                Box(
                    Modifier.weight(1f).height(72.dp)
                        .clip(shape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(2.5.dp, Color.White.copy(alpha = 0.8f), shape)
                        .clickable { onSlot(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    val plus = Color.White.copy(alpha = 0.9f)
                    Box(Modifier.size(26.dp, 3.5.dp).clip(CircleShape).background(plus))
                    Box(Modifier.size(3.5.dp, 26.dp).clip(CircleShape).background(plus))
                }
                i += 1
            } else {
                Box(
                    Modifier.weight(item.width.toFloat()).height(72.dp).clip(RoundedCornerShape(24.dp)).clickable { onSlot(index) },
                    contentAlignment = if (item.width == 2) Alignment.CenterStart else Alignment.Center,
                ) { item.content() }
                i += item.width
            }
        }
    }
}

// ------------------------------------------------------------------ what is in the 4 slots (saved)

/**
 * The 4 cells: "" = empty, a widget id = start of a widget, "~" = the second cell of a 2-slot (text) widget.
 * 4 round widgets = 4 widgets; text + round widgets can only make 3 widgets (the text one takes 2 cells).
 */
internal object LockWidgetSlotsPrefs {
    private const val FILE = "hoisly1_widget_slots"
    private const val KEY = "cells"
    private val mutable = MutableStateFlow(List(4) { "" })
    val state: StateFlow<List<String>> = mutable
    @Volatile private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        loaded = true
        val raw = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        val parts = raw.split(",")
        mutable.value = if (parts.size == 4 && valid(parts)) parts else List(4) { "" }
    }

    private fun valid(c: List<String>): Boolean {
        var i = 0
        while (i < 4) {
            val v = c[i]
            if (v.isEmpty()) { i += 1; continue }
            val w = Stock[v]?.width ?: return false
            if (i + w > 4) return false
            if (w == 2 && c[i + 1] != "~") return false
            i += w
        }
        return true
    }

    fun update(context: Context, change: (List<String>) -> List<String>) {
        init(context)
        val next = change(mutable.value)
        mutable.value = next
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, next.joinToString(",")).apply()
    }
}

/** Empties the whole widget that sits on cell [idx] (both cells of a 2-slot widget). */
private fun clearWidgetAt(cells: MutableList<String>, idx: Int) {
    if (cells[idx].isEmpty()) return
    var start = idx
    while (start > 0 && cells[start] == "~") start -= 1
    val width = Stock[cells[start]]?.width ?: 1
    for (k in start until minOf(4, start + width)) cells[k] = ""
}

/** Puts widget [id] on slot [target]; a 2-slot widget on the last slot moves one left. Widgets in the way are replaced. */
internal fun placeWidget(cells: List<String>, target: Int, id: String): List<String> {
    val width = Stock[id]?.width ?: return cells
    val start = if (target + width > 4) 4 - width else target
    val out = cells.toMutableList()
    for (k in start until start + width) clearWidgetAt(out, k)
    out[start] = id
    if (width == 2) out[start + 1] = "~"
    return out
}

internal fun removeWidget(cells: List<String>, target: Int): List<String> {
    val out = cells.toMutableList()
    clearWidgetAt(out, target)
    return out
}

// ------------------------------------------------------------------ small helpers

/**
 * The ONE font of every stock widget: SF UI, SemiBold.
 * The project has no SF UI SemiBold file yet, so SF UI Text Bold is registered as SemiBold here. When a real
 * `sf_ui_semibold.ttf` is added to res/font, change only this line to R.font.sf_ui_semibold.
 */
private val StockFont = FontFamily(Font(R.font.ios_sf_bold, FontWeight.SemiBold))

/** Every text of the stock widgets goes through here: always SF UI SemiBold (the [bold] flag is kept only so callers need no change). */
@Composable
private fun T(text: String, size: Int = 12, bold: Boolean = false, alpha: Float = 1f, modifier: Modifier = Modifier) {
    Text(
        text, color = Color.White.copy(alpha = alpha), fontSize = size.sp, lineHeight = (size + 3).sp,
        fontFamily = StockFont, fontWeight = FontWeight.SemiBold, modifier = modifier,
    )
}

/**
 * Round widget (1 slot): a disc, an optional ring / gauge and the content in the middle.
 * [gauge] = open-bottom arc with a white dot at the current value (Temperature, Air Quality, Precipitation, UV, HomeKit).
 */
@Composable
private fun Round(
    progress: Float? = null,
    full: Boolean = false,
    disc: Boolean = true,
    dim: Boolean = false,
    gauge: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val a = if (dim) 0.55f else 1f
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            if (disc && !gauge) drawCircle(Color.White.copy(alpha = 0.14f))
            if (progress != null) {
                val sw = (if (gauge) 3.dp else 3.5.dp).toPx()
                val inset = sw / 2f + (if (gauge) 4.dp else 2.dp).toPx()
                val topLeft = Offset(inset, inset)
                val box = Size(size.width - inset * 2, size.height - inset * 2)
                val start = if (full) -90f else 135f
                val total = if (full) 360f else 270f
                val p = progress.coerceIn(0f, 1f)
                drawArc(Color.White.copy(alpha = (if (gauge) 0.35f else 0.3f) * a), start, total, false, topLeft, box, style = Stroke(sw, cap = StrokeCap.Round))
                if (p > 0f) drawArc(Color.White.copy(alpha = a), start, total * p, false, topLeft, box, style = Stroke(sw, cap = StrokeCap.Round))
                if (gauge) {
                    val angle = Math.toRadians((start + total * p).toDouble())
                    val r = box.width / 2f
                    val c = Offset(size.width / 2f + r * cos(angle).toFloat(), size.height / 2f + r * sin(angle).toFloat())
                    drawCircle(Color.White.copy(alpha = a), 3.6.dp.toPx(), c)
                }
            }
        }
        content()
    }
}

/** Three concentric rings (Activity). */
@Composable
private fun ActivityRound(p1: Float, p2: Float, p3: Float, dim: Boolean = false) {
    val a = if (dim) 0.55f else 1f
    Box(Modifier.size(64.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color.White.copy(alpha = 0.14f))
            val sw = 6.dp.toPx()
            listOf(p1, p2, p3).forEachIndexed { i, p ->
                val inset = sw / 2f + i * (sw + 0.8.dp.toPx()) + 1.5.dp.toPx()
                val topLeft = Offset(inset, inset)
                val box = Size(size.width - inset * 2, size.height - inset * 2)
                drawArc(Color.White.copy(alpha = 0.25f * a), -90f, 360f, false, topLeft, box, style = Stroke(sw))
                if (p > 0f) drawArc(Color.White.copy(alpha = a), -90f, 360f * p.coerceIn(0f, 1f), false, topLeft, box, style = Stroke(sw, cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
private fun RowOfThree(content: @Composable () -> Unit) {
    Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { content() }
}

@Composable
private fun TextRow(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        verticalAlignment = Alignment.Top,
    ) { content() }
}

@Composable
private fun Section(title: String, note: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        T(title, 15, bold = true, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
        if (note != null) T(note, 11, alpha = 0.5f, modifier = Modifier.padding(bottom = 6.dp))
        content()
    }
}

@Composable
private fun Ico(icon: ImageVector, size: Dp = 18.dp, alpha: Float = 1f) {
    Icon(icon, null, tint = Color.White.copy(alpha = alpha), modifier = Modifier.size(size))
}

/** Value + small label in a round widget. */
@Composable
private fun Value(big: String, small: String? = null, dim: Boolean = false) {
    val a = if (dim) 0.55f else 1f
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        T(big, 19, bold = true, alpha = a)
        if (small != null) T(small, 9, alpha = 0.8f * a)
    }
}

// ------------------------------------------------------------------ the text widgets (2 slots wide)

@Composable
private fun TextActivity(kcal: String, min: String, hrs: String) {
    Column(Modifier.width(130.dp)) {
        listOf("→" to ("KCAL" to kcal), "»" to ("MIN" to min), "↑" to ("HRS" to hrs)).forEach { (sym, pair) ->
            Row { T(sym, 12, bold = true, modifier = Modifier.width(16.dp)); T(pair.first, 12, bold = true, modifier = Modifier.width(44.dp)); T(pair.second, 12) }
        }
    }
}

/** Moon phase icon: 0 = new moon (outline), 1 = first quarter (right half filled), 2 = full moon (filled). */
@Composable
private fun MoonIcon(phase: Int) {
    Canvas(Modifier.size(14.dp)) {
        val sw = 1.6.dp.toPx()
        val r = (size.width - sw) / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        if (phase == 2) drawCircle(Color.White, r + sw / 2f, c)
        else {
            if (phase == 1) drawArc(Color.White, -90f, 180f, true, Offset(c.x - r, c.y - r), Size(r * 2, r * 2))
            drawCircle(Color.White, r, c, style = Stroke(sw))
        }
    }
}

@Composable
private fun TextBattery(percent: String, fraction: Float) {
    Column(Modifier.width(150.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Headphones, 14.dp); Spacer(Modifier.width(6.dp)); T(percent, 12, bold = true) }
        T("WH-1000XM5", 12, alpha = 0.9f)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f))) {
            if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).height(4.dp).clip(CircleShape).background(Color.White))
        }
    }
}

@Composable
private fun TextLines(vararg lines: Triple<String, Int, Float>, width: Dp = 150.dp) {
    Column(Modifier.width(width)) { lines.forEach { (t, size, alpha) -> T(t, size, bold = size > 14, alpha = alpha) } }
}

// ------------------------------------------------------------------ the stock (every widget has an id)

private class StockItem(val width: Int, val content: @Composable () -> Unit)

@Composable
private fun CenterCol(content: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
}

@Composable
private fun MoonText(phase: Int, name: String) {
    Column(Modifier.width(150.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { MoonIcon(phase); Spacer(Modifier.width(6.dp)); T(name, 12) }
        T("Moonrise 14:38", 12)
        T("17HRS 33MIN", 11, alpha = 0.55f)
    }
}

@Composable
private fun IconLines(icon: ImageVector, title: String, big: String, small: String? = null, dim: Boolean = false, bigSize: Int = 20) {
    val a = if (dim) 0.6f else 1f
    Column(Modifier.width(150.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Ico(icon, 12.dp, a); Spacer(Modifier.width(4.dp)); T(title, 12) }
        T(big, bigSize, alpha = a)
        if (small != null) T(small, 11, alpha = 0.6f)
    }
}

private val Stock: Map<String, StockItem> = mapOf(
    // Activity
    "act_r0" to StockItem(1) { ActivityRound(0f, 0f, 0f, dim = true) },
    "act_r1" to StockItem(1) { ActivityRound(0.6f, 0.5f, 0.75f) },
    "act_r2" to StockItem(1) { ActivityRound(1f, 1f, 1f) },
    "act_t0" to StockItem(2) { TextActivity("--/--", "--/--", "--/--") },
    "act_t1" to StockItem(2) { TextActivity("300/350", "30/60", "6/8") },
    "act_t2" to StockItem(2) { TextActivity("350/350", "60/60", "8/8") },
    // Battery
    "bat_r0" to StockItem(1) { Round(0f, full = true, dim = true) { Ico(Icons.Rounded.Watch, 24.dp, 0.6f) } },
    "bat_r1" to StockItem(1) { Round(0.5f, full = true) { Ico(Icons.Rounded.Watch, 24.dp) } },
    "bat_r2" to StockItem(1) { Round(1f, full = true) { Ico(Icons.Rounded.Watch, 24.dp); Box(Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 10.dp)) { Ico(Icons.Rounded.Bolt, 12.dp) } } },
    "bat_t0" to StockItem(2) { TextBattery("0 %", 0f) },
    "bat_t1" to StockItem(2) { TextBattery("50 %", 0.5f) },
    "bat_t2" to StockItem(2) { TextBattery("100 %", 1f) },
    // Temperature
    "tmp_0" to StockItem(1) { Round(0.05f, disc = false, gauge = true) { Value("15", "15 26") } },
    "tmp_1" to StockItem(1) { Round(0.6f, disc = false, gauge = true) { Value("23", "15 26") } },
    "tmp_2" to StockItem(1) { Round(1f, disc = false, gauge = true) { Value("26", "15 26") } },
    // Air quality
    "aqi_0" to StockItem(1) { Round(0f, disc = false, gauge = true, dim = true) { Value("--", "AQI", dim = true) } },
    "aqi_1" to StockItem(1) { Round(0.24f, disc = false, gauge = true) { Value("24", "AQI") } },
    "aqi_2" to StockItem(1) { Round(0.99f, disc = false, gauge = true) { Value("99", "AQI") } },
    // Precipitation
    "pre_0" to StockItem(1) { Round(0f, disc = false, gauge = true, dim = true) { CenterCol { T("0 %", 17, alpha = 0.6f); Ico(Icons.Rounded.Umbrella, 10.dp, 0.6f) } } },
    "pre_1" to StockItem(1) { Round(0.25f, disc = false, gauge = true) { CenterCol { T("25 %", 17); Ico(Icons.Rounded.Umbrella, 10.dp) } } },
    "pre_2" to StockItem(1) { Round(0.99f, disc = false, gauge = true) { CenterCol { T("99 %", 17); Ico(Icons.Rounded.Umbrella, 10.dp) } } },
    // Digital clock
    "clk_r" to StockItem(1) { Round { Value("9:38", "CUP") } },
    "clk_t" to StockItem(2) { TextLines(Triple("Cupertino -9 HRS", 12, 1f), Triple("9:38", 28, 1f)) },
    // Calendar
    "cal_r0" to StockItem(1) { Round { CenterCol { Ico(Icons.Rounded.CalendarToday, 12.dp); T("None", 13) } } },
    "cal_r1" to StockItem(1) { Round { CenterCol { Ico(Icons.Rounded.CalendarToday, 12.dp); T("10:30", 13) } } },
    "cal_t0" to StockItem(2) { TextLines(Triple("Tue 20.9.", 12, 1f), Triple("No events today", 12, 1f), Triple("Your day is clear", 12, 0.55f)) },
    "cal_t1" to StockItem(2) {
        Row {
            Box(Modifier.width(2.dp).height(46.dp).background(Color.White))
            Spacer(Modifier.width(8.dp))
            TextLines(Triple("11:00-12:00", 12, 1f), Triple("Design Review", 12, 1f), Triple("UX Lab", 12, 0.55f))
        }
    },
    // Weather condition
    "wea_t" to StockItem(2) {
        Column(Modifier.width(160.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Cloud, 16.dp); Spacer(Modifier.width(4.dp)); T("22°", 13) }
            T("Partly Cloudy", 13)
            T("H:31° L:18°", 12, alpha = 0.55f)
        }
    },
    // UV index
    "uv_0" to StockItem(1) { Round(0f, disc = false, gauge = true, dim = true) { CenterCol { T("0", 19, alpha = 0.6f); Ico(Icons.Rounded.WbSunny, 10.dp, 0.6f) } } },
    "uv_1" to StockItem(1) { Round(0.55f, disc = false, gauge = true) { CenterCol { T("6", 19); Ico(Icons.Rounded.WbSunny, 10.dp) } } },
    "uv_2" to StockItem(1) { Round(1f, disc = false, gauge = true) { CenterCol { T("10", 19); Ico(Icons.Rounded.WbSunny, 10.dp) } } },
    // Sunrise / sunset
    "sun_0" to StockItem(1) { Round { CenterCol { Ico(Icons.Rounded.WbTwilight, 14.dp); T("6:32", 13) } } },
    "sun_1" to StockItem(1) { Round { CenterCol { Ico(Icons.Rounded.WbTwilight, 14.dp); T("19:32", 13) } } },
    // Moon
    "moon_0" to StockItem(2) { MoonText(0, "New Moon") },
    "moon_1" to StockItem(2) { MoonText(1, "First Quarter") },
    "moon_2" to StockItem(2) { MoonText(2, "Full Moon") },
    // Next alarm
    "alm_r0" to StockItem(1) { Round(dim = true) { CenterCol { Ico(Icons.Rounded.Alarm, 14.dp, 0.6f); T("OFF", 13, alpha = 0.6f) } } },
    "alm_r1" to StockItem(1) { Round { CenterCol { Ico(Icons.Rounded.Alarm, 14.dp); T("6:00", 13) } } },
    "alm_t0" to StockItem(2) { Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Alarm, 14.dp); Spacer(Modifier.width(6.dp)); T("Alarms off", 13) } },
    "alm_t1" to StockItem(2) { Column { Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Alarm, 14.dp); Spacer(Modifier.width(6.dp)); T("Alarm", 12) }; T("6:00", 28) } },
    // World clock
    "wld_t" to StockItem(2) {
        Column(Modifier.width(160.dp)) {
            listOf(Triple("CUP", "1:02", "-9"), Triple("TOK", "17:02", "+7"), Triple("SYD", "18:02", "+8")).forEach { (c, t, d) ->
                Row { T(c, 12, modifier = Modifier.width(44.dp)); T(t, 12, modifier = Modifier.width(58.dp)); T(d, 12) }
            }
        }
    },
    // HomeKit lights (own design, the photo has none)
    "hl_r0" to StockItem(1) { Round(dim = true) { CenterCol { Ico(Icons.Rounded.Lightbulb, 16.dp, 0.6f); T("OFF", 12, alpha = 0.6f) } } },
    "hl_r1" to StockItem(1) { Round(0.5f, full = true) { CenterCol { Ico(Icons.Rounded.Lightbulb, 14.dp); T("2", 15) } } },
    "hl_r2" to StockItem(1) { Round(1f, full = true) { CenterCol { Ico(Icons.Rounded.Lightbulb, 14.dp); T("ON", 12) } } },
    "hl_t0" to StockItem(2) { IconLines(Icons.Rounded.Lightbulb, "Lights", "All Off", dim = true) },
    "hl_t1" to StockItem(2) { IconLines(Icons.Rounded.Lightbulb, "Lights", "2 On", "of 5 lights") },
    "hl_t2" to StockItem(2) { IconLines(Icons.Rounded.Lightbulb, "Living Room", "On", "80 %") },
    // HomeKit
    "hk_r0" to StockItem(1) { Round(0f, disc = false, gauge = true, dim = true) { Ico(Icons.Rounded.Warning, 14.dp, 0.6f) } },
    "hk_r1" to StockItem(1) { Round(0.6f, disc = false, gauge = true) { CenterCol { T("22°", 17); Ico(Icons.Rounded.Home, 10.dp) } } },
    "hk_r2" to StockItem(1) { Round(1f, full = true, disc = false) { Ico(Icons.Rounded.LockOpen, 22.dp) } },
    "hk_r3" to StockItem(1) { Round(1f, full = true, disc = false) { Ico(Icons.Rounded.Lock, 22.dp) } },
    "hk_t0" to StockItem(2) {
        Column(Modifier.width(150.dp)) {
            T("Summary", 12, alpha = 0.8f)
            Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Lightbulb, 12.dp); Spacer(Modifier.width(4.dp)); T("Lights 2 On", 12) }
            Spacer(Modifier.height(6.dp))
            T("Climate", 12, alpha = 0.8f)
            Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Warning, 12.dp); Spacer(Modifier.width(4.dp)); T("No Sensors", 12) }
        }
    },
    "hk_t1" to StockItem(2) {
        Column(Modifier.width(150.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Lightbulb, 12.dp); Spacer(Modifier.width(4.dp)); T("Lights", 12) }
            T("None Responding", 13)
            Spacer(Modifier.height(6.dp))
            T("Climate", 12, alpha = 0.8f)
            T("22°", 20)
        }
    },
    "hk_t2" to StockItem(2) { IconLines(Icons.Rounded.Lightbulb, "Lights", "2 On", "2 No Response") },
    // Reminders
    "rem_t0" to StockItem(2) { TextLines(Triple("Personal", 12, 1f), Triple("No Reminders", 12, 0.55f)) },
    "rem_t1" to StockItem(2) {
        Column(Modifier.width(150.dp)) {
            listOf("Task 1", "Task 2", "Task 3").forEach { task ->
                Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.RadioButtonUnchecked, 11.dp); Spacer(Modifier.width(5.dp)); T(task, 12) }
            }
        }
    },
    "rem_t2" to StockItem(2) { TextLines(Triple("Personal", 12, 1f), Triple("All Reminders", 13, 0.7f), Triple("Completed", 13, 0.7f)) },
)

private class StockSectionDef(val title: String, val round: List<String>, val text: List<String>, val note: String? = null)

private val StockSections = listOf(
    StockSectionDef("Activity", listOf("act_r0", "act_r1", "act_r2"), listOf("act_t0", "act_t1", "act_t2")),
    StockSectionDef("Battery", listOf("bat_r0", "bat_r1", "bat_r2"), listOf("bat_t0", "bat_t1", "bat_t2")),
    StockSectionDef("Temperature", listOf("tmp_0", "tmp_1", "tmp_2"), emptyList()),
    StockSectionDef("Air Quality", listOf("aqi_0", "aqi_1", "aqi_2"), emptyList()),
    StockSectionDef("Precipitation", listOf("pre_0", "pre_1", "pre_2"), emptyList()),
    StockSectionDef("Digital Clock", listOf("clk_r"), listOf("clk_t")),
    StockSectionDef("Calendar", listOf("cal_r0", "cal_r1"), listOf("cal_t0", "cal_t1")),
    StockSectionDef("Weather Condition", emptyList(), listOf("wea_t")),
    StockSectionDef("UV Index", listOf("uv_0", "uv_1", "uv_2"), emptyList()),
    StockSectionDef("Sunrise / Sunset", listOf("sun_0", "sun_1"), emptyList()),
    StockSectionDef("Moon", emptyList(), listOf("moon_0", "moon_1", "moon_2")),
    StockSectionDef("Next Alarm", listOf("alm_r0", "alm_r1"), listOf("alm_t0", "alm_t1")),
    StockSectionDef("World Clock", emptyList(), listOf("wld_t")),
    StockSectionDef("HomeKit Lights", listOf("hl_r0", "hl_r1", "hl_r2"), listOf("hl_t0", "hl_t1", "hl_t2"), note = "Contoh buatan sendiri, tidak ada di foto asli."),
    StockSectionDef("HomeKit", listOf("hk_r0", "hk_r1", "hk_r2", "hk_r3"), listOf("hk_t0", "hk_t1", "hk_t2")),
    StockSectionDef("Reminders", emptyList(), listOf("rem_t0", "rem_t1", "rem_t2")),
)

// ------------------------------------------------------------------ the gallery

@Composable
private fun PickItem(id: String, onPick: (String) -> Unit) {
    val item = Stock[id] ?: return
    Box(Modifier.clip(RoundedCornerShape(16.dp)).clickable { onPick(id) }.padding(2.dp)) { item.content() }
}

/** The gallery that opens when slot [target] is tapped: tap a widget to put it on that slot. */
@Composable
internal fun LockWidgetStockSheet(target: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    remember(context) { LockWidgetSlotsPrefs.init(context) }
    val cells by LockWidgetSlotsPrefs.state.collectAsState()
    val filled = target in 0..3 && cells[target].isNotEmpty()
    val pick: (String) -> Unit = { id ->
        LockWidgetSlotsPrefs.update(context) { placeWidget(it, target.coerceIn(0, 3), id) }
        onClose()
    }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).pointerInput(Unit) { detectTapGestures { onClose() } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.pointerInput(Unit) { detectTapGestures { } }
                .fillMaxWidth().padding(6.dp)
                .clip(RoundedCornerShape(36.dp)).background(Color(0xF01C1C1E))
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                T("Widget", 22, modifier = Modifier.weight(1f))
                if (filled) {
                    T(
                        "Hapus", 14,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0x55FF453A)).clickable {
                            LockWidgetSlotsPrefs.update(context) { removeWidget(it, target) }
                            onClose()
                        }.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                T("Tutup", 14, modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).clickable { onClose() }.padding(horizontal = 16.dp, vertical = 8.dp))
            }
            T("Ketuk widget untuk dipasang di slot ${target + 1}. Bulat = 1 slot, teks = 2 slot (total 4 slot).", 11, alpha = 0.55f, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
                StockSections.forEach { sec ->
                    Section(sec.title, sec.note) {
                        if (sec.round.isNotEmpty()) RowOfThree { sec.round.forEach { PickItem(it, pick) } }
                        if (sec.text.isNotEmpty()) TextRow { sec.text.forEach { PickItem(it, pick) } }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
