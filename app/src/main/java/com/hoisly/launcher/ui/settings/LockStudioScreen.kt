package com.hoisly.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.lockscreen.GlassClock
import com.hoisly.launcher.lockscreen.LOCK_SLOT_AREAS
import com.hoisly.launcher.lockscreen.LockLive
import com.hoisly.launcher.lockscreen.LockPreset
import com.hoisly.launcher.lockscreen.LockScreenPreferences
import com.hoisly.launcher.lockscreen.LockSlotsBlock
import com.hoisly.launcher.lockscreen.LockWidgetSlotsPrefs
import com.hoisly.launcher.lockscreen.SMITH_CLOCK_DECOR_ID
import com.hoisly.launcher.lockscreen.SMITH_CLOCK_DECOR_RATIO
import com.hoisly.launcher.lockscreen.SMITH_WIDE_DP
import com.hoisly.launcher.lockscreen.SlotLayout
import com.hoisly.launcher.lockscreen.SmithDate
import com.hoisly.launcher.lockscreen.SmithDateTokens
import com.hoisly.launcher.lockscreen.SmithDesign
import com.hoisly.launcher.lockscreen.SmithElement
import com.hoisly.launcher.lockscreen.SmithLiveTokens
import com.hoisly.launcher.lockscreen.SmithSources
import com.hoisly.launcher.lockscreen.SmithStickers
import com.hoisly.launcher.lockscreen.SmithStore
import com.hoisly.launcher.lockscreen.SmithWidgetView
import com.hoisly.launcher.lockscreen.addSlot
import com.hoisly.launcher.lockscreen.lockLiveKinds
import com.hoisly.launcher.lockscreen.rememberLockLive
import com.hoisly.launcher.lockscreen.rememberLockScreenWallpaper
import com.hoisly.launcher.lockscreen.rememberSmithDate
import com.hoisly.launcher.lockscreen.setSlotKind
import com.hoisly.launcher.lockscreen.smithColor
import com.hoisly.launcher.lockscreen.smithDateText
import com.hoisly.launcher.lockscreen.smithFontFamily
import com.hoisly.launcher.lockscreen.smithResolve
import com.hoisly.launcher.lockscreen.smithStickerHome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

/*
 * v140 - STUDIO LOCKSCREEN (Pengaturan > Lock Screen > Studio Lockscreen).
 *
 * One page to build everything on a live lock-screen preview:
 *  - TOP (pinned, never scrolls, never covered): the lock screen drawn at its reference size (390 x 844 dp) and scaled to fit.
 *    Real wallpaper, real date / clock, real widget slots with live data. Tap an element to select it, drag to move it.
 *  - BOTTOM (the only part that scrolls): categories side by side (Stiker, Teks, Bentuk, Gambar, Data, Widget, Tanggal, Atur).
 *    Every item is shown as the real drawing, tap = it appears in the preview at once. No limits on how many elements.
 *
 * Everything is saved straight into SmithStore (same data the lock screen reads), so there is nothing to "apply".
 * Written by hand, NOT compiled here (no Gradle / Android in this environment).
 */

private const val REF_W = 390f
private const val REF_H = 844f
private const val DECOR = SMITH_CLOCK_DECOR_ID
private val Blue = Color(0xFF0A84FF)

private val StudioColors = listOf(
    0xFFFFFFFFL, 0xFFFF8FB8L, 0xFFFFB3C7L, 0xFFFF453AL, 0xFFFF9F0AL, 0xFFFFD60AL, 0xFF30D158L,
    0xFF64D2FFL, 0xFF0A84FFL, 0xFFBF5AF2L, 0xFFC9B6FFL, 0xFF8E8E93L, 0xFF000000L,
)

private enum class StudioTab(val label: String) {
    STICKER("Stiker"), TEXT("Teks"), SHAPE("Bentuk"), PHOTO("Gambar"), DATA("Data"), WIDGET("Widget"), DATE("Tanggal"), EDIT("Atur"),
}

private fun emptyDecor() = SmithDesign(id = DECOR, name = "Riasan jam", wide = true, bgAlpha = 0f, elements = emptyList())

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LockStudioScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    remember(context) { SmithStore.init(context); LockScreenPreferences.init(context) }
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()

    val prefs by LockScreenPreferences.state.collectAsState()
    val preset = LockPreset.from(prefs.preset)
    remember(preset) { LockWidgetSlotsPrefs.select(context, preset.id) }
    val slots by LockWidgetSlotsPrefs.state.collectAsState()
    val allDesigns by SmithStore.designs.collectAsState()
    val smithDate = rememberSmithDate()
    val wallpaper by rememberLockScreenWallpaper()
    val live = rememberLockLive(remember(slots, allDesigns) { lockLiveKinds(context, slots) })
    val sampleLive = remember { LockLive.sample() }

    var targetId by remember { mutableStateOf(DECOR) }
    var selectedEl by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf(StudioTab.STICKER) }
    var lastColor by remember { mutableStateOf(0xFFFF8FB8L) }
    var note by remember { mutableStateOf("") }
    var replaceImage by remember { mutableStateOf(false) }

    val decor = allDesigns.firstOrNull { it.id == DECOR } ?: emptyDecor()
    val widgets = allDesigns.filter { it.id != DECOR }
    val target = if (targetId == DECOR) decor else (allDesigns.firstOrNull { it.id == targetId } ?: decor)
    val isDecor = target.id == DECOR
    val selected = target.elements.firstOrNull { it.id == selectedEl }

    fun current(id: String): SmithDesign? = if (id == DECOR) (SmithStore.find(DECOR) ?: emptyDecor()) else SmithStore.find(id)
    fun mutate(id: String, f: (SmithDesign) -> SmithDesign) { val d = current(id) ?: return; SmithStore.save(context, f(d)) }
    fun addElement(e: SmithElement) { mutate(target.id) { it.copy(elements = it.elements + e) }; selectedEl = e.id }
    fun updateEl(e: SmithElement) { mutate(target.id) { d -> d.copy(elements = d.elements.map { if (it.id == e.id) e else it }) } }
    fun newId() = SmithStore.newElementId()

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val name = withContext(Dispatchers.IO) { SmithStore.importImage(context, uri) }
            if (name != null) {
                val sel = selected
                if (replaceImage && sel != null && sel.type == "image") updateEl(sel.copy(text = name))
                else addElement(SmithElement(id = newId(), type = "image", text = name, size = if (isDecor) 90f else 40f, style = 0))
            }
        }
    }

    fun createWidget(wide: Boolean) {
        val before = LockWidgetSlotsPrefs.state.value
        if (addSlot(before, wide) == null) { note = "Slot penuh (maks $LOCK_SLOT_AREAS area). Hapus satu widget dulu."; return }
        val d = SmithDesign(
            id = SmithStore.newId(wide), name = if (wide) "Widget teks" else "Widget bulat", wide = wide,
            corner = if (wide) 24f else 32f, elements = emptyList(),
        )
        SmithStore.save(context, d)
        LockWidgetSlotsPrefs.update(context) { list ->
            val added = addSlot(list, wide) ?: return@update list
            setSlotKind(added, added.lastIndex, d.id)
        }
        targetId = d.id; selectedEl = null; note = ""
        tab = StudioTab.TEXT
    }

    fun deleteWidget(id: String) {
        LockWidgetSlotsPrefs.update(context) { list -> list.filter { it.kind != id } }
        SmithStore.delete(context, id)
        targetId = DECOR; selectedEl = null
    }

    val screenH = LocalConfiguration.current.screenHeightDp
    val previewH = (screenH * 0.47f).dp

    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().imePadding()) {
        // ---------------------------------------------------------------- top bar (fixed)
        Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Text("Studio Lockscreen", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
        }

        // ---------------------------------------------------------------- PINNED preview (a sibling of the scrolling panel: nothing can cover it)
        Box(Modifier.fillMaxWidth().height(previewH), contentAlignment = Alignment.Center) {
            StudioPreview(
                heightDp = previewH, decor = decor, designs = allDesigns, slots = slots,
                layout = if (preset == LockPreset.HOISLY_2) SlotLayout.GRID2 else SlotLayout.ROW,
                date = smithDate, clockBrightness = prefs.clockBrightness, wallpaper = wallpaper, live = live,
                targetId = target.id, selectedId = selectedEl,
                onTarget = { if (it != targetId) { targetId = it; selectedEl = null } },
                onSelect = { selectedEl = it },
                onMove = { designId, elId, dx, dy ->
                    mutate(designId) { d ->
                        d.copy(elements = d.elements.map {
                            if (it.id == elId) it.copy(x = (it.x + dx).coerceIn(0f, 1f), y = (it.y + dy).coerceIn(0f, 1f)) else it
                        })
                    }
                },
            )
        }

        // ---------------------------------------------------------------- panel (the ONLY scrolling part)
        Column(
            Modifier.fillMaxWidth().weight(1f)
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .background(Color(0xFF1C1C1E)),
        ) {
            // what the next tap edits: the clock, or one of the widgets
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Edit:", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
                StudioChip("Jam", target.id == DECOR) { targetId = DECOR; selectedEl = null }
                widgets.forEach { w -> StudioChip(w.name.ifBlank { "Widget" }, target.id == w.id) { targetId = w.id; selectedEl = null } }
                StudioChip("＋ Bulat", false) { createWidget(false) }
                StudioChip("＋ Teks", false) { createWidget(true) }
            }
            // categories side by side
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StudioTab.values().forEach { t -> StudioChip(t.label, tab == t) { tab = t } }
            }
            if (note.isNotEmpty()) Text(note, color = Color(0xFFFFB340), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))

            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                    .navigationBarsPadding().padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                when (tab) {
                    StudioTab.STICKER -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmithStickers.forEachIndexed { i, st ->
                            StudioTile(st.first, onClick = {
                                val (hx, hy, hs) = smithStickerHome(i, isDecor)
                                addElement(SmithElement(id = newId(), type = "sticker", style = i, x = hx, y = hy, size = hs, color = lastColor))
                            }) { Thumb(SmithElement(id = "t", type = "sticker", style = i, size = 40f, color = lastColor), sampleLive) }
                        }
                    }
                    StudioTab.TEXT -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Hoisly", "Sans", "Mono", "Serif", "Script").forEachIndexed { i, name ->
                            StudioTile(name, onClick = {
                                addElement(SmithElement(id = newId(), type = "text", text = "Ketik di sini", style = i, size = if (isDecor) 26f else 16f, color = lastColor))
                            }) { Text("Aa", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = smithFontFamily(i)) }
                        }
                    }
                    StudioTab.SHAPE -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Sudut bulat", "Pil / oval", "Kotak").forEachIndexed { i, name ->
                            StudioTile(name, onClick = {
                                addElement(SmithElement(id = newId(), type = "shape", style = i, size = if (isDecor) 120f else 40f, sizeB = if (isDecor) 60f else 20f, alpha = 0.5f, color = lastColor))
                            }) { Thumb(SmithElement(id = "t", type = "shape", style = i, size = 40f, sizeB = 24f, alpha = 0.8f, color = lastColor), sampleLive) }
                        }
                    }
                    StudioTab.PHOTO -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioTile("Dari galeri", onClick = { replaceImage = false; pickImage.launch("image/*") }) {
                            Text("＋", color = Color.White, fontSize = 30.sp)
                        }
                    }
                    StudioTab.DATA -> {
                        if (isDecor) Text("Data live dipasang di widget. Pilih widget di baris \"Edit\" atau buat widget baru.", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
                        else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Cincin", "Gauge", "Cincin + bulat").forEachIndexed { i, name ->
                                StudioTile(name, onClick = { addElement(SmithElement(id = newId(), type = "ring", style = i, size = 40f, sizeB = 4f, color = lastColor)) }) {
                                    Thumb(SmithElement(id = "t", type = "ring", style = i, size = 40f, sizeB = 4f, color = lastColor), sampleLive)
                                }
                            }
                            StudioTile("Bar", onClick = { addElement(SmithElement(id = newId(), type = "bar", size = 60f, sizeB = 6f, color = lastColor)) }) {
                                Thumb(SmithElement(id = "t", type = "bar", size = 44f, sizeB = 7f, color = lastColor), sampleLive)
                            }
                            SmithLiveTokens.forEach { (tok, label) ->
                                StudioTile(label, onClick = { addElement(SmithElement(id = newId(), type = "text", text = "{$tok}", size = 16f, color = lastColor)) }) {
                                    Text(smithResolve("{$tok}", sampleLive.nowMillis, sampleLive).ifBlank { "·" }, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                            SmithDateTokens.take(6).forEach { (tok, label) ->
                                StudioTile(label, onClick = { addElement(SmithElement(id = newId(), type = "text", text = "{$tok}", size = 16f, color = lastColor)) }) {
                                    Text(smithResolve("{$tok}", System.currentTimeMillis(), null), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                    StudioTab.WIDGET -> {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudioTile("＋ Bulat", onClick = { createWidget(false) }) { Text("＋", color = Color.White, fontSize = 30.sp) }
                            StudioTile("＋ Teks", onClick = { createWidget(true) }) { Text("＋", color = Color.White, fontSize = 30.sp) }
                            widgets.forEach { w ->
                                StudioTile(w.name.ifBlank { "Widget" }, selected = target.id == w.id, onClick = { targetId = w.id; selectedEl = null }) {
                                    val unit = if (w.wide) 0.32f else 0.8f
                                    SmithWidgetView(w, sampleLive, Modifier.size(if (w.wide) 52.dp else 52.dp, 52.dp * (if (w.wide) 0.388f else 1f)), unit = unit)
                                }
                            }
                        }
                        if (!isDecor) {
                            Spacer(Modifier.height(14.dp))
                            StudioLabel("Widget terpilih: ${target.name}")
                            OutlinedTextField(
                                value = target.name, onValueChange = { v -> mutate(target.id) { it.copy(name = v.take(24)) } },
                                label = { Text("Nama") }, singleLine = true, textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            StudioSlider("Latar (0 = tanpa latar)", target.bgAlpha, 0f..0.8f, "${(target.bgAlpha * 100).roundToInt()}%") { v -> mutate(target.id) { it.copy(bgAlpha = v) } }
                            StudioSlider("Sudut latar", target.corner, 0f..60f, "${target.corner.roundToInt()} dp") { v -> mutate(target.id) { it.copy(corner = v) } }
                            StudioPalette(target.bgColor) { c -> mutate(target.id) { it.copy(bgColor = c) } }
                            Spacer(Modifier.height(8.dp))
                            StudioChip("Hapus widget ini", false, danger = true) { deleteWidget(target.id) }
                        }
                    }
                    StudioTab.DATE -> {
                        StudioLabel("Template tanggal di atas jam (pilih satu, tampil di preview)")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudioTile("Bawaan", selected = !smithDate.enabled, onClick = { SmithStore.setDate(context, smithDate.copy(enabled = false)) }) {
                                Text(SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date()), color = Color.White, fontSize = 11.sp, maxLines = 1)
                            }
                            listOf("{EEEE}, {d} {MMM}", "{EEE} {d}", "{d} {MMMM} {yyyy}", "{HH:mm} · {EEEE}", "{EEEE}\n{d} {MMMM}").forEach { tpl ->
                                StudioTile("", selected = smithDate.enabled && smithDate.template == tpl, onClick = {
                                    SmithStore.setDate(context, smithDate.copy(enabled = true, template = tpl))
                                }) {
                                    Text(smithResolve(tpl, System.currentTimeMillis(), null), color = Color.White, fontSize = 11.sp, maxLines = 2, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = smithDate.template, onValueChange = { SmithStore.setDate(context, smithDate.copy(enabled = true, template = it)) },
                            label = { Text("Template sendiri (emoji ketik sendiri, {EEEE} {d} {MMM})") }, textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        StudioSlider("Ukuran", smithDate.size, 12f..60f, "${smithDate.size.roundToInt()} sp") { SmithStore.setDate(context, smithDate.copy(enabled = true, size = it)) }
                        StudioSlider("Transparansi", smithDate.alpha, 0.2f..1f, "${(smithDate.alpha * 100).roundToInt()}%") { SmithStore.setDate(context, smithDate.copy(enabled = true, alpha = it)) }
                        StudioPalette(if (smithDate.color == 0L) 0xFFFFFFFFL else smithDate.color) { SmithStore.setDate(context, smithDate.copy(enabled = true, color = it)) }
                    }
                    StudioTab.EDIT -> {
                        val sel = selected
                        if (sel == null) {
                            Text("Ketuk sebuah elemen di preview untuk memilihnya, lalu atur di sini. Geser langsung di preview untuk memindahkan.", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
                        } else {
                            ElementEditor(
                                sel = sel, decor = isDecor, onChange = { updateEl(it); if (it.color != sel.color) lastColor = it.color },
                                onReplaceImage = { replaceImage = true; pickImage.launch("image/*") },
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                StudioChip("Pusatkan", false) { updateEl(sel.copy(x = 0.5f, y = 0.5f)) }
                                StudioChip("Duplikat", false) {
                                    addElement(sel.copy(id = newId(), x = (sel.x + 0.06f).coerceAtMost(1f), y = (sel.y + 0.06f).coerceAtMost(1f)))
                                }
                                StudioChip("Hapus elemen", false, danger = true) {
                                    mutate(target.id) { d -> d.copy(elements = d.elements.filterNot { it.id == sel.id }) }
                                    selectedEl = null
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ preview

@Composable
private fun StudioPreview(
    heightDp: Dp, decor: SmithDesign, designs: List<SmithDesign>, slots: List<com.hoisly.launcher.lockscreen.LockSlot>, layout: SlotLayout,
    date: SmithDate, clockBrightness: Float, wallpaper: androidx.compose.ui.graphics.ImageBitmap?, live: LockLive,
    targetId: String, selectedId: String?,
    onTarget: (String) -> Unit, onSelect: (String?) -> Unit, onMove: (String, String, Float, Float) -> Unit,
) {
    val s = heightDp.value / REF_H
    val frame = RoundedCornerShape((38f * s).dp)
    Box(Modifier.size((REF_W * s).dp, heightDp).clip(frame).border(1.5.dp, Color.White.copy(alpha = 0.25f), frame)) {
        Box(
            Modifier
                .layout { m, _ ->
                    val w = (REF_W * density).roundToInt(); val h = (REF_H * density).roundToInt()
                    val p = m.measure(Constraints.fixed(w, h))
                    layout((w * s).roundToInt(), (h * s).roundToInt()) { p.place(0, 0) }
                }
                .graphicsLayer { scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0f, 0f) },
        ) {
            PreviewContent(decor, designs, slots, layout, date, clockBrightness, wallpaper, live, s, targetId, selectedId, onTarget, onSelect, onMove)
        }
    }
}

@Composable
private fun PreviewContent(
    decor: SmithDesign, designs: List<SmithDesign>, slots: List<com.hoisly.launcher.lockscreen.LockSlot>, layout: SlotLayout,
    date: SmithDate, clockBrightness: Float, wallpaper: androidx.compose.ui.graphics.ImageBitmap?, live: LockLive, scale: Float,
    targetId: String, selectedId: String?,
    onTarget: (String) -> Unit, onSelect: (String?) -> Unit, onMove: (String, String, Float, Float) -> Unit,
) {
    val now by produceState(System.currentTimeMillis()) { while (true) { value = System.currentTimeMillis(); delay(10_000) } }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (wallpaper != null) Image(wallpaper, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF4B3A7A), Color(0xFF14122A)))))
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.10f)))

        Column(Modifier.fillMaxSize().padding(top = 64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // date
            val dateText = if (date.enabled) smithDateText(date, now) else SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(Date(now)).replaceFirstChar { it.titlecase() }
            val dateSize = if (date.enabled) date.size else 20f
            Text(
                dateText, fontSize = dateSize.sp,
                fontWeight = if (!date.enabled || date.bold) FontWeight.Bold else FontWeight.Normal,
                color = (if (date.enabled && date.color != 0L) smithColor(date.color) else Color.White).copy(alpha = if (date.enabled) date.alpha else 0.74f),
            )
            // clock + the user's decoration (the clock box is the decoration canvas)
            Box(Modifier.fillMaxWidth().height((REF_W * SMITH_CLOCK_DECOR_RATIO).dp)) {
                GlassClock(
                    SimpleDateFormat("H:mm", Locale.getDefault()).format(Date(now)), clockBrightness,
                    Modifier.fillMaxSize().padding(vertical = 8.dp),
                )
                SmithWidgetView(decor, live, Modifier.matchParentSize(), unit = REF_W / SMITH_WIDE_DP)
                EditLayer(
                    design = decor, unit = REF_W / SMITH_WIDE_DP, isTarget = targetId == DECOR, selectedId = selectedId,
                    onTarget = { onTarget(DECOR) }, onSelect = onSelect, onMove = { id, dx, dy -> onMove(DECOR, id, dx, dy) },
                    modifier = Modifier.matchParentSize(),
                )
            }
            Spacer(Modifier.height(10.dp))
            // widget slots: drawn by the real slot block; editing layers sit on top of each Smith widget
            var containerRoot by remember { mutableStateOf(Offset.Zero) }
            var rects by remember { mutableStateOf<List<Rect>>(emptyList()) }
            Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).onGloballyPositioned { containerRoot = it.positionInRoot() }) {
                LockSlotsBlock(slots, live, layout, false, { r -> if (r != rects) rects = r }, Modifier.fillMaxWidth())
                val density = LocalDensity.current
                slots.forEachIndexed { i, slot ->
                    val r = rects.getOrNull(i)
                    val d = designs.firstOrNull { it.id == slot.kind && it.id != DECOR }
                    if (r != null && d != null) {
                        val lx = (r.left - containerRoot.x) / scale
                        val ly = (r.top - containerRoot.y) / scale
                        EditLayer(
                            design = d, unit = 1f, isTarget = targetId == d.id, selectedId = selectedId,
                            onTarget = { onTarget(d.id) }, onSelect = onSelect, onMove = { id, dx, dy -> onMove(d.id, id, dx, dy) },
                            modifier = Modifier
                                .offset { IntOffset(lx.roundToInt(), ly.roundToInt()) }
                                .size(with(density) { (r.width / scale).toDp() }, with(density) { (r.height / scale).toDp() }),
                        )
                    }
                }
            }
        }
        // home bar
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).size(134.dp, 5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.7f)))
    }
}

/** Transparent touch layer over one editable canvas: tap = make it the target and pick the nearest element, drag = move the picked element. */
@Composable
private fun EditLayer(
    design: SmithDesign, unit: Float, isTarget: Boolean, selectedId: String?,
    onTarget: () -> Unit, onSelect: (String?) -> Unit, onMove: (String, Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var box by remember { mutableStateOf(IntSize.Zero) }
    val d by rememberUpdatedState(design)
    val sel by rememberUpdatedState(selectedId)
    val tgt by rememberUpdatedState(isTarget)
    val onTargetS by rememberUpdatedState(onTarget)
    val onSelectS by rememberUpdatedState(onSelect)
    val onMoveS by rememberUpdatedState(onMove)

    fun nearest(off: Offset): String? {
        val b = box
        if (b.width == 0 || b.height == 0) return null
        return d.elements.minByOrNull { hypot(it.x * b.width - off.x, it.y * b.height - off.y) }?.id
    }

    Box(
        modifier
            .onSizeChanged { box = it }
            .pointerInput(Unit) {
                detectTapGestures { off -> onTargetS(); onSelectS(nearest(off)) }
            }
            .pointerInput(Unit) {
                var dragId: String? = null
                detectDragGestures(
                    onDragStart = { off -> onTargetS(); dragId = nearest(off) ?: sel; dragId?.let { onSelectS(it) } },
                    onDragEnd = { dragId = null }, onDragCancel = { dragId = null },
                ) { change, drag ->
                    change.consume()
                    val b = box
                    val id = dragId ?: return@detectDragGestures
                    if (b.width == 0 || b.height == 0) return@detectDragGestures
                    onMoveS(id, drag.x / b.width, drag.y / b.height)
                }
            },
    ) {
        if (isTarget) Canvas(Modifier.matchParentSize()) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
            drawRoundRect(Blue.copy(alpha = 0.9f), style = Stroke(width = 2.5f, pathEffect = dash), cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f, 14f))
            val e = design.elements.firstOrNull { it.id == selectedId }
            if (e != null) {
                val c = Offset(e.x * size.width, e.y * size.height)
                val r = (e.size * unit * density * 0.55f).coerceIn(22f * density / 2f, 140f * density)
                drawCircle(Blue, radius = r, center = c, style = Stroke(width = 2.5f, pathEffect = dash))
                drawCircle(Blue, radius = 4f * density / 2f, center = c)
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ element editor

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ElementEditor(sel: SmithElement, decor: Boolean, onChange: (SmithElement) -> Unit, onReplaceImage: () -> Unit) {
    when (sel.type) {
        "text" -> {
            OutlinedTextField(
                value = sel.text, onValueChange = { onChange(sel.copy(text = it)) }, label = { Text("Teks (boleh {token} live)") }, maxLines = 4,
                textStyle = TextStyle(color = Color.White, fontSize = 15.sp), modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Hoisly", "Sans", "Mono", "Serif", "Script").forEachIndexed { i, n -> StudioChip(n, sel.style == i) { onChange(sel.copy(style = i)) } }
                StudioChip("Tebal", sel.bold) { onChange(sel.copy(bold = !sel.bold)) }
            }
            StudioSlider("Ukuran", sel.size, 8f..(if (decor) 240f else 120f), "${sel.size.roundToInt()} sp") { onChange(sel.copy(size = it)) }
        }
        "ring" -> {
            SourceChips(sel, onChange)
            StudioSlider("Ukuran", sel.size, 16f..300f, "${sel.size.roundToInt()} dp") { onChange(sel.copy(size = it)) }
            StudioSlider("Tebal garis", sel.sizeB, 2f..30f, "${sel.sizeB.roundToInt()} dp") { onChange(sel.copy(sizeB = it)) }
        }
        "bar" -> {
            SourceChips(sel, onChange)
            StudioSlider("Panjang", sel.size, 16f..400f, "${sel.size.roundToInt()} dp") { onChange(sel.copy(size = it)) }
            StudioSlider("Tebal", sel.sizeB, 2f..60f, "${sel.sizeB.roundToInt()} dp") { onChange(sel.copy(sizeB = it)) }
        }
        "shape" -> {
            StudioSlider("Lebar", sel.size, 4f..400f, "${sel.size.roundToInt()} dp") { onChange(sel.copy(size = it)) }
            StudioSlider("Tinggi", sel.sizeB, 4f..300f, "${sel.sizeB.roundToInt()} dp") { onChange(sel.copy(sizeB = it)) }
        }
        "image" -> {
            StudioChip("Ganti gambar", false) { onReplaceImage() }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Polos", "Bulat", "Sudut").forEachIndexed { i, n -> StudioChip(n, sel.style == i) { onChange(sel.copy(style = i)) } }
            }
            StudioSlider("Ukuran", sel.size, 12f..400f, "${sel.size.roundToInt()} dp") { onChange(sel.copy(size = it)) }
        }
        else -> StudioSlider("Ukuran", sel.size, 12f..400f, "${sel.size.roundToInt()} dp") { onChange(sel.copy(size = it)) }
    }
    StudioSlider("Transparansi", sel.alpha, 0.05f..1f, "${(sel.alpha * 100).roundToInt()}%") { onChange(sel.copy(alpha = it)) }
    StudioSlider("Putar", sel.rotation, -180f..180f, "${sel.rotation.roundToInt()}°") { onChange(sel.copy(rotation = it)) }
    if (sel.type != "image") StudioPalette(sel.color) { onChange(sel.copy(color = it)) }
}

@Composable
private fun SourceChips(sel: SmithElement, onChange: (SmithElement) -> Unit) {
    StudioLabel("Isi dari")
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SmithSources.forEach { (id, label) -> StudioChip(label, sel.source == id) { onChange(sel.copy(source = id)) } }
    }
    if (sel.source == "fixed") StudioSlider("Nilai tetap", sel.value, 0f..1f, "${(sel.value * 100).roundToInt()}%") { onChange(sel.copy(value = it)) }
}

// ------------------------------------------------------------------------------------------------ small pieces

@Composable
private fun Thumb(element: SmithElement, live: LockLive, size: Dp = 56.dp) {
    val d = remember(element) {
        SmithDesign(id = "smr_thumb", name = "", wide = false, bgAlpha = 0f, elements = listOf(element.copy(x = 0.5f, y = 0.5f)))
    }
    SmithWidgetView(d, live, Modifier.size(size))
}

@Composable
private fun StudioTile(label: String, selected: Boolean = false, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Column(
        Modifier.width(78.dp).clip(RoundedCornerShape(18.dp))
            .background(if (selected) Blue.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.09f))
            .clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center, content = content)
        if (label.isNotEmpty()) Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun StudioChip(label: String, selected: Boolean, danger: Boolean = false, onClick: () -> Unit) {
    Text(
        label, color = if (danger) Color(0xFFFF453A) else Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(50))
            .background(if (selected) Blue else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick).padding(horizontal = 13.dp, vertical = 7.dp),
    )
}

@Composable
private fun StudioLabel(text: String) {
    Text(text, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
}

@Composable
private fun StudioSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>, text: String, onChange: (Float) -> Unit) {
    SliderRow(
        title = title, value = value.coerceIn(range.start, range.endInclusive), valueText = text,
        onValueChange = onChange, onValueChangeFinished = {}, valueRange = range,
    )
}

@Composable
private fun StudioPalette(color: Long, onChange: (Long) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        StudioColors.forEach { c ->
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(smithColor(c))
                    .border(if (c == color) 3.dp else 1.dp, if (c == color) Blue else Color.White.copy(alpha = 0.4f), CircleShape)
                    .clickable { onChange(c) },
            )
        }
    }
}
