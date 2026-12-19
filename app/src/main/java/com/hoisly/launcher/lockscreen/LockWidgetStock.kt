package com.hoisly.launcher.lockscreen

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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import kotlin.math.cos
import kotlin.math.sin

/*
 * Hoisly 1 lock screen: 4 widget slots under the notifications + a PREVIEW-ONLY gallery of the stock widgets.
 * Nothing can be added to the lock screen yet: tapping a slot only opens the gallery so the slots can be tested.
 *
 * Sizes: a round widget takes 1 slot, a text widget takes 2 slots. 4 round = 4 widgets; text + round can only make 3 widgets.
 */

// ------------------------------------------------------------------ the 4 slots

/** The row of 4 empty slots (thick outline + thick plus). Tapping one opens the stock gallery. */
@Composable
internal fun LockWidgetSlots(onSlot: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(4) { index ->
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
        }
    }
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

// ------------------------------------------------------------------ the gallery (preview only)

/** The stock gallery that opens when a slot is tapped. Preview only: nothing here can be put on the lock screen yet. */
@Composable
internal fun LockWidgetStockSheet(onClose: () -> Unit) {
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
                T("Widget", 22, bold = true, modifier = Modifier.weight(1f))
                T("Tutup", 14, bold = true, modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).clickable { onClose() }.padding(horizontal = 16.dp, vertical = 8.dp))
            }
            T("Pratinjau saja, belum bisa dipasang ke slot. Bulat = 1 slot, teks = 2 slot.", 11, alpha = 0.55f, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
                StockWidgets()
            }
        }
    }
}

@Composable
private fun StockWidgets() {
    Section("Activity") {
        RowOfThree { ActivityRound(0f, 0f, 0f, dim = true); ActivityRound(0.6f, 0.5f, 0.75f); ActivityRound(1f, 1f, 1f) }
        TextRow { TextActivity("--/--", "--/--", "--/--"); TextActivity("300/350", "30/60", "6/8"); TextActivity("350/350", "60/60", "8/8") }
    }
    Section("Battery") {
        RowOfThree {
            Round(0f, full = true, dim = true) { Ico(Icons.Rounded.Watch, 24.dp, 0.6f) }
            Round(0.5f, full = true) { Ico(Icons.Rounded.Watch, 24.dp) }
            Round(1f, full = true) { Ico(Icons.Rounded.Watch, 24.dp); Box(Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 10.dp)) { Ico(Icons.Rounded.Bolt, 12.dp) } }
        }
        TextRow { TextBattery("0 %", 0f); TextBattery("50 %", 0.5f); TextBattery("100 %", 1f) }
    }
    Section("Temperature") {
        RowOfThree {
            Round(0.05f, disc = false, gauge = true) { Value("15", "15 26") }
            Round(0.6f, disc = false, gauge = true) { Value("23", "15 26") }
            Round(1f, disc = false, gauge = true) { Value("26", "15 26") }
        }
    }
    Section("Air Quality") {
        RowOfThree {
            Round(0f, disc = false, gauge = true, dim = true) { Value("--", "AQI", dim = true) }
            Round(0.24f, disc = false, gauge = true) { Value("24", "AQI") }
            Round(0.99f, disc = false, gauge = true) { Value("99", "AQI") }
        }
    }
    Section("Precipitation") {
        RowOfThree {
            Round(0f, disc = false, gauge = true, dim = true) { Column(horizontalAlignment = Alignment.CenterHorizontally) { T("0 %", 17, bold = true, alpha = 0.6f); Ico(Icons.Rounded.Umbrella, 10.dp, 0.6f) } }
            Round(0.25f, disc = false, gauge = true) { Column(horizontalAlignment = Alignment.CenterHorizontally) { T("25 %", 17, bold = true); Ico(Icons.Rounded.Umbrella, 10.dp) } }
            Round(0.99f, disc = false, gauge = true) { Column(horizontalAlignment = Alignment.CenterHorizontally) { T("99 %", 17, bold = true); Ico(Icons.Rounded.Umbrella, 10.dp) } }
        }
    }
    Section("Digital Clock") {
        RowOfThree { Round { Value("9:38", "CUP") } }
        TextRow { TextLines(Triple("Cupertino -9 HRS", 12, 1f), Triple("9:38", 28, 1f)) }
    }
    Section("Calendar") {
        RowOfThree {
            Round { Column(horizontalAlignment = Alignment.CenterHorizontally) { Ico(Icons.Rounded.CalendarToday, 12.dp); T("None", 13, bold = true) } }
            Round { Column(horizontalAlignment = Alignment.CenterHorizontally) { Ico(Icons.Rounded.CalendarToday, 12.dp); T("10:30", 13, bold = true) } }
            Round { Column(horizontalAlignment = Alignment.CenterHorizontally) { Ico(Icons.Rounded.CalendarToday, 12.dp); T("None", 13, bold = true) } }
        }
        TextRow {
            TextLines(Triple("Tue 20.9.", 12, 1f), Triple("No events today", 12, 1f), Triple("Your day is clear", 12, 0.55f))
            Row {
                Box(Modifier.width(2.dp).height(46.dp).background(Color.White))
                Spacer(Modifier.width(8.dp))
                TextLines(Triple("11:00-12:00", 12, 1f), Triple("Design Review", 12, 1f), Triple("UX Lab", 12, 0.55f))
            }
        }
    }
    Section("Weather Condition") {
        TextRow {
            Column(Modifier.width(160.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Cloud, 16.dp); Spacer(Modifier.width(4.dp)); T("22°", 13, bold = true) }
                T("Partly Cloudy", 13)
                T("H:31° L:18°", 12, alpha = 0.55f)
            }
        }
    }
    Section("UV Index") {
        RowOfThree {
            Round(0f, disc = false, gauge = true, dim = true) { Column(horizontalAlignment = Alignment.CenterHorizontally) { T("0", 19, bold = true, alpha = 0.6f); Ico(Icons.Rounded.WbSunny, 10.dp, 0.6f) } }
            Round(0.55f, disc = false, gauge = true) { Column(horizontalAlignment = Alignment.CenterHorizontally) { T("6", 19, bold = true); Ico(Icons.Rounded.WbSunny, 10.dp) } }
            Round(1f, disc = false, gauge = true) { Column(horizontalAlignment = Alignment.CenterHorizontally) { T("10", 19, bold = true); Ico(Icons.Rounded.WbSunny, 10.dp) } }
        }
    }
    Section("Sunrise / Sunset") {
        RowOfThree {
            Round { Column(horizontalAlignment = Alignment.CenterHorizontally) { Ico(Icons.Rounded.WbTwilight, 14.dp); T("6:32", 13, bold = true) } }
            Round { Column(horizontalAlignment = Alignment.CenterHorizontally) { Ico(Icons.Rounded.WbTwilight, 14.dp); T("19:32", 13, bold = true) } }
        }
    }
    Section("Moon") {
        TextRow {
            listOf("New Moon" to false, "First Quarter" to true, "Full Moon" to true).forEachIndexed { i, (name, filled) ->
                Column(Modifier.width(150.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MoonIcon(i)
                        Spacer(Modifier.width(6.dp)); T(name, 12, bold = true)
                    }
                    T("Moonrise 14:38", 12)
                    T("17HRS 33MIN", 11, alpha = 0.55f)
                }
            }
        }
    }
    Section("Next Alarm") {
        RowOfThree {
            Round(dim = true) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Ico(Icons.Rounded.Alarm, 14.dp, 0.6f); T("OFF", 13, bold = true, alpha = 0.6f) } }
            Round { Column(horizontalAlignment = Alignment.CenterHorizontally) { Ico(Icons.Rounded.Alarm, 14.dp); T("6:00", 13, bold = true) } }
            Round(dim = true) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Ico(Icons.Rounded.Alarm, 14.dp, 0.6f); T("OFF", 13, bold = true, alpha = 0.6f) } }
        }
        TextRow {
            Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Alarm, 14.dp); Spacer(Modifier.width(6.dp)); T("Alarms off", 13, bold = true) }
            Column { Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Alarm, 14.dp); Spacer(Modifier.width(6.dp)); T("Alarm", 12, bold = true) }; T("6:00", 28, bold = true) }
        }
    }
    Section("World Clock") {
        TextRow {
            Column(Modifier.width(160.dp)) {
                listOf(Triple("CUP", "1:02", "-9"), Triple("TOK", "17:02", "+7"), Triple("SYD", "18:02", "+8")).forEach { (c, t, d) ->
                    Row { T(c, 12, bold = true, modifier = Modifier.width(44.dp)); T(t, 12, modifier = Modifier.width(58.dp)); T(d, 12) }
                }
            }
        }
    }
    Section("HomeKit Lights", note = "Contoh buatan sendiri, tidak ada di foto asli.") {
        RowOfThree {
            Round(dim = true) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Ico(Icons.Rounded.Lightbulb, 16.dp, 0.6f); T("OFF", 12, bold = true, alpha = 0.6f) } }
            Round(0.5f, full = true) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Ico(Icons.Rounded.Lightbulb, 14.dp); T("2", 15, bold = true) } }
            Round(1f, full = true) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Ico(Icons.Rounded.Lightbulb, 14.dp); T("ON", 12, bold = true) } }
        }
        TextRow {
            Column(Modifier.width(150.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Lightbulb, 12.dp, 0.6f); Spacer(Modifier.width(4.dp)); T("Lights", 12, bold = true) }
                T("All Off", 20, bold = true, alpha = 0.6f)
            }
            Column(Modifier.width(150.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Lightbulb, 12.dp); Spacer(Modifier.width(4.dp)); T("Lights", 12, bold = true) }
                T("2 On", 20, bold = true)
                T("of 5 lights", 11, alpha = 0.6f)
            }
            Column(Modifier.width(150.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Lightbulb, 12.dp); Spacer(Modifier.width(4.dp)); T("Living Room", 12, bold = true) }
                T("On", 20, bold = true)
                T("80 %", 11, alpha = 0.6f)
            }
        }
    }
    Section("HomeKit") {
        RowOfThree {
            Round(0f, disc = false, gauge = true, dim = true) { Ico(Icons.Rounded.Warning, 14.dp, 0.6f) }
            Round(0.6f, disc = false, gauge = true) { Column(horizontalAlignment = Alignment.CenterHorizontally) { T("22°", 17, bold = true); Ico(Icons.Rounded.Home, 10.dp) } }
            Round(1f, full = true, disc = false) { Ico(Icons.Rounded.LockOpen, 22.dp) }
            Round(1f, full = true, disc = false) { Ico(Icons.Rounded.Lock, 22.dp) }
        }
        TextRow {
            Column(Modifier.width(150.dp)) {
                T("Summary", 12, bold = true, alpha = 0.8f)
                Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Lightbulb, 12.dp); Spacer(Modifier.width(4.dp)); T("Lights 2 On", 12) }
                Spacer(Modifier.height(6.dp))
                T("Climate", 12, bold = true, alpha = 0.8f)
                Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Warning, 12.dp); Spacer(Modifier.width(4.dp)); T("No Sensors", 12) }
            }
            Column(Modifier.width(150.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Lightbulb, 12.dp); Spacer(Modifier.width(4.dp)); T("Lights", 12, bold = true) }
                T("None Responding", 13)
                Spacer(Modifier.height(6.dp))
                T("Climate", 12, bold = true, alpha = 0.8f)
                T("22°", 20, bold = true)
            }
            Column(Modifier.width(150.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Lightbulb, 12.dp); Spacer(Modifier.width(4.dp)); T("Lights", 12, bold = true) }
                T("2 On", 20, bold = true)
                T("2 No Response", 11, alpha = 0.6f)
            }
        }
    }
    Section("Reminders") {
        TextRow {
            TextLines(Triple("Personal", 12, 1f), Triple("No Reminders", 12, 0.55f))
            Column(Modifier.width(150.dp)) {
                listOf("Task 1", "Task 2", "Task 3").forEach { task ->
                    Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.RadioButtonUnchecked, 11.dp); Spacer(Modifier.width(5.dp)); T(task, 12) }
                }
            }
            TextLines(Triple("Personal", 12, 1f), Triple("All Reminders", 13, 0.7f), Triple("Completed", 13, 0.7f))
        }
    }
    Spacer(Modifier.height(8.dp))
}
