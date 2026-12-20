package com.hoisly.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.lockscreen.LockLive
import com.hoisly.launcher.lockscreen.SMITH_CLOCK_DECOR_ID
import com.hoisly.launcher.lockscreen.SMITH_CLOCK_DECOR_RATIO
import com.hoisly.launcher.lockscreen.SMITH_HEIGHT_DP
import com.hoisly.launcher.lockscreen.SmithStickers
import com.hoisly.launcher.lockscreen.smithStickerHome
import com.hoisly.launcher.lockscreen.SMITH_ROUND_DP
import com.hoisly.launcher.lockscreen.SMITH_WIDE_DP
import com.hoisly.launcher.lockscreen.SmithDate
import com.hoisly.launcher.lockscreen.SmithDateTokens
import com.hoisly.launcher.lockscreen.SmithDesign
import com.hoisly.launcher.lockscreen.SmithElement
import com.hoisly.launcher.lockscreen.SmithLiveTokens
import com.hoisly.launcher.lockscreen.SmithSources
import com.hoisly.launcher.lockscreen.SmithStore
import com.hoisly.launcher.lockscreen.SmithWidgetView
import com.hoisly.launcher.lockscreen.rememberSmithDate
import com.hoisly.launcher.lockscreen.smithColor
import com.hoisly.launcher.lockscreen.smithDateText
import com.hoisly.launcher.lockscreen.smithFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.roundToInt

/*
 * v138 Smith settings (Settings > Lock Screen > Smith).
 *  - Smith Date: the date above the clock as a template with emoji / text and live {tokens}.
 *  - Smith Widgets: freely designed lock-screen widgets (text, emoji, ring, bar, shape, picture); drag the elements in the
 *    preview. They show up in the slot gallery of the lock screen (edit mode > layers button > Slot Widget > tap a slot).
 * Written by hand, not compiled here.
 */

private val SmithPalette = listOf(
    0xFFFFFFFFL, 0xFFFF453AL, 0xFFFF9F0AL, 0xFFFFD60AL, 0xFF30D158L, 0xFF64D2FFL,
    0xFF0A84FFL, 0xFFBF5AF2L, 0xFFFF375FL, 0xFF8E8E93L, 0xFF000000L,
)

private const val PAGE_HOME = "home"
private const val PAGE_DATE = "date"
private const val PAGE_CLOCK = "clock"
private const val PAGE_DESIGN = "d:"

@Composable
fun SmithSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    remember(context) { SmithStore.init(context) }
    val designs by SmithStore.designs.collectAsState()
    var page by rememberSaveable { mutableStateOf(PAGE_HOME) }
    BackHandler(enabled = page != PAGE_HOME) { page = PAGE_HOME }
    val goBack: () -> Unit = { if (page != PAGE_HOME) page = PAGE_HOME else onBack() }
    when {
        page == PAGE_DATE -> SmithDatePage(goBack)
        page == PAGE_CLOCK -> {
            val decor = designs.firstOrNull { it.id == SMITH_CLOCK_DECOR_ID }
                ?: SmithDesign(id = SMITH_CLOCK_DECOR_ID, name = "Riasan jam", wide = true, bgAlpha = 0f, elements = emptyList())
            SmithDesignPage(decor, goBack, decor = true)
        }
        page.startsWith(PAGE_DESIGN) -> {
            val design = designs.firstOrNull { it.id == page.removePrefix(PAGE_DESIGN) }
            if (design == null) LaunchedEffect(Unit) { page = PAGE_HOME } else SmithDesignPage(design, goBack)
        }
        else -> SmithHomePage(designs.filter { it.id != SMITH_CLOCK_DECOR_ID }, onOpenClock = { page = PAGE_CLOCK }, onOpenDate = { page = PAGE_DATE }, onOpenDesign = { page = PAGE_DESIGN + it }, onBack = onBack)
    }
}

// ------------------------------------------------------------------------------------------------ home

@Composable
private fun SmithHomePage(designs: List<SmithDesign>, onOpenClock: () -> Unit, onOpenDate: () -> Unit, onOpenDesign: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val date = rememberSmithDate()
    SettingsPage(title = "Smith", onBack = onBack) {
        item {
            SectionHeader("Riasan jam")
            SettingsCard {
                NavRow(icon = Icons.Rounded.Add, title = "Rias jam layar kunci", onClick = onOpenClock)
            }
            SectionFooter("Pasang kalung, kuping kucing, pita, kacamata, dan stiker lain di atas jam. Tampilan jam tetap sama, kamu yang mendandaninya.")
        }
        item {
            SettingsCard {
                SwitchRow(
                    title = "Tanggal Smith",
                    description = "Tanggal di atas jam pakai templatemu sendiri dan tetap real-time.",
                    checked = date.enabled,
                    onCheckedChange = { SmithStore.setDate(context, date.copy(enabled = it)) },
                )
                NavRow(
                    icon = Icons.Rounded.CalendarToday, title = "Atur tanggal Smith", onClick = onOpenDate,
                    value = smithDateText(date, System.currentTimeMillis()).take(18),
                )
            }
            SectionFooter("Bekerja di layar kunci dan Notification Center.")
        }
        item {
            SectionHeader("Widget Smith")
            SettingsCard {
                designs.forEach { d ->
                    NavRow(
                        icon = Icons.Rounded.Widgets, title = d.name, onClick = { onOpenDesign(d.id) },
                        value = if (d.wide) "2 area" else "1 area",
                    )
                }
                NavRow(icon = Icons.Rounded.Add, title = "Widget bulat baru (1 area)", onClick = {
                    val d = smithStarter(false); SmithStore.save(context, d); onOpenDesign(d.id)
                })
                NavRow(icon = Icons.Rounded.Add, title = "Widget teks baru (2 area)", onClick = {
                    val d = smithStarter(true); SmithStore.save(context, d); onOpenDesign(d.id)
                })
            }
            SectionFooter(
                "Mulai dari kanvas kosong: tambah teks, stiker, bentuk, gambar, atau data (cincin / bar) sesukamu. Geser elemennya di preview.\n\n" +
                    "Cara memasang: layar kunci > ketuk dua kali home bar (mode edit) > tombol layers > Slot Widget > pilih ukuran > ketuk slot > pilih widget Smith.",
            )
        }
    }
}

/** v139: a new widget starts EMPTY (no ring, no text, no emoji): the user builds it from zero. */
private fun smithStarter(wide: Boolean): SmithDesign =
    if (!wide) SmithDesign(id = SmithStore.newId(false), name = "Widget bulat", wide = false, elements = emptyList())
    else SmithDesign(id = SmithStore.newId(true), name = "Widget teks", wide = true, corner = 24f, elements = emptyList())

// ------------------------------------------------------------------------------------------------ date

@Composable
private fun SmithDatePage(onBack: () -> Unit) {
    val context = LocalContext.current
    val saved = rememberSmithDate()
    var draft by remember { mutableStateOf(saved) }
    val latest by rememberUpdatedState(draft)
    LaunchedEffect(draft) { delay(200); SmithStore.setDate(context, draft) }
    DisposableEffect(Unit) { onDispose { SmithStore.setDate(context, latest) } }
    val now = System.currentTimeMillis()
    SettingsPage(title = "Tanggal Smith", onBack = onBack) {
        item {
            SettingsCard {
                SwitchRow(
                    title = "Pakai tanggal Smith", checked = draft.enabled,
                    onCheckedChange = { draft = draft.copy(enabled = it) },
                    description = "OFF = tanggal bawaan Hoisly.",
                )
            }
            SectionHeader("Pratinjau")
            SettingsCard {
                Box(Modifier.fillMaxWidth().padding(vertical = 22.dp), contentAlignment = Alignment.Center) {
                    Text(
                        smithDateText(draft, now), fontSize = draft.size.sp,
                        fontWeight = if (draft.bold) FontWeight.Bold else FontWeight.Normal,
                        color = (if (draft.color != 0L) smithColor(draft.color) else Color.White).copy(alpha = draft.alpha),
                    )
                }
            }
            SectionHeader("Template")
            SettingsCard {
                Column(Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = draft.template, onValueChange = { draft = draft.copy(template = it) },
                        label = { Text("Contoh: {EEEE}, {d} {MMM}  (emoji? ketik sendiri)") },
                        textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SmithChipRow("Tanggal & jam (ketuk untuk menambah)") {
                    SmithDateTokens.forEach { (token, label) ->
                        SmithChip(label) { draft = draft.copy(template = draft.template + "{" + token + "}") }
                    }
                }
                SmithChipRow(null) {
                    SmithChip("Kembalikan template bawaan") { draft = draft.copy(template = SmithDate.DEFAULT_TEMPLATE) }
                }
            }
            SectionFooter(
                "Tulisan biasa tampil apa adanya. Yang di dalam kurung kurawal { } berubah mengikuti waktu, misalnya {EEEE} = hari, " +
                    "{d} = tanggal, {MMMM} = nama bulan, {yyyy} = tahun, {HH:mm} = jam. Emoji boleh diketik langsung dari keyboard.",
            )
            SectionHeader("Tampilan")
            SettingsCard {
                SmithSlider("Ukuran", draft.size, 12f..48f, "${draft.size.roundToInt()} sp") { draft = draft.copy(size = it) }
                SmithSlider("Transparansi", draft.alpha, 0.2f..1f, "${(draft.alpha * 100).roundToInt()}%") { draft = draft.copy(alpha = it) }
                SwitchRow(title = "Tebal", checked = draft.bold, onCheckedChange = { draft = draft.copy(bold = it) })
                SmithColorPicker("Warna", draft.color, allowDefault = true) { draft = draft.copy(color = it) }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ designer

@Composable
private fun SmithDesignPage(initial: SmithDesign, onBack: () -> Unit, decor: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var draft by remember(initial.id) { mutableStateOf(initial) }
    var selected by remember(initial.id) { mutableStateOf(initial.elements.firstOrNull()?.id) }
    val latest by rememberUpdatedState(draft)
    val deleted = remember(initial.id) { booleanArrayOf(false) }
    LaunchedEffect(draft) { delay(250); if (!deleted[0]) SmithStore.save(context, draft) }
    DisposableEffect(initial.id) { onDispose { if (!deleted[0]) SmithStore.save(context, latest) } }

    fun update(e: SmithElement) { draft = draft.copy(elements = draft.elements.map { if (it.id == e.id) e else it }) }
    fun add(e: SmithElement) { draft = draft.copy(elements = draft.elements + e); selected = e.id }
    val sel = draft.elements.firstOrNull { it.id == selected }

    // Picture picking: either adds a new picture element or replaces the picture of the selected one.
    var replaceImage by remember { mutableStateOf(false) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val name = withContext(Dispatchers.IO) { SmithStore.importImage(context, uri) }
            if (name != null) {
                val target = draft.elements.firstOrNull { it.id == selected && it.type == "image" }
                if (replaceImage && target != null) update(target.copy(text = name))
                else add(SmithElement(id = SmithStore.newElementId(), type = "image", text = name, size = 40f))
            }
        }
    }

    val unit = if (decor) 2f else if (draft.wide) 1.7f else 2.4f
    val boxW = if (decor) SMITH_WIDE_DP * unit else (if (draft.wide) SMITH_WIDE_DP else SMITH_ROUND_DP) * unit
    val boxH = if (decor) boxW * SMITH_CLOCK_DECOR_RATIO else SMITH_HEIGHT_DP * unit
    val liveSample = remember { LockLive.sample() }
    var boxPx by remember { mutableStateOf(IntSize.Zero) }
    val curDraft by rememberUpdatedState(draft)
    val curSel by rememberUpdatedState(selected)
    val curBox by rememberUpdatedState(boxPx)

    SettingsPage(title = draft.name.ifBlank { "Smith" }, onBack = onBack) {
        item {
            SectionHeader(if (decor) "Pratinjau jam (geser stiker yang dipilih)" else "Pratinjau (geser elemen yang dipilih)")
            SettingsCard {
                Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(boxW.dp, boxH.dp)
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                            .onSizeChanged { boxPx = it }
                            .pointerInput(Unit) {
                                detectTapGestures { off ->
                                    val b = curBox
                                    if (b.width == 0 || b.height == 0) return@detectTapGestures
                                    val best = curDraft.elements.minByOrNull { hypot(it.x * b.width - off.x, it.y * b.height - off.y) }
                                    if (best != null) selected = best.id
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    val b = curBox
                                    val id = curSel ?: return@detectDragGestures
                                    if (b.width == 0 || b.height == 0) return@detectDragGestures
                                    draft = curDraft.copy(
                                        elements = curDraft.elements.map {
                                            if (it.id == id) it.copy(
                                                x = (it.x + drag.x / b.width).coerceIn(0f, 1f),
                                                y = (it.y + drag.y / b.height).coerceIn(0f, 1f),
                                            ) else it
                                        },
                                    )
                                }
                            },
                    ) {
                        // Riasan jam: a faint sample clock shows where the stickers sit on the real clock.
                        if (decor) Text(
                            "12:30", color = Color.White.copy(alpha = 0.22f), fontSize = (boxH * 0.55f).sp,
                            fontWeight = FontWeight.Bold, softWrap = false, modifier = Modifier.align(Alignment.Center),
                        )
                        SmithWidgetView(draft, liveSample, Modifier.fillMaxSize(), unit = unit, highlight = selected)
                    }
                }
            }
            SectionHeader("Tambah")
            SettingsCard {
                SmithChipRow("Stiker lucu (ketuk untuk menambah)") {
                    SmithStickers.forEachIndexed { i, st ->
                        SmithChip(st.first) {
                            val (hx, hy, hs) = smithStickerHome(i, decor)
                            add(SmithElement(id = SmithStore.newElementId(), type = "sticker", style = i, x = hx, y = hy, size = hs, color = 0xFFFF8FB8L))
                        }
                    }
                }
                SmithChipRow("Lainnya") {
                    SmithChip("＋ Teks") { add(SmithElement(id = SmithStore.newElementId(), type = "text", text = "Ketik di sini", size = 16f)) }
                    SmithChip("＋ Gambar") { replaceImage = false; pickImage.launch("image/*") }
                    SmithChip("＋ Bentuk") { add(SmithElement(id = SmithStore.newElementId(), type = "shape", size = 40f, sizeB = 20f, alpha = 0.35f)) }
                    if (!decor) {
                        SmithChip("＋ Data bulat") { add(SmithElement(id = SmithStore.newElementId(), type = "ring", size = 40f, sizeB = 4f)) }
                        SmithChip("＋ Data bar") { add(SmithElement(id = SmithStore.newElementId(), type = "bar", size = 60f, sizeB = 6f)) }
                    }
                }
                if (draft.elements.isNotEmpty()) SmithChipRow("Elemen (ketuk untuk memilih)") {
                    draft.elements.forEach { e ->
                        SmithChip(smithElementLabel(e), selected = e.id == selected) { selected = e.id }
                    }
                }
            }
        }
        if (sel != null) item {
            SectionHeader("Elemen terpilih")
            SettingsCard {
                when (sel.type) {
                    "text" -> SmithTextEditor(sel, ::update)
                    "ring" -> SmithRingEditor(sel, ::update)
                    "bar" -> SmithBarEditor(sel, ::update)
                    "shape" -> SmithShapeEditor(sel, draft.wide, ::update)
                    "sticker" -> {
                        SmithChipRow("Ganti stiker") {
                            SmithStickers.forEachIndexed { i, st -> SmithChip(st.first, selected = sel.style == i) { update(sel.copy(style = i)) } }
                        }
                        SmithSlider("Ukuran", sel.size, 12f..(if (decor) 300f else 120f), "${sel.size.roundToInt()} dp") { update(sel.copy(size = it)) }
                        SmithSlider("Transparansi", sel.alpha, 0.1f..1f, "${(sel.alpha * 100).roundToInt()}%") { update(sel.copy(alpha = it)) }
                        SmithColorPicker("Warna", sel.color, allowDefault = false) { update(sel.copy(color = it)) }
                    }
                    "image" -> {
                        Column(Modifier.padding(16.dp)) {
                            SmithChip("Ganti gambar") { replaceImage = true; pickImage.launch("image/*") }
                        }
                        SmithSlider("Ukuran", sel.size, 12f..64f, "${sel.size.roundToInt()} dp") { update(sel.copy(size = it)) }
                        SmithSegment("Bentuk", listOf("Polos", "Bulat", "Sudut"), sel.style) { update(sel.copy(style = it)) }
                        SmithSlider("Transparansi", sel.alpha, 0.1f..1f, "${(sel.alpha * 100).roundToInt()}%") { update(sel.copy(alpha = it)) }
                    }
                }
                SmithSlider("Posisi kiri–kanan", sel.x, 0f..1f, "${(sel.x * 100).roundToInt()}%") { update(sel.copy(x = it)) }
                SmithSlider("Posisi atas–bawah", sel.y, 0f..1f, "${(sel.y * 100).roundToInt()}%") { update(sel.copy(y = it)) }
                SmithSlider("Putar", sel.rotation, -180f..180f, "${sel.rotation.roundToInt()}°") { update(sel.copy(rotation = it)) }
                SmithChipRow(null) {
                    SmithChip("Pusatkan") { update(sel.copy(x = 0.5f, y = 0.5f)) }
                    SmithChip("Reset putaran") { update(sel.copy(rotation = 0f)) }
                }
                NavRow(icon = Icons.Rounded.ContentCopy, title = "Duplikat elemen", onClick = {
                    add(sel.copy(id = SmithStore.newElementId(), x = (sel.x + 0.06f).coerceAtMost(1f), y = (sel.y + 0.06f).coerceAtMost(1f)))
                })
                NavRow(icon = Icons.Rounded.Delete, title = "Hapus elemen", titleColor = Color(0xFFFF453A), onClick = {
                    draft = draft.copy(elements = draft.elements.filterNot { it.id == sel.id })
                    selected = draft.elements.lastOrNull()?.id
                })
            }
        }
        item {
            if (!decor) SectionHeader("Latar & nama")
            if (!decor) SettingsCard {
                Column(Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = draft.name, onValueChange = { draft = draft.copy(name = it.take(24)) },
                        label = { Text("Nama widget") }, singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 16.sp), modifier = Modifier.fillMaxWidth(),
                    )
                }
                SmithSlider("Latar (0 = tanpa latar)", draft.bgAlpha, 0f..0.6f, "${(draft.bgAlpha * 100).roundToInt()}%") { draft = draft.copy(bgAlpha = it) }
                SmithSlider("Sudut latar", draft.corner, 0f..40f, "${draft.corner.roundToInt()} dp") { draft = draft.copy(corner = it) }
                SmithColorPicker("Warna latar", draft.bgColor, allowDefault = false) { draft = draft.copy(bgColor = it) }
            }
            SettingsCard {
                NavRow(icon = Icons.Rounded.Delete, title = if (decor) "Hapus semua riasan jam" else "Hapus widget ini", titleColor = Color(0xFFFF453A), onClick = {
                    deleted[0] = true
                    SmithStore.delete(context, draft.id)
                    onBack()
                })
            }
            SectionFooter(if (decor) "Riasan tersimpan otomatis dan langsung tampil di jam layar kunci dan Notification Center." else "Perubahan tersimpan otomatis. Slot di layar kunci yang memakai widget ini ikut berubah.")
        }
    }
}

private fun smithElementLabel(e: SmithElement): String = when (e.type) {
    "text" -> "T  " + e.text.replace("\n", " ").take(8)
    "ring" -> "◯ Cincin"
    "bar" -> "▬ Bar"
    "shape" -> "◼ Bentuk"
    "image" -> "▣ Gambar"
    "sticker" -> "★ " + (SmithStickers.getOrNull(e.style)?.first ?: "Stiker")
    else -> e.type
}

// ------------------------------------------------------------------------------------------------ element editors

@Composable
private fun SmithTextEditor(e: SmithElement, update: (SmithElement) -> Unit) {
    Column(Modifier.padding(16.dp)) {
        OutlinedTextField(
            value = e.text, onValueChange = { update(e.copy(text = it)) },
            label = { Text("Teks (emoji ketik sendiri, boleh {token} live)") }, maxLines = 4,
            textStyle = TextStyle(color = Color.White, fontSize = 16.sp), modifier = Modifier.fillMaxWidth(),
        )
    }
    SmithChipRow("Data live (tambah ke teks)") {
        SmithLiveTokens.forEach { (t, label) -> SmithChip(label) { update(e.copy(text = e.text + "{" + t + "}")) } }
    }
    SmithChipRow("Tanggal & jam") {
        SmithDateTokens.forEach { (t, label) -> SmithChip(label) { update(e.copy(text = e.text + "{" + t + "}")) } }
    }
    SmithSlider("Ukuran", e.size, 8f..64f, "${e.size.roundToInt()} sp") { update(e.copy(size = it)) }
    SwitchRow(title = "Tebal", checked = e.bold, onCheckedChange = { update(e.copy(bold = it)) })
    SmithSegment("Font", listOf("Hoisly", "Sans", "Mono", "Serif", "Script"), e.style.coerceIn(0, 4)) { update(e.copy(style = it)) }
    SmithSlider("Transparansi", e.alpha, 0.1f..1f, "${(e.alpha * 100).roundToInt()}%") { update(e.copy(alpha = it)) }
    SmithColorPicker("Warna", e.color, allowDefault = false) { update(e.copy(color = it)) }
}

@Composable
private fun SmithSourceChips(e: SmithElement, update: (SmithElement) -> Unit) {
    SmithChipRow("Isi dari") {
        SmithSources.forEach { (id, label) -> SmithChip(label, selected = e.source == id) { update(e.copy(source = id)) } }
    }
    if (e.source == "fixed") SmithSlider("Nilai tetap", e.value, 0f..1f, "${(e.value * 100).roundToInt()}%") { update(e.copy(value = it)) }
}

@Composable
private fun SmithRingEditor(e: SmithElement, update: (SmithElement) -> Unit) {
    SmithSourceChips(e, update)
    SmithSegment("Gaya", listOf("Cincin", "Gauge", "Cincin + bulat"), e.style.coerceIn(0, 2)) { update(e.copy(style = it)) }
    SmithSlider("Ukuran", e.size, 16f..64f, "${e.size.roundToInt()} dp") { update(e.copy(size = it)) }
    SmithSlider("Tebal garis", e.sizeB, 2f..14f, "${e.sizeB.roundToInt()} dp") { update(e.copy(sizeB = it)) }
    SmithSlider("Transparansi", e.alpha, 0.1f..1f, "${(e.alpha * 100).roundToInt()}%") { update(e.copy(alpha = it)) }
    SmithColorPicker("Warna", e.color, allowDefault = false) { update(e.copy(color = it)) }
}

@Composable
private fun SmithBarEditor(e: SmithElement, update: (SmithElement) -> Unit) {
    SmithSourceChips(e, update)
    SmithSlider("Panjang", e.size, 16f..160f, "${e.size.roundToInt()} dp") { update(e.copy(size = it)) }
    SmithSlider("Tebal", e.sizeB, 2f..24f, "${e.sizeB.roundToInt()} dp") { update(e.copy(sizeB = it)) }
    SmithSlider("Transparansi", e.alpha, 0.1f..1f, "${(e.alpha * 100).roundToInt()}%") { update(e.copy(alpha = it)) }
    SmithColorPicker("Warna", e.color, allowDefault = false) { update(e.copy(color = it)) }
}

@Composable
private fun SmithShapeEditor(e: SmithElement, wide: Boolean, update: (SmithElement) -> Unit) {
    SmithSegment("Bentuk", listOf("Sudut bulat", "Pil / oval", "Kotak"), e.style.coerceIn(0, 2)) { update(e.copy(style = it)) }
    SmithSlider("Lebar", e.size, 4f..(if (wide) 160f else 64f), "${e.size.roundToInt()} dp") { update(e.copy(size = it)) }
    SmithSlider("Tinggi", e.sizeB, 4f..64f, "${e.sizeB.roundToInt()} dp") { update(e.copy(sizeB = it)) }
    SmithSlider("Transparansi", e.alpha, 0.05f..1f, "${(e.alpha * 100).roundToInt()}%") { update(e.copy(alpha = it)) }
    SmithColorPicker("Warna", e.color, allowDefault = false) { update(e.copy(color = it)) }
}

// ------------------------------------------------------------------------------------------------ small controls

@Composable
private fun SmithSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>, text: String, onChange: (Float) -> Unit) {
    SliderRow(
        title = title, value = value.coerceIn(range.start, range.endInclusive), valueText = text,
        onValueChange = onChange, onValueChangeFinished = {}, valueRange = range,
    )
}

@Composable
private fun SmithSegment(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
        SegmentedControl(options, selected, onSelect)
    }
}

@Composable
private fun SmithChip(label: String, selected: Boolean = false, onClick: () -> Unit) {
    Text(
        label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
        fontFamily = smithFontFamily(1),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

@Composable
private fun SmithChipRow(title: String?, content: @Composable RowScope.() -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        if (title != null) Text(title, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = if (title != null) 6.dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
private fun SmithColorPicker(title: String, color: Long, allowDefault: Boolean, onChange: (Long) -> Unit) {
    var hex by remember(color) { mutableStateOf(String.format("#%06X", color and 0xFFFFFFL)) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (allowDefault) SmithChip("Bawaan", selected = color == 0L) { onChange(0L) }
            SmithPalette.forEach { c ->
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(smithColor(c))
                        .border(if (c == color) 2.5.dp else 1.dp, if (c == color) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.4f), CircleShape)
                        .clickable { onChange(c) },
                )
            }
        }
        OutlinedTextField(
            value = hex,
            onValueChange = {
                hex = it
                runCatching { android.graphics.Color.parseColor(it) }.onSuccess { parsed -> onChange(0xFF000000L or (parsed.toLong() and 0xFFFFFFL)) }
            },
            label = { Text("Hex, contoh #FF9F0A") }, singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}
