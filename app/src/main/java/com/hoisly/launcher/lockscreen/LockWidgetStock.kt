package com.hoisly.launcher.lockscreen

import com.hoisly.launcher.ui.glass.liquidMorphIn
import org.iosclone.keyboard.theme.ccEdge
import com.hoisly.launcher.ui.theme.rememberIosFling
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.requiredWidth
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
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
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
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
import com.hoisly.launcher.data.WeatherCondition
import com.hoisly.launcher.data.displayTemperature
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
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

// ------------------------------------------------------------------ the slots (saved)

/** One slot on the lock screen: [wide] = rectangle (2 areas), else round (1 area); [kind] "" = still empty. */
internal data class LockSlot(val wide: Boolean, val kind: String = "", val size: Int = -1) {
    val width: Int get() = LOCK_SIZES.getOrNull(size)?.first ?: if (wide) 2 else 1
    val height: Int get() = LOCK_SIZES.getOrNull(size)?.second ?: 72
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

internal fun encodeSlots(slots: List<LockSlot>): String = slots.joinToString(",") { (if (it.wide) "t:" else "r:") + it.kind + if (it.size >= 0) "#${it.size}" else "" }

internal fun decodeSlots(raw: String): List<LockSlot> {
    val out = ArrayList<LockSlot>()
    for (part in raw.split(",")) {
        val p = part.split(":")
        if (p.size != 2 || (p[0] != "r" && p[0] != "t")) continue
        val wide = p[0] == "t"
        val id = p[1].substringBefore('#')
        val kind = if (id.isNotEmpty() && kindFits(id, wide)) id else ""
        val slot = LockSlot(wide, kind, p[1].substringAfter('#', "").toIntOrNull() ?: -1)
        if (slotAreas(out) + slot.width > LOCK_SLOT_AREAS) break
        out.add(slot)
    }
    return out
}

/**
 * The slots of every preset are saved separately (Hoisly 1, 2 and 3 each keep their own), 4 areas each.
 * Hoisly 1 keeps its old key; Hoisly 2 starts with a text widget + two round ones, Hoisly 3 with four round ones.
 */
internal object LockWidgetSlotsPrefs {
    private const val FILE = "hoisly1_widget_slots"
    private val mutable = MutableStateFlow<List<LockSlot>>(emptyList())
    val state: StateFlow<List<LockSlot>> = mutable
    @Volatile private var activeId: String = LockPreset.IOS_GLASS.id
    @Volatile private var loadedId: String? = null

    private fun keyOf(id: String) = if (id == LockPreset.IOS_GLASS.id) "slots_v2" else "slots_v2_$id"

    private fun defaultsOf(id: String): String = when (id) {
        LockPreset.HOISLY_2.id -> "t:bat,r:tmp,r:uv"
        LockPreset.HOISLY_3.id -> "r:bat,r:tmp,r:pre,r:uv"
        else -> ""
    }

    /** The saved slots of [presetId] (its default set the first time), for previews. */
    fun read(context: Context, presetId: String): List<LockSlot> {
        val sp = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val key = keyOf(presetId)
        val raw = if (sp.contains(key)) sp.getString(key, "") ?: "" else defaultsOf(presetId)
        return decodeSlots(raw)
    }

    /** Makes [presetId] the preset whose slots [state] and [update] work on. Cheap when it already is. */
    fun select(context: Context, presetId: String) {
        val id = LockPreset.from(presetId).id
        if (loadedId == id) return
        activeId = id
        loadedId = id
        mutable.value = read(context, id)
    }

    fun init(context: Context) { select(context, activeId) }

    fun reload(context: Context) { loadedId = null; init(context) }

    fun update(context: Context, change: (List<LockSlot>) -> List<LockSlot>) {
        init(context)
        val next = change(mutable.value)
        mutable.value = next
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(keyOf(activeId), encodeSlots(next)).apply()
    }
}

/** How the slots are arranged: one row across the screen (Hoisly 1 and 3) or a block of two columns (Hoisly 2). */
internal enum class SlotLayout { ROW, GRID2 }

internal fun slotLayoutOf(preset: LockPreset): SlotLayout = if (preset == LockPreset.HOISLY_2) SlotLayout.GRID2 else SlotLayout.ROW

/** Groups the slot indices into rows: everything in one row, or rows of at most 2 areas. */
internal fun slotRows(slots: List<LockSlot>, layout: SlotLayout): List<List<Int>> {
    if (layout == SlotLayout.ROW) return listOf(slots.indices.toList())
    val rows = ArrayList<MutableList<Int>>()
    var used = 0
    slots.forEachIndexed { i, slot ->
        if (rows.isEmpty() || used + slot.width > 2) { rows.add(mutableListOf()); used = 0 }
        rows.last().add(i)
        used += slot.width
    }
    return rows
}

// ------------------------------------------------------------------ the row of slots on the lock screen

/**
 * The slots under the notifications. NOTHING is drawn while there are no slots. An empty slot is only visible while
 * editing (thick outline + plus); out of edit mode it is invisible, so the lock screen stays plain.
 * The rectangles of the slots are reported so the edit overlay can open the gallery when one is tapped.
 */
@Composable
internal fun LockWidgetSlots(editing: Boolean, onBounds: (List<Rect>) -> Unit, modifier: Modifier = Modifier, layout: SlotLayout = SlotLayout.ROW, onOpenApp: (List<String>) -> Unit = {}) {
    val context = LocalContext.current
    remember(context) { LockWidgetSlotsPrefs.init(context) }
    val slots by LockWidgetSlotsPrefs.state.collectAsState()
    LaunchedEffect(slots.isEmpty() && !editing) { if (slots.isEmpty()) onBounds(emptyList()) }
    if (slots.isEmpty() && !editing) return
    remember(context) { SmithStore.init(context) }
    val smithDesigns by SmithStore.designs.collectAsState()
    val live = rememberLockLive(remember(slots, smithDesigns) { lockLiveKinds(context, slots) })
    LockSlotsBlock(slots, live, layout, editing, onBounds, modifier, onOpenApp)
}

/** The slots drawn with live data. Also used by the preset previews, so they show exactly what the lock screen shows. */
@Composable
internal fun LockSlotsBlock(
    slots: List<LockSlot>, live: LockLive, layout: SlotLayout, editing: Boolean,
    onBounds: (List<Rect>) -> Unit, modifier: Modifier = Modifier, onOpenApp: (List<String>) -> Unit = {},
) {
    val free = LOCK_SLOT_AREAS - slotAreas(slots)
    val showAdd = editing && free > 0
    if (slots.isEmpty() && !showAdd) return
    val blockContext = LocalContext.current
    remember(blockContext) { SmithStore.init(blockContext) }
    val smithDesigns by SmithStore.designs.collectAsState()
    val count = slots.size + if (showAdd) 1 else 0
    val rects = remember(count) { arrayOfNulls<Rect>(count) }
    fun report(i: Int, r: Rect) { rects[i] = r; if (rects.all { it != null }) onBounds(rects.map { it!! }) }
    val rows = remember(slots, layout) { slotRows(slots, layout) }
    // Stable identity of each widget (kind + n-th of that kind), so a reorder MOVES the widget (animated) instead of swapping contents.
    val slotIds = remember(slots) { val seen = HashMap<String, Int>(); slots.map { val n = seen.getOrDefault(it.kind, 0); seen[it.kind] = n + 1; "${it.kind}#$n" } }
    val capacity = if (layout == SlotLayout.GRID2) 2 else LOCK_SLOT_AREAS
    androidx.compose.runtime.key(count) { Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showAdd && (slots.isEmpty() || layout == SlotLayout.GRID2)) AddWidgetBox(Modifier.fillMaxWidth().onGloballyPositioned { report(slots.size, it.boundsInRoot()) })
        rows.filter { it.isNotEmpty() }.forEach { row ->
            val used = row.sumOf { slots[it].width }
            val spare = (capacity - used).toFloat()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { index ->
                    val slot = slots[index]
                    androidx.compose.runtime.key(slotIds[index]) {
                    Box(
                        Modifier.weight(slot.width.toFloat()).height(slot.height.dp).animateSlotMove().onGloballyPositioned {
                            report(index, it.boundsInRoot())
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        remember(blockContext) { LockWidgetLook.init(blockContext) }
                        if (slot.kind.isNotEmpty()) WidgetCard(index, Modifier.matchParentSize())
                        val kind = Kinds[slot.kind]
                        val smith = if (isSmithKind(slot.kind)) smithDesigns.firstOrNull { it.id == slot.kind } else null
                        if (smith != null) {
                            // v138 Smith: a widget the user built freely (Settings > Lock Screen > Smith).
                            SmithWidgetView(
                                smith, live,
                                if (slot.wide) Modifier.fillMaxWidth().height(SMITH_HEIGHT_DP.dp) else Modifier.size(SMITH_ROUND_DP.dp),
                            )
                        } else if (isAppKind(slot.kind)) {
                            val pkg = slot.kind.removePrefix(APP_KIND)
                            Box(if (editing) Modifier else Modifier.clip(CircleShape).clickable { onOpenApp(listOf(pkg)) }) { LockAppGlyph(pkg) }
                        } else if (kind == null) {
                            if (editing) EmptySlot(slot.wide)
                        } else {
                            val content = if (slot.wide) kind.text else kind.round
                            val d = androidx.compose.ui.platform.LocalDensity.current
                            // Bigger slot = bigger content; a wide widget squeezed into one area shrinks.
                            val zoom = if (slot.size < 0) 1f else minOf(slot.height / 72f, slot.width / (if (slot.wide) 2f else 1f)).coerceIn(0.45f, 2f)
                            androidx.compose.runtime.CompositionLocalProvider(
                                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density * zoom, d.fontScale),
                            ) {
                                Box(Modifier.fillMaxWidth().widgetInk(widgetInkColor()), contentAlignment = Alignment.Center) { content?.invoke(live) }
                            }
                        }
                    }
                    }
                }
                if (layout == SlotLayout.ROW && showAdd) AddWidgetBox(Modifier.weight(free.toFloat()).onGloballyPositioned { report(slots.size, it.boundsInRoot()) })
                else if (layout == SlotLayout.ROW && spare > 0f) Spacer(Modifier.weight(spare))
                if (layout == SlotLayout.GRID2 && spare > 0f) Spacer(Modifier.weight(spare))
            }
        }
    } }
}

/**
 * A widget that changes place (drag-reorder in edit mode, a widget removed next to it) glides to its new spot with a spring
 * instead of jumping there at once. The layout itself is instant; only a translation that shrinks back to 0 is animated.
 */
@Composable
private fun Modifier.animateSlotMove(): Modifier {
    val scope = rememberCoroutineScope()
    val ax = remember { Animatable(0f) }
    val ay = remember { Animatable(0f) }
    val last = remember { arrayOfNulls<Offset>(1) }
    return this
        .onPlaced { c ->
            val now = c.positionInParent()
            val before = last[0]
            last[0] = now
            if (before != null && before != now) {
                val fx = ax.value + (before.x - now.x)
                val fy = ay.value + (before.y - now.y)
                scope.launch { ax.snapTo(fx); ax.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 380f)) }
                scope.launch { ay.snapTo(fy); ay.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 380f)) }
            }
        }
        .graphicsLayer { translationX = ax.value; translationY = ay.value }
}

/** Where "+ Add Widgets" is on screen right now; the editor's touch layer reads it directly. */
internal object LockAddBox {
    @Volatile var rect: Rect = Rect.Zero
}

@Composable
private fun AddWidgetBox(modifier: Modifier) {
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { LockAddBox.rect = Rect.Zero } }
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier.height(72.dp).onGloballyPositioned { LockAddBox.rect = it.boundsInRoot() }.clip(shape).background(Color.White.copy(alpha = 0.10f)).ccEdge(shape),
        contentAlignment = Alignment.Center,
    ) {
        Text("+ Add Widgets", color = com.hoisly.launcher.ui.icon.LockInk.color, fontSize = 15.sp, fontFamily = StockFont, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun EmptySlot(wide: Boolean) {
    val shape = if (wide) RoundedCornerShape(24.dp) else CircleShape
    Box(
        (if (wide) Modifier.fillMaxWidth().height(64.dp) else Modifier.size(64.dp))
            .clip(shape).background(Color.White.copy(alpha = 0.06f)).ccEdge(shape),
        contentAlignment = Alignment.Center,
    ) {
        val plus = com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.9f)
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
private val StockFont = FontFamily(Font(R.font.sfui_text_bold, FontWeight.Bold))

/** Text size multiplier: big for the wide text widgets, a bit smaller inside the round ones (set by [Round]). */
private val LocalStockScale = androidx.compose.runtime.compositionLocalOf { 1.3f }

/** Every text of the stock widgets goes through here: always SF UI SemiBold (the [bold] flag is kept only so callers need no change). */
@Composable
private fun T(text: String, size: Int = 12, bold: Boolean = false, alpha: Float = 1f, modifier: Modifier = Modifier) {
    val k = LocalStockScale.current
    Text(
        text, color = com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = alpha), fontSize = (size * k).sp, lineHeight = ((size + 3) * k).sp,
        fontFamily = StockFont, fontWeight = FontWeight.Bold, modifier = modifier,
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
                val sw = (strokeWidth ?: 5.5.dp).toPx()
                val inset = sw / 2f + (if (gauge) 3.dp else 2.dp).toPx()
                val topLeft = Offset(inset, inset)
                val box = Size(size.width - inset * 2, size.height - inset * 2)
                val start = if (full) -90f else 135f
                val total = if (full) 360f else 270f
                val p = progress.coerceIn(0f, 1f)
                drawArc(com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = (if (gauge) 0.35f else 0.3f) * a), start, total, false, topLeft, box, style = Stroke(sw, cap = StrokeCap.Round))
                if (p > 0f) drawArc(com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = a), start, total * p, false, topLeft, box, style = Stroke(sw, cap = StrokeCap.Round))
                if (gauge) {
                    val angle = Math.toRadians((start + total * p).toDouble())
                    val r = box.width / 2f
                    val c = Offset(size.width / 2f + r * cos(angle).toFloat(), size.height / 2f + r * sin(angle).toFloat())
                    drawCircle(com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = a), 4.5.dp.toPx(), c)
                }
            }
        }
        androidx.compose.runtime.CompositionLocalProvider(LocalStockScale provides 1.1f) { content() }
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
                drawArc(com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.25f * a), -90f, 360f, false, topLeft, box, style = Stroke(sw))
                if (p > 0f) drawArc(com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = a), -90f, 360f * p.coerceIn(0f, 1f), false, topLeft, box, style = Stroke(sw, cap = StrokeCap.Round))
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
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState(), flingBehavior = rememberIosFling()).padding(bottom = 10.dp),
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
private fun Ico(icon: ImageVector, size: Dp = 18.dp, alpha: Float = 1f, scale: Float = 1.5f) {
    // Widget logos are drawn 1.5x bigger than the size asked for (editor buttons pass scale = 1).
    Icon(icon, null, tint = com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = alpha), modifier = Modifier.size(size * scale))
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
    Column(Modifier.fillMaxWidth()) {
        listOf("→" to ("KCAL" to kcal), "»" to ("MIN" to min), "↑" to ("HRS" to hrs)).forEach { (sym, pair) ->
            Row { T(sym, 12, bold = true, modifier = Modifier.width(22.dp)); T(pair.first, 12, bold = true, modifier = Modifier.width(60.dp)); T(pair.second, 12) }
        }
    }
}

/** Moon phase icon drawn from the real illumination: outline, crescent, half, gibbous or full. */
@Composable
private fun MoonIcon(illumination: Float, waxing: Boolean) {
    Canvas(Modifier.size(21.dp)) {
        val sw = 2.4.dp.toPx()
        val r = (size.width - sw) / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(com.hoisly.launcher.ui.icon.LockInk.color, r, c, style = Stroke(sw))
        if (illumination > 0.97f) drawCircle(com.hoisly.launcher.ui.icon.LockInk.color, r, c)
        else if (illumination > 0.03f) {
            val disc = Path().apply { addOval(Rect(c.x - r, c.y - r, c.x + r, c.y + r)) }
            val half = Path().apply { addRect(if (waxing) Rect(c.x, c.y - r, c.x + r, c.y + r) else Rect(c.x - r, c.y - r, c.x, c.y + r)) }
            val k = abs(1f - 2f * illumination) * r
            val ellipse = Path().apply { addOval(Rect(c.x - k, c.y - r, c.x + k, c.y + r)) }
            val lit = Path.combine(PathOperation.Intersect, disc, half)
            val shape = if (illumination < 0.5f) Path.combine(PathOperation.Difference, lit, ellipse) else Path.combine(PathOperation.Union, lit, ellipse)
            drawPath(shape, com.hoisly.launcher.ui.icon.LockInk.color)
        }
    }
}

@Composable
private fun TextBattery(percent: String, fraction: Float, name: String) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) { IPhoneGlyph(com.hoisly.launcher.ui.icon.LockInk.color, Modifier.size(30.dp)); Spacer(Modifier.width(6.dp)); T(percent, 12, bold = true) }
        T(name, 12, alpha = 0.9f)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.3f))) {
            if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).height(6.dp).clip(CircleShape).background(com.hoisly.launcher.ui.icon.LockInk.color))
        }
    }
}

@Composable
private fun TextLines(vararg lines: Triple<String, Int, Float>, width: Dp = 150.dp) {
    Column(Modifier.fillMaxWidth()) { lines.forEach { (t, size, alpha) -> T(t, size, bold = size > 14, alpha = alpha) } }
}

// ------------------------------------------------------------------ the stock (every widget has an id)


@Composable
private fun CenterCol(content: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
}

@Composable
private fun MoonText(now: Long) {
    val m = moonInfo(now)
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) { MoonIcon(m.illumination, m.waxing); Spacer(Modifier.width(6.dp)); T(m.name, 12) }
        T("Illumination ${(m.illumination * 100f).toInt()}%", 12)
        T("${m.nextName} in ${m.nextDays} days", 11, alpha = 0.55f)
    }
}

@Composable
private fun WorldClock(l: LockLive) {
    val local = java.util.TimeZone.getDefault().getOffset(l.nowMillis)
    Column(Modifier.fillMaxWidth()) {
        listOf("TOK" to "Asia/Tokyo", "LON" to "Europe/London", "NYC" to "America/New_York").forEach { (label, id) ->
            val zone = java.util.TimeZone.getTimeZone(id)
            val format = java.text.SimpleDateFormat(if (l.is24) "HH:mm" else "h:mm", java.util.Locale.getDefault()).apply { timeZone = zone }
            val diff = (zone.getOffset(l.nowMillis) - local) / 3_600_000.0
            val diffText = if (diff == Math.floor(diff)) String.format(java.util.Locale.ROOT, "%+d", diff.toInt()) else String.format(java.util.Locale.ROOT, "%+.1f", diff)
            Row { T(label, 12, modifier = Modifier.width(60.dp)); T(format.format(java.util.Date(l.nowMillis)), 12, modifier = Modifier.width(76.dp)); T(diffText, 12) }
        }
    }
}

private fun conditionName(c: WeatherCondition): String = when (c) {
    WeatherCondition.Clear -> "Clear"
    WeatherCondition.MainlyClear -> "Mostly Clear"
    WeatherCondition.PartlyCloudy -> "Partly Cloudy"
    WeatherCondition.Cloudy -> "Cloudy"
    WeatherCondition.Fog -> "Fog"
    WeatherCondition.Drizzle -> "Drizzle"
    WeatherCondition.Rain -> "Rain"
    WeatherCondition.FreezingRain -> "Freezing Rain"
    WeatherCondition.Snow -> "Snow"
    WeatherCondition.Showers -> "Showers"
    WeatherCondition.SnowShowers -> "Snow Showers"
    WeatherCondition.Thunderstorm -> "Thunderstorm"
}

private fun conditionIcon(c: WeatherCondition?): ImageVector = when (c) {
    WeatherCondition.Clear, WeatherCondition.MainlyClear -> Icons.Rounded.WbSunny
    WeatherCondition.Drizzle, WeatherCondition.Rain, WeatherCondition.Showers, WeatherCondition.FreezingRain, WeatherCondition.Thunderstorm -> Icons.Rounded.Umbrella
    WeatherCondition.Snow, WeatherCondition.SnowShowers -> Icons.Rounded.AcUnit
    else -> Icons.Rounded.Cloud
}

private fun tempText(l: LockLive, c: Double?): String = if (c == null) "--" else displayTemperature(c, l.fahrenheit).toString()

@Composable
private fun IconLines(icon: ImageVector, title: String, big: String, small: String? = null, dim: Boolean = false, bigSize: Int = 20) {
    val a = if (dim) 0.6f else 1f
    Column(Modifier.fillMaxWidth()) {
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
    /** What the widget needs to show real data (shown in the gallery). */
    val note: String? = null,
)

private val KindList = listOf(
    Kind("act", "Activity", note = "Perkiraan dari sensor langkah (butuh izin aktivitas fisik).",
        round = { l ->
            val k = l.kcal; val m = l.minutes
            ActivityRound((k ?: 0) / 350f, (m ?: 0) / 60f, l.standHours / 8f, dim = k == null)
        },
        text = { l -> TextActivity(l.kcal?.let { "$it/350" } ?: "--/--", l.minutes?.let { "$it/60" } ?: "--/--", if (l.steps == null) "--/--" else "${l.standHours}/8") }),
    Kind("bat", "Battery",
        round = { l ->
            val off = l.level <= 0
            Round(if (l.level < 0) 0f else l.level / 100f, full = true, dim = off, strokeWidth = 5.5.dp) {
                IPhoneGlyph(com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = if (off) 0.6f else 1f), Modifier.size(36.dp))
                if (l.charging) Box(Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 10.dp)) { Ico(Icons.Rounded.Bolt, 12.dp) }
            }
        },
        text = { l -> TextBattery(if (l.level < 0) "-- %" else "${l.level} %", if (l.level < 0) 0f else l.level / 100f, l.deviceName) }),
    Kind("tmp", "Temperature", note = "Butuh lokasi atau kota di setelan cuaca.", round = { l ->
        val t = l.tempC; val lo = l.minC; val hi = l.maxC
        val p = if (t != null && lo != null && hi != null && hi > lo) ((t - lo) / (hi - lo)).toFloat() else 0f
        Round(p, disc = false, gauge = true, dim = t == null) { Value(tempText(l, t), "${tempText(l, lo)} ${tempText(l, hi)}", dim = t == null) }
    }),
    Kind("aqi", "Air Quality", note = "Butuh lokasi atau kota di setelan cuaca.", round = { l ->
        val a = l.aqi
        Round(((a ?: 0) / 300f).coerceIn(0f, 1f), disc = false, gauge = true, dim = a == null) { Value(a?.toString() ?: "--", "AQI", dim = a == null) }
    }),
    Kind("pre", "Precipitation", note = "Butuh lokasi atau kota di setelan cuaca.", round = { l ->
        val p = l.precip
        val alpha = if (p == null) 0.6f else 1f
        Round(((p ?: 0) / 100f).coerceIn(0f, 1f), disc = false, gauge = true, dim = p == null) {
            CenterCol { T(if (p == null) "-- %" else "$p %", 17, alpha = alpha); Ico(Icons.Rounded.Umbrella, 10.dp, alpha) }
        }
    }),
    Kind("clk", "Digital Clock",
        round = { l -> Round { Value(l.timeText) } },
        text = { l -> TextLines(Triple(l.dayText, 12, 1f), Triple(l.timeText, 28, 1f)) }),
    Kind("cal", "Calendar", note = "Butuh izin kalender.",
        round = { l ->
            val e = l.event?.takeIf { it.today }
            Round(dim = !l.calendarAllowed) { CenterCol { Ico(Icons.Rounded.CalendarToday, 12.dp); T(e?.start ?: if (l.calendarAllowed) "None" else "--", 13) } }
        },
        text = { l ->
            val e = l.event?.takeIf { it.today }
            if (!l.calendarAllowed) TextLines(Triple(l.dayText, 12, 1f), Triple("Izinkan akses kalender", 12, 0.55f))
            else if (e == null) TextLines(Triple(l.dayText, 12, 1f), Triple("No events today", 12, 1f), Triple("Your day is clear", 12, 0.55f))
            else Row {
                Box(Modifier.width(2.dp).height(46.dp).background(com.hoisly.launcher.ui.icon.LockInk.color))
                Spacer(Modifier.width(8.dp))
                TextLines(Triple(e.range, 12, 1f), Triple(e.title, 12, 1f))
            }
        }),
    Kind("wea", "Weather Condition", note = "Butuh lokasi atau kota di setelan cuaca.", text = { l ->
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) { Ico(conditionIcon(l.condition), 16.dp); Spacer(Modifier.width(4.dp)); T(if (l.tempC == null) "--°" else "${tempText(l, l.tempC)}°", 13) }
            T(l.condition?.let { conditionName(it) } ?: "--", 13)
            T("H:${tempText(l, l.maxC)}° L:${tempText(l, l.minC)}°", 12, alpha = 0.55f)
        }
    }),
    Kind("uv", "UV Index", note = "Butuh lokasi atau kota di setelan cuaca.", round = { l ->
        val u = l.uv
        val alpha = if (u == null) 0.6f else 1f
        Round(((u ?: 0) / 11f).coerceIn(0f, 1f), disc = false, gauge = true, dim = u == null) {
            CenterCol { T(u?.toString() ?: "--", 19, alpha = alpha); Ico(Icons.Rounded.WbSunny, 10.dp, alpha) }
        }
    }),
    Kind("sun", "Sunrise / Sunset", note = "Butuh lokasi atau kota di setelan cuaca.", round = { l ->
        val a = if (l.sunText == null) 0.6f else 1f
        Round(dim = l.sunText == null) { CenterCol { Ico(Icons.Rounded.WbTwilight, 14.dp, a); T(l.sunText ?: "--", 13, alpha = a); T(if (l.sunIsRise) "Sunrise" else "Sunset", 9, alpha = 0.8f * a) } }
    }),
    Kind("moon", "Moon", text = { l -> MoonText(l.nowMillis) }),
    Kind("alm", "Next Alarm",
        round = { l ->
            val on = l.alarmText != null
            Round(dim = !on) { CenterCol { Ico(Icons.Rounded.Alarm, 14.dp, if (on) 1f else 0.6f); T(l.alarmText ?: "OFF", 13, alpha = if (on) 1f else 0.6f) } }
        },
        text = { l ->
            if (l.alarmText == null) Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Alarm, 14.dp); Spacer(Modifier.width(6.dp)); T("Alarms off", 13) }
            else Column { Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Rounded.Alarm, 14.dp); Spacer(Modifier.width(6.dp)); T("Alarm", 12) }; T(l.alarmText, 28) }
        }),
    Kind("wld", "World Clock", text = { l -> WorldClock(l) }),
)

private val Kinds: Map<String, Kind> = KindList.associateBy { it.id }

internal fun kindFits(kind: String, wide: Boolean): Boolean {
    if (isSmithKind(kind)) return smithKindFits(kind, wide)
    if (isAppKind(kind)) return !wide
    val k = Kinds[kind] ?: return false
    return if (wide) k.text != null else k.round != null
}

// ------------------------------------------------------------------ the gallery (separate from the slot)

/** Fills rows of 4 columns; a later small widget may move up to close a gap. */
private fun packRows(items: List<Pair<String, Boolean>>): List<List<Pair<String, Boolean>>> {
    val rows = ArrayList<ArrayList<Pair<String, Boolean>>>()
    for (item in items) {
        val span = if (item.second) 2 else 1
        val row = rows.firstOrNull { r -> r.sumOf { if (it.second) 2 else 1 } + span <= LOCK_SLOT_AREAS }
        if (row != null) row.add(item) else rows.add(arrayListOf(item))
    }
    return rows
}

@Composable
private fun PickItem(kind: Kind, wide: Boolean, onPick: (String) -> Unit) {
    val content = (if (wide) kind.text else kind.round) ?: return
    Box(Modifier.liquidPress(RoundedCornerShape(16.dp)) { onPick(kind.id) }.padding(2.dp)) { content(LockLive.sample()) }
}

/** The gallery that opens when slot [index] is tapped in edit mode: pick one widget for that slot. */
@Composable
internal fun LockWidgetStockSheet(index: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    remember(context) { LockWidgetSlotsPrefs.init(context) }
    val slots by LockWidgetSlotsPrefs.state.collectAsState()
    remember(context) { SmithStore.init(context) }
    val smithDesigns by SmithStore.designs.collectAsState()
    val adding = index == slots.size && slotAreas(slots) < LOCK_SLOT_AREAS
    val slot = slots.getOrNull(index) ?: if (adding) LockSlot(false) else null
    val oldWidth = if (adding) 0 else slot?.width ?: 0
    if (slot == null) { LaunchedEffect(Unit) { onClose() }; return }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)).pointerInput(Unit) { detectTapGestures { onClose() } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.pointerInput(Unit) { detectTapGestures { } }
                .fillMaxWidth().padding(6.dp)
                .liquidMorphIn().lockTile(RoundedCornerShape(36.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                T("Widget", 22, modifier = Modifier.weight(1f))
                T("Tutup", 14, modifier = Modifier.liquidPress(RoundedCornerShape(50)) { onClose() }.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 16.dp, vertical = 8.dp))
            }
            T("Semua widget jadi satu. Ukuran slot otomatis mengikuti pilihanmu.", 11, alpha = 0.55f, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                if (slot.kind.isNotEmpty()) {
                    T("Kosongkan", 13, modifier = Modifier.liquidPress(RoundedCornerShape(50)) {
                        LockWidgetSlotsPrefs.update(context) { setSlotKind(it, index, "") }
                    }.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 14.dp, vertical = 7.dp))
                }
                if (!adding) T("Hapus slot", 13, modifier = Modifier.liquidPress(RoundedCornerShape(50)) {
                    LockWidgetSlotsPrefs.update(context) { removeSlot(it, index) }
                    onClose()
                }.clip(RoundedCornerShape(50)).background(Color(0x55FF453A)).padding(horizontal = 14.dp, vertical = 7.dp))
            }
            remember(context) { LockWidgetLook.init(context) }
            LockWidgetLookPanel()
            if (!adding) {
                var sizes by remember { androidx.compose.runtime.mutableStateOf(false) }
                T(if (sizes) "Ukuran ▴" else "Ukuran ▾", 14, modifier = Modifier.clickable { sizes = !sizes }.padding(vertical = 8.dp))
                if (sizes) LOCK_SIZES.indices.chunked(5).forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                        line.forEach { n ->
                            val (w, h) = LOCK_SIZES[n]
                            val fits = slotAreas(slots) - slot.width + w <= LOCK_SLOT_AREAS
                            T("${w}×${(h - 72) / 38 + 1}", 13, alpha = if (fits) 1f else 0.3f, modifier = Modifier.clickable(enabled = fits) {
                                LockWidgetSlotsPrefs.update(context) { l -> l.mapIndexed { i, v -> if (i == index) v.copy(size = n) else v } }
                            }.background(Color.White.copy(alpha = if (slot.size == n) 0.3f else 0.12f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
            }
            val apps = remember { installedWidgetApps(context) }
            val sample = remember { LockLive.sample() }
            // Three separate sections, each a 4-column grid: round = 1 column, rectangle = 2 columns.
            val sections = remember(smithDesigns, apps) {
                listOf(
                    "Smith" to smithDesigns.map { it.id to it.wide },
                    "Aplikasi" to apps.map { APP_KIND + it to false },
                    "Widget" to KindList.flatMap { k -> listOfNotNull(k.round?.let { k.id to false }, k.text?.let { k.id to true }) },
                ).filter { it.second.isNotEmpty() }.map { (title, list) -> title to packRows(list) }
            }
            // HOISLY-FAST-PICKER: a LAZY list. Before, every widget of every section (dozens of live previews) was composed in the
            // same frame before the sheet could appear, which looked like a crash. Now only the rows on screen are built.
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 540.dp), verticalArrangement = Arrangement.spacedBy(8.dp), flingBehavior = rememberIosFling()) {
                sections.forEach { (title, rows) ->
                    item(key = "h_$title") { T(title, 13, modifier = Modifier.padding(top = 6.dp)) }
                    items(rows.size, key = { "r_${title}_$it" }) { ri ->
                        val row = rows[ri]
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { (id, wide) ->
                                val span = if (wide) 2 else 1
                                val fits = slotAreas(slots) - oldWidth + span <= LOCK_SLOT_AREAS
                                val shape = RoundedCornerShape(18.dp)
                                BoxWithConstraints(
                                    Modifier.weight(span.toFloat()).height(80.dp).graphicsLayer { alpha = if (fits) 1f else 0.3f }
                                        .liquidPress(shape) {
                                            if (fits) {
                                                LockWidgetSlotsPrefs.update(context) { list ->
                                                    if (adding) list + LockSlot(wide, id) else list.mapIndexed { i, v -> if (i == index) LockSlot(wide, id) else v }
                                                }
                                                onClose()
                                            }
                                        }
                                        .clip(shape).background(Color.White.copy(alpha = 0.10f)).ccEdge(shape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val design = if (wide) 200.dp else 64.dp
                                    val k = ((maxWidth - 6.dp) / design).coerceAtMost(1f)
                                    val smith = smithDesigns.firstOrNull { it.id == id }
                                    Box(Modifier.requiredWidth(design).graphicsLayer { scaleX = k; scaleY = k }, contentAlignment = Alignment.Center) {
                                        when {
                                            isAppKind(id) -> LockAppGlyph(id.removePrefix(APP_KIND))
                                            smith != null -> SmithWidgetView(smith, sample, if (wide) Modifier.fillMaxWidth().height(SMITH_HEIGHT_DP.dp) else Modifier.size(SMITH_ROUND_DP.dp))
                                            else -> (if (wide) Kinds[id]?.text else Kinds[id]?.round)?.invoke(sample)
                                        }
                                    }
                                }
                            }
                            val rest = LOCK_SLOT_AREAS - row.sumOf { if (it.second) 2 else 1 }
                            if (rest > 0) Spacer(Modifier.weight(rest.toFloat()))
                        }
                    }
                }
                item(key = "perm") { Column {
                    T("Keterangan izin", 12)
                    T("Activity: izin aktivitas fisik", 11, alpha = 0.55f)
                    T("Calendar: izin kalender", 11, alpha = 0.55f)
                    T("Cuaca, UV, udara, matahari: lokasi / kota", 11, alpha = 0.55f)
                } }
                item(key = "smith") { T(
                    "Buat widget Smith baru", 13,
                    modifier = Modifier.liquidPress(RoundedCornerShape(50)) {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(context, com.hoisly.launcher.SettingsActivity::class.java)
                                    .putExtra(com.hoisly.launcher.SettingsActivity.EXTRA_ROUTE, com.hoisly.launcher.SettingsActivity.ROUTE_SMITH)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 14.dp, vertical = 7.dp),
                ) }
                item(key = "end") { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}

// ------------------------------------------------------------------ the layers button + its menus (edit mode)

/**
 * The layers button of the edit mode and what it opens: a small menu with "Depth Effect" and "Slot Widget"; "Slot Widget" opens
 * the tile with the two slot sizes (round = 1 area, rectangle = 2 areas). Adding a size only creates an EMPTY slot.
 * The button ALWAYS sits at the same place (fixed distance above the bottom of the screen), with or without slots.
 */
/** Fixed distance of the layers button above the bottom of the screen. */
private val LAYERS_BUTTON_FROM_BOTTOM = 380.dp

@Composable
internal fun LockLayersLayer(depthOn: Boolean, depthBusy: Boolean, depthFailed: Boolean, depthError: String, onDepth: () -> Unit, show3d: Boolean = true) {
    val context = LocalContext.current
    remember(context) { LockWidgetSlotsPrefs.init(context) }
    val slots by LockWidgetSlotsPrefs.state.collectAsState()
    var step by remember { mutableStateOf(0) } // 0 = closed, 1 = menu, 2 = slot sizes
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val y = maxHeight - LAYERS_BUTTON_FROM_BOTTOM
        if (step != 0) {
            Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { step = 0 })
        }
        Box(
            Modifier.align(Alignment.TopStart).offset(x = 26.dp, y = y).size(56.dp)
                .liquidPress(CircleShape) { step = if (step == 0) 1 else 0 }
                .glass(CircleShape, profile = GlassProfile.SmallButton),
            contentAlignment = Alignment.Center,
        ) { Ico(Icons.Rounded.Layers, 30.dp, scale = 1f) }
        if (show3d) Box(
            Modifier.align(Alignment.TopEnd).offset(x = (-26).dp, y = y).size(56.dp)
                .liquidPress(CircleShape) { Lock3d.toggle(context) }
                .glass(CircleShape, profile = GlassProfile.SmallButton),
            contentAlignment = Alignment.Center,
        ) { Lock3d.Icon() }
        if (step == 1) {
            Column(
                Modifier.align(Alignment.TopStart).offset(x = 20.dp, y = (y - 150.dp).coerceAtLeast(70.dp)).width(290.dp)
                    .liquidMorphIn().lockTile(RoundedCornerShape(34.dp)).padding(vertical = 8.dp),
            ) {
                val progress by LockSubjectCutout.status.collectAsState()
                val depthNote = when {
                    depthBusy -> progress.ifBlank { "Memproses…" }
                    depthFailed -> if (depthError.isBlank()) "Gagal, ketuk lagi" else "Gagal: $depthError"
                    else -> null
                }
                TileRow(Icons.Rounded.BlurOn, "Depth Effect", checked = depthOn && !depthBusy, note = depthNote) { onDepth(); if (!depthBusy) step = 0 }
            }
        }
    }
}

/** One row of an editor tile, like the Home Screen menu: white icon on the left, white text. Swells when pressed. */
@Composable
private fun TileRow(icon: ImageVector, label: String, checked: Boolean = false, note: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().liquidPress(RoundedCornerShape(26.dp), onClick = onClick).padding(horizontal = 22.dp, vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ico(icon, 26.dp, scale = 1f)
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            T(label, 19)
            if (note != null) T(note, 11, alpha = 0.6f)
        }
        if (checked) Ico(Icons.Rounded.Check, 20.dp, scale = 1f)
    }
}
