package com.hoisly.launcher.lockscreen

import android.app.AlarmManager
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/*
 * Hoisly 1 lock screen widgets, built like iOS:
 *  - By default the lock screen is PLAIN: no slot, no frame, no box.
 *  - In edit mode a "layers" button appears (left, above the widget row). It opens a small menu with
 *    "Depth Effect" and "Slot Widget". The slot and the widgets are separate steps.
 *  - "Slot Widget" shows a tile with two sizes: round = 1 area, rectangle = 2 areas (max 4 areas in total).
 *    Only after a size is picked does a slot appear under the notifications.
 *  - Tapping a slot (edit mode) opens the widget gallery. Each widget appears ONCE: the 0 % / 50 % / 100 % pictures
 *    are only the journey of one widget (it follows the real state), they are not separate choices.
 */

// ------------------------------------------------------------------ live values

/** Everything a widget can show live. [Sample] is what the gallery draws. */
internal class LockLive(
    val level: Int,
    val charging: Boolean,
    val timeText: String,
    val dayText: String,
    val alarmText: String?,
    val deviceName: String,
) {
    companion object {
        val Sample = LockLive(50, false, "9:38", "Sat 19", "6:00", "Phone")
    }
}

private fun nextAlarmText(context: Context): String? {
    val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
    val at = runCatching { am.nextAlarmClock?.triggerTime }.getOrNull() ?: return null
    return timeText(context, at)
}

private fun timeText(context: Context, millis: Long): String {
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
}

@Composable
private fun rememberLockLive(): LockLive {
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
    val day = remember(now) { SimpleDateFormat("EEE d", Locale.getDefault()).format(Date(now)) }
    return LockLive(battery.first, battery.second, timeText(context, now), day, nextAlarmText(context), name)
}

// ------------------------------------------------------------------ the slots (saved)

/** One slot on the lock screen: [wide] = rectangle (2 areas), else round (1 area); [kind] "" = still empty. */
internal data class LockSlot(val wide: Boolean, val kind: String = "") {
    val width: Int get() = if (wide) 2 else 1
}

internal const val LOCK_SLOT_AREAS = 4

internal fun slotAreas(slots: List<LockSlot>): Int = slots.sumOf { it.width }

/** Adds an empty slot of the chosen size, or null when it no longer fits in the 4 areas. */
internal fun addSlot(slots: List<LockSlot>, wide: Boolean): List<LockSlot>? {
    val slot = LockSlot(wide)
    return if (slotAreas(slots) + slot.width > LOCK_SLOT_AREAS) null else slots + slot
}

internal fun setSlotKind(slots: List<LockSlot>, index: Int, kind: String): List<LockSlot> {
    val s = slots.getOrNull(index) ?: return slots
    if (kind.isNotEmpty() && !kindFits(kind, s.wide)) return slots
    return slots.mapIndexed { i, v -> if (i == index) v.copy(kind = kind) else v }
}

internal fun removeSlot(slots: List<LockSlot>, index: Int): List<LockSlot> =
    if (index !in slots.indices) slots else slots.filterIndexed { i, _ -> i != index }

internal fun encodeSlots(slots: List<LockSlot>): String = slots.joinToString(",") { (if (it.wide) "t:" else "r:") + it.kind }

internal fun decodeSlots(raw: String): List<LockSlot> {
    val out = ArrayList<LockSlot>()
    for (part in raw.split(",")) {
        val p = part.split(":")
        if (p.size != 2 || (p[0] != "r" && p[0] != "t")) continue
        val wide = p[0] == "t"
        val kind = if (p[1].isNotEmpty() && kindFits(p[1], wide)) p[1] else ""
        val slot = LockSlot(wide, kind)
        if (slotAreas(out) + slot.width > LOCK_SLOT_AREAS) break
        out.add(slot)
    }
    return out
}

internal object LockWidgetSlotsPrefs {
    private const val FILE = "hoisly1_widget_slots"
    private const val KEY = "slots_v2"
    private val mutable = MutableStateFlow<List<LockSlot>>(emptyList())
    val state: StateFlow<List<LockSlot>> = mutable
    @Volatile private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        loaded = true
        val raw = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        mutable.value = decodeSlots(raw)
    }

    fun update(context: Context, change: (List<LockSlot>) -> List<LockSlot>) {
        init(context)
        val next = change(mutable.value)
        mutable.value = next
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, encodeSlots(next)).apply()
    }
}

// ------------------------------------------------------------------ the row of slots on the lock screen

/**
 * The slots under the notifications. NOTHING is drawn while there are no slots. An empty slot is only visible while
 * editing (thick outline + plus); out of edit mode it is invisible, so the lock screen stays plain.
 * The rectangles of the slots are reported so the edit overlay can open the gallery when one is tapped.
 */
@Composable
internal fun LockWidgetSlots(editing: Boolean, onBounds: (List<Rect>) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    remember(context) { LockWidgetSlotsPrefs.init(context) }
    val slots by LockWidgetSlotsPrefs.state.collectAsState()
    LaunchedEffect(slots.isEmpty()) { if (slots.isEmpty()) onBounds(emptyList()) }
    if (slots.isEmpty()) return
    val live = rememberLockLive()
    val rects = remember(slots.size) { arrayOfNulls<Rect>(slots.size) }
    val spare = (LOCK_SLOT_AREAS - slotAreas(slots)) / 2f
    Row(modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (spare > 0f) Spacer(Modifier.weight(spare))
        slots.forEachIndexed { index, slot ->
            Box(
                Modifier.weight(slot.width.toFloat()).height(72.dp).onGloballyPositioned {
                    rects[index] = it.boundsInRoot()
                    if (rects.all { r -> r != null }) onBounds(rects.map { r -> r!! })
                },
                contentAlignment = Alignment.Center,
            ) {
                val kind = Kinds[slot.kind]
                if (kind == null) {
                    if (editing) EmptySlot(slot.wide)
                } else {
                    val content = if (slot.wide) kind.text else kind.round
                    Box(Modifier.fillMaxWidth(), contentAlignment = if (slot.wide) Alignment.CenterStart else Alignment.Center) { content?.invoke(live) }
                }
            }
        }
        if (spare > 0f) Spacer(Modifier.weight(spare))
    }
}

@Composable
private fun EmptySlot(wide: Boolean) {
    val shape = if (wide) RoundedCornerShape(24.dp) else CircleShape
    Box(
        (if (wide) Modifier.fillMaxWidth().height(64.dp) else Modifier.size(64.dp))
            .clip(shape).background(Color.White.copy(alpha = 0.06f)).border(2.5.dp, Color.White.copy(alpha = 0.8f), shape),
        contentAlignment = Alignment.Center,
    ) {
        val plus = Color.White.copy(alpha = 0.9f)
        Box(Modifier.size(24.dp, 3.5.dp).clip(CircleShape).background(plus))
        Box(Modifier.size(3.5.dp, 24.dp).clip(CircleShape).background(plus))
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
        maxLines = 1, overflow = TextOverflow.Ellipsis,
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
    /** Ring thickness; the iOS battery ring is clearly thicker than the gauges. */
    strokeWidth: Dp? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val a = if (dim) 0.55f else 1f
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            if (disc && !gauge) drawCircle(Color.White.copy(alpha = 0.14f))
            if (progress != null) {
                val sw = (strokeWidth ?: if (gauge) 3.dp else 3.5.dp).toPx()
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
private fun TextBattery(percent: String, fraction: Float, name: String) {
    Column(Modifier.width(150.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { IPhoneGlyph(Color.White, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); T(percent, 12, bold = true) }
        T(name, 12, alpha = 0.9f)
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

// ------------------------------------------------------------------ the widgets (each ONE time; its 0 / 50 / 100 % look is its live journey)

private class Kind(
    val id: String,
    val title: String,
    val round: (@Composable (LockLive) -> Unit)? = null,
    val text: (@Composable (LockLive) -> Unit)? = null,
    /** Honest label: true = follows real phone data, false = a fixed example for now. */
    val live: Boolean = false,
)

private val KindList = listOf(
    Kind("act", "Activity",
        round = { ActivityRound(0.6f, 0.5f, 0.75f) },
        text = { TextActivity("300/350", "30/60", "6/8") }),
    Kind("bat", "Battery", live = true,
        round = { l ->
            val off = l.level <= 0
            Round(if (l.level < 0) 0f else l.level / 100f, full = true, dim = off, strokeWidth = 5.5.dp) {
                IPhoneGlyph(Color.White.copy(alpha = if (off) 0.6f else 1f), Modifier.size(28.dp))
                if (l.charging) Box(Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 10.dp)) { Ico(Icons.Rounded.Bolt, 12.dp) }
            }
        },
        text = { l -> TextBattery(if (l.level < 0) "-- %" else "${l.level} %", if (l.level < 0) 0f else l.level / 100f, l.deviceName) }),
    Kind("tmp", "Temperature", round = { Round(0.6f, disc = false, gauge = true) { Value("23", "15 26") } }),
    Kind("aqi", "Air Quality", round = { Round(0.24f, disc = false, gauge = true) { Value("24", "AQI") } }),
    Kind("pre", "Precipitation", round = { Round(0.25f, disc = false, gauge = true) { CenterCol { T("25 %", 17); Ico(Icons.Rounded.Umbrella, 10.dp) } } }),
    Kind("clk", "Digital Clock", live = true,
        round = { l -> Round { Value(l.timeText) } },
        text = { l -> TextLines(Triple(l.dayText, 12, 1f), Triple(l.timeText, 28, 1f)) }),
    Kind("cal", "Calendar",
        round = { Round { CenterCol { Ico(Icons.Rounded.CalendarToday, 12.dp); T("10:30", 13) } } },
        text = {
            Row {
                Box(Modifier.width(2.dp).height(46.dp).background(Color.White))
                Spacer(Modifier.width(8.dp))
                TextLines(Triple("11:00-12:00", 12, 1f), Triple("Design Review", 12, 1f), Triple("UX Lab", 12, 0.55f))
            }
        }),
    Kind("wea", "Weather Condition", text = {
        Column(Modifier.width(160.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Cloud, 16.dp); Spacer(Modifier.width(4.dp)); T("22°", 13) }
            T("Partly Cloudy", 13)
            T("H:31° L:18°", 12, alpha = 0.55f)
        }
    }),
    Kind("uv", "UV Index", round = { Round(0.55f, disc = false, gauge = true) { CenterCol { T("6", 19); Ico(Icons.Rounded.WbSunny, 10.dp) } } }),
    Kind("sun", "Sunrise / Sunset", round = { Round { CenterCol { Ico(Icons.Rounded.WbTwilight, 14.dp); T("19:32", 13) } } }),
    Kind("moon", "Moon", text = { MoonText(1, "First Quarter") }),
    Kind("alm", "Next Alarm", live = true,
        round = { l ->
            val on = l.alarmText != null
            Round(dim = !on) { CenterCol { Ico(Icons.Rounded.Alarm, 14.dp, if (on) 1f else 0.6f); T(l.alarmText ?: "OFF", 13, alpha = if (on) 1f else 0.6f) } }
        },
        text = { l ->
            if (l.alarmText == null) Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Alarm, 14.dp); Spacer(Modifier.width(6.dp)); T("Alarms off", 13) }
            else Column { Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Alarm, 14.dp); Spacer(Modifier.width(6.dp)); T("Alarm", 12) }; T(l.alarmText, 28) }
        }),
    Kind("wld", "World Clock", text = {
        Column(Modifier.width(160.dp)) {
            listOf(Triple("CUP", "1:02", "-9"), Triple("TOK", "17:02", "+7"), Triple("SYD", "18:02", "+8")).forEach { (c, t, d) ->
                Row { T(c, 12, modifier = Modifier.width(44.dp)); T(t, 12, modifier = Modifier.width(58.dp)); T(d, 12) }
            }
        }
    }),
    Kind("hl", "HomeKit Lights",
        round = { Round(0.5f, full = true) { CenterCol { Ico(Icons.Rounded.Lightbulb, 14.dp); T("2", 15) } } },
        text = { IconLines(Icons.Rounded.Lightbulb, "Lights", "2 On", "of 5 lights") }),
    Kind("hk", "HomeKit",
        round = { Round(0.6f, disc = false, gauge = true) { CenterCol { T("22°", 17); Ico(Icons.Rounded.Home, 10.dp) } } },
        text = { IconLines(Icons.Rounded.Lightbulb, "Lights", "2 On", "2 No Response") }),
    Kind("rem", "Reminders", text = {
        Column(Modifier.width(150.dp)) {
            listOf("Task 1", "Task 2", "Task 3").forEach { task ->
                Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.RadioButtonUnchecked, 11.dp); Spacer(Modifier.width(5.dp)); T(task, 12) }
            }
        }
    }),
)

private val Kinds: Map<String, Kind> = KindList.associateBy { it.id }

internal fun kindFits(kind: String, wide: Boolean): Boolean {
    val k = Kinds[kind] ?: return false
    return if (wide) k.text != null else k.round != null
}

// ------------------------------------------------------------------ the gallery (separate from the slot)

@Composable
private fun PickItem(kind: Kind, wide: Boolean, onPick: (String) -> Unit) {
    val content = (if (wide) kind.text else kind.round) ?: return
    Box(Modifier.clip(RoundedCornerShape(16.dp)).clickable { onPick(kind.id) }.padding(2.dp)) { content(LockLive.Sample) }
}

/** The gallery that opens when slot [index] is tapped in edit mode: pick one widget for that slot. */
@Composable
internal fun LockWidgetStockSheet(index: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    remember(context) { LockWidgetSlotsPrefs.init(context) }
    val slots by LockWidgetSlotsPrefs.state.collectAsState()
    val slot = slots.getOrNull(index)
    if (slot == null) { LaunchedEffect(Unit) { onClose() }; return }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)).pointerInput(Unit) { detectTapGestures { onClose() } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.pointerInput(Unit) { detectTapGestures { } }
                .fillMaxWidth().padding(6.dp)
                .lockTile(RoundedCornerShape(36.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                T("Widget", 22, modifier = Modifier.weight(1f))
                T("Tutup", 14, modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).clickable { onClose() }.padding(horizontal = 16.dp, vertical = 8.dp))
            }
            T(
                if (slot.wide) "Slot teks (2 area). Pilih widget; tampilannya mengikuti keadaan sebenarnya." else "Slot bulat (1 area). Pilih widget; tampilannya mengikuti keadaan sebenarnya.",
                11, alpha = 0.55f, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                if (slot.kind.isNotEmpty()) {
                    T("Kosongkan", 13, modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).clickable {
                        LockWidgetSlotsPrefs.update(context) { setSlotKind(it, index, "") }
                    }.padding(horizontal = 14.dp, vertical = 7.dp))
                }
                T("Hapus slot", 13, modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0x55FF453A)).clickable {
                    LockWidgetSlotsPrefs.update(context) { removeSlot(it, index) }
                    onClose()
                }.padding(horizontal = 14.dp, vertical = 7.dp))
            }
            Column(Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState())) {
                KindList.filter { kindFits(it.id, slot.wide) }.forEach { kind ->
                    Section(kind.title, if (kind.live) null else "Contoh tampilan tetap, belum membaca data asli.") {
                        Row(Modifier.padding(bottom = 10.dp)) {
                            PickItem(kind, slot.wide) { id ->
                                LockWidgetSlotsPrefs.update(context) { setSlotKind(it, index, id) }
                                onClose()
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

// ------------------------------------------------------------------ the layers button + its menus (edit mode)

/**
 * The layers button of the edit mode and what it opens: a small menu with "Depth Effect" and "Slot Widget"; "Slot Widget" opens
 * the tile with the two slot sizes (round = 1 area, rectangle = 2 areas). Adding a size only creates an EMPTY slot.
 * [anchorTopPx] = top of the slot row on screen (0 = no slot yet).
 */
@Composable
internal fun LockLayersLayer(anchorTopPx: Float, depthOn: Boolean, onDepth: () -> Unit) {
    val context = LocalContext.current
    remember(context) { LockWidgetSlotsPrefs.init(context) }
    val slots by LockWidgetSlotsPrefs.state.collectAsState()
    var step by remember { mutableStateOf(0) } // 0 = closed, 1 = menu, 2 = slot sizes
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val y = (if (anchorTopPx > 0f) with(density) { anchorTopPx.toDp() } - 60.dp else maxHeight - 270.dp).coerceAtLeast(120.dp)
        if (step != 0) {
            Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { step = 0 })
        }
        Box(
            Modifier.align(Alignment.TopStart).offset(x = 26.dp, y = y).size(44.dp)
                .glass(CircleShape, profile = GlassProfile.SmallButton)
                .clickable { step = if (step == 0) 1 else 0 },
            contentAlignment = Alignment.Center,
        ) { Ico(Icons.Rounded.Layers, 22.dp) }
        if (step == 1) {
            Column(
                Modifier.align(Alignment.TopStart).offset(x = 20.dp, y = (y - 150.dp).coerceAtLeast(70.dp)).width(290.dp)
                    .lockTile(RoundedCornerShape(34.dp)).padding(vertical = 8.dp),
            ) {
                TileRow(Icons.Rounded.BlurOn, "Depth Effect", checked = depthOn) { onDepth(); step = 0 }
                TileRow(Icons.Rounded.Widgets, "Slot Widget") { step = 2 }
            }
        }
        if (step == 2) {
            val used = slotAreas(slots)
            val canRound = used + 1 <= LOCK_SLOT_AREAS
            val canWide = used + 2 <= LOCK_SLOT_AREAS
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 24.dp).fillMaxWidth()
                    .lockTile(RoundedCornerShape(34.dp)).padding(22.dp),
            ) {
                T("Slot Widget", 20)
                T("Pilih ukuran slot. Widget dipilih setelah slot muncul.", 11, alpha = 0.55f, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                    SizeChoice("1 area", false, canRound) { LockWidgetSlotsPrefs.update(context) { addSlot(it, false) ?: it }; step = 0 }
                    SizeChoice("2 area", true, canWide) { LockWidgetSlotsPrefs.update(context) { addSlot(it, true) ?: it }; step = 0 }
                }
                if (!canRound) T("Slot penuh (maksimal 4 area). Hapus slot lewat galerinya.", 11, alpha = 0.55f, modifier = Modifier.padding(top = 14.dp))
            }
        }
    }
}

@Composable
private fun SizeChoice(label: String, wide: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = if (wide) RoundedCornerShape(22.dp) else CircleShape
    Column(
        Modifier.alpha(if (enabled) 1f else 0.35f).clip(RoundedCornerShape(20.dp)).clickable(enabled = enabled) { onClick() }.padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            (if (wide) Modifier.size(132.dp, 64.dp) else Modifier.size(64.dp))
                .clip(shape).background(Color.White.copy(alpha = 0.12f)).border(2.dp, Color.White.copy(alpha = 0.7f), shape),
        )
        Spacer(Modifier.height(8.dp))
        T(label, 13)
    }
}

/** One row of an editor tile, like the Home Screen menu: white icon on the left, white text. */
@Composable
private fun TileRow(icon: ImageVector, label: String, checked: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).clickable { onClick() }.padding(horizontal = 22.dp, vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ico(icon, 26.dp)
        Spacer(Modifier.width(18.dp))
        T(label, 19, modifier = Modifier.weight(1f))
        if (checked) Ico(Icons.Rounded.Check, 20.dp)
    }
}
