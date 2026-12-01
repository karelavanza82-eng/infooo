package com.hoisly.launcher.controlcenter

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.fillMaxHeight
import com.hoisly.launcher.ui.glass.GlassProfile
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Tile editor ("Edit tiles"), opened from the Control Center setup screen. Changes are saved at
 * once and the shade picks them up live: five large tiles, fifteen round tiles (hold and drag to
 * reorder, "−" removes) and a button that opens "Tambah shortcut" for app shortcuts.
 * Transparent window + liquid glass, so the user's wallpaper shows through.
 */
class TileEditActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent { GlassScreen { Editor() } }
    }

    @Composable
    private fun Editor() {
        val ctx = LocalContext.current
        val layout by TileLayoutStore.layout(ctx).collectAsState()
        val tileSizes by TileLayoutStore.sizes(ctx).collectAsState()
        val tiles = remember { HashMap<String, Tile?>() }
        fun ui(id: String): TileUi? = (tiles.getOrPut(id) { TileCatalog.create(id, ctx) })?.let {
            try { it.read(ctx) } catch (_: Exception) { null }
        }
        var pickHighlight by remember { mutableStateOf(-1) }

        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).glass(CircleShape, G.fill, GlassProfile.Button).clickable { finish() },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(22.dp)) }
                    Text("Edit tiles", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f).padding(start = 14.dp))
                    Text(
                        "Reset", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.glassPill().clickable { TileLayoutStore.reset(ctx) }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Box(
                        Modifier.size(44.dp).glass(CircleShape, G.fill, GlassProfile.Button)
                            .clickable { startActivity(Intent(ctx, ControlCenterSetupActivity::class.java)) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Tune, "Setup", tint = Color.White, modifier = Modifier.size(22.dp)) }
                }

                val activeLayout by ControlCenterPreferences.state.collectAsState()
                Section(
                    "Large tiles  ${layout.highlight.size} / ${TileLayoutStore.MAX_HIGHLIGHT}",
                    "Layout aktif: ${activeLayout.layout.title}. Tile di sini langsung tampil di Control Center, urut sesuai slot.",
                )
                (0 until TileLayoutStore.MAX_HIGHLIGHT).chunked(2).forEach { slots ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        slots.forEach { i ->
                            val id = layout.highlight.getOrNull(i)
                            val s = id?.let { ui(it) }
                            val mod = Modifier.weight(1f).height(60.dp)
                            if (s != null) {
                                WidePill(s, onClick = { pickHighlight = i }, onLongClick = { pickHighlight = i }, modifier = mod)
                            } else {
                                Box(
                                    mod.glassPill(Color(0x1FFFFFFF)).clickable { pickHighlight = i },
                                    contentAlignment = Alignment.Center,
                                ) { Text("+ Pilih tile", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                            }
                        }
                        if (slots.size == 1) Spacer(Modifier.weight(1f))
                    }
                }

                Section(
                    "Your tiles  ${layout.grid.size} / ${TileLayoutStore.MAX_GRID}",
                    "Tahan & geser untuk mengurutkan. Maksimal ${TileLayoutStore.MAX_GRID} tile bulat untuk layout ini. Kosong = tidak tampil di Control Center.",
                )
                ReorderGrid(
                    ids = layout.grid,
                    ui = ::ui,
                    onReorder = { TileLayoutStore.save(ctx, layout.copy(grid = it)) },
                    badge = Icons.Rounded.Remove,
                    onBadge = { id -> TileLayoutStore.save(ctx, layout.copy(grid = layout.grid - id)) },
                )

                Section("Tambah shortcut", "Jadikan aplikasi apa pun sebagai tile bulat di Control Center.")
                Text(
                    "+  Tambah shortcut", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .glassPill(Color(0x33FFFFFF))
                        .clickable { startActivity(AddShortcutActivity.intent(ctx)) }
                        .padding(horizontal = 22.dp, vertical = 13.dp),
                )

                Section("Tile size", "Atur ukuran setiap tombol secara individual. Perubahan langsung disimpan.")
                layout.grid.forEach { id ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(ui(id)?.label ?: id, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text("${((tileSizes[id] ?: 1f) * 100).toInt()}%", color = Color.White, fontSize = 12.sp)
                        }
                        val factor = tileSizes[id] ?: 1f
                        Slider(
                            value = factor, onValueChange = { TileLayoutStore.saveSize(ctx, id, it) }, valueRange = 0.75f..1.35f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color(0x44FFFFFF),
                            ),
                        )
                    }
                }

                Section("Add tiles", "Ketuk tile untuk menambahkan. Tile bertanda S hanya langsung bekerja dengan Shizuku.")
                val unused = layout.unused(ctx)
                StaticGrid(unused, ::ui, needsShizuku = { tiles[it]?.needsShizuku == true }) { id ->
                    if (layout.grid.size < TileLayoutStore.MAX_GRID) {
                        TileLayoutStore.save(ctx, layout.copy(grid = layout.grid + id))
                    }
                }
                Spacer(Modifier.height(32.dp))
            }

            if (pickHighlight >= 0) {
                val slot = pickHighlight
                val current = layout.highlight.getOrNull(slot)
                ChoiceSheet(
                    title = "Large tile ${slot + 1}",
                    options = TileCatalog.highlightable.filter { it == current || it !in layout.highlight },
                    label = { ui(it)?.label ?: it },
                    removable = current != null,
                    onDismiss = { pickHighlight = -1 },
                    onRemove = {
                        current?.let { old ->
                            val g = if (layout.grid.size < TileLayoutStore.MAX_GRID && old !in layout.grid) layout.grid + old else layout.grid
                            TileLayoutStore.save(ctx, TileLayout(layout.highlight - old, g))
                        }
                        pickHighlight = -1
                    },
                ) { id ->
                    val h = layout.highlight.toMutableList()
                    if (slot < h.size) h[slot] = id else h.add(id)
                    // The replaced wide tile goes back among the round ones so nothing silently disappears.
                    var g = layout.grid - id
                    if (current != null && current != id && current !in g && g.size < TileLayoutStore.MAX_GRID) g = g + current
                    TileLayoutStore.save(ctx, TileLayout(h, g))
                    pickHighlight = -1
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, hint: String) {
    Text(title, color = P.text, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 20.dp))
    Text(hint, color = P.textSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
}

@Composable
private fun TileCell(s: TileUi, badge: androidx.compose.ui.graphics.vector.ImageVector?, mark: Boolean, onBadge: (() -> Unit)?) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            GlassCircle(s, 52.dp)
            if (badge != null) {
                Icon(
                    badge, null, tint = P.onActive,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 6.dp, y = (-4).dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(P.active)
                        .then(if (onBadge != null) Modifier.clickable { onBadge() } else Modifier)
                        .padding(3.dp),
                )
            }
            if (mark) {
                Text(
                    "S", color = P.textSecondary, fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 2.dp),
                )
            }
        }
        Text(
            s.label, color = P.text, fontSize = 12.sp, lineHeight = 14.sp, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp),
        )
    }
}

private const val COLS = 4
private val CELL_H = 100.dp

/** Grid whose cells can be picked up with a long press and dropped on another slot. */
@Composable
private fun ReorderGrid(
    ids: List<String>,
    ui: (String) -> TileUi?,
    onReorder: (List<String>) -> Unit,
    badge: androidx.compose.ui.graphics.vector.ImageVector,
    onBadge: (String) -> Unit,
) {
    val view = LocalView.current
    var order by remember { mutableStateOf(ids) }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dragPos by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(ids) { if (dragging == null) order = ids }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cellW = maxWidth / COLS
        val cwPx = with(LocalDensity.current) { cellW.toPx() }
        val chPx = with(LocalDensity.current) { CELL_H.toPx() }
        val rows = ((order.size + COLS - 1) / COLS).coerceAtLeast(1)
        Box(Modifier.fillMaxWidth().height(CELL_H * rows)) {
            order.forEach { id ->
                val s = ui(id)
                if (s != null) key(id) {
                    val idx = order.indexOf(id)
                    val slot = IntOffset(((idx % COLS) * cwPx).roundToInt(), ((idx / COLS) * chPx).roundToInt())
                    val anim by animateIntOffsetAsState(slot, spring(Spring.DampingRatioNoBouncy, 600f), label = "slot")
                    val isDrag = dragging == id
                    Box(
                        Modifier
                            .offset { if (isDrag) IntOffset(dragPos.x.roundToInt(), dragPos.y.roundToInt()) else anim }
                            .width(cellW).height(CELL_H)
                            .zIndex(if (isDrag) 1f else 0f)
                            .graphicsLayer { val sc = if (isDrag) 1.1f else 1f; scaleX = sc; scaleY = sc }
                            .pointerInput(id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        val i = order.indexOf(id)
                                        dragPos = Offset((i % COLS) * cwPx, (i / COLS) * chPx)
                                        dragging = id
                                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    },
                                    onDrag = { ch, d ->
                                        ch.consume()
                                        dragPos += d
                                        val r = ((order.size + COLS - 1) / COLS).coerceAtLeast(1)
                                        val col = ((dragPos.x + cwPx / 2) / cwPx).toInt().coerceIn(0, COLS - 1)
                                        val row = ((dragPos.y + chPx / 2) / chPx).toInt().coerceIn(0, r - 1)
                                        val to = (row * COLS + col).coerceIn(0, order.size - 1)
                                        val from = order.indexOf(id)
                                        if (to != from) {
                                            order = order.toMutableList().apply { add(to, removeAt(from)) }
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        }
                                    },
                                    onDragEnd = { dragging = null; onReorder(order) },
                                    onDragCancel = { dragging = null; onReorder(order) },
                                )
                            },
                    ) {
                        TileCell(s, badge, mark = false) { onBadge(id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaticGrid(ids: List<String>, ui: (String) -> TileUi?, needsShizuku: (String) -> Boolean, onTap: (String) -> Unit) {
    Column {
        ids.chunked(COLS).forEach { rowIds ->
            Row(Modifier.fillMaxWidth()) {
                rowIds.forEach { id ->
                    val s = ui(id)
                    Box(Modifier.weight(1f).height(CELL_H).clickable(enabled = s != null) { onTap(id) }) {
                        if (s != null) TileCell(s, Icons.Rounded.Add, mark = needsShizuku(id) && !Shell.available(), onBadge = null)
                    }
                }
                repeat(COLS - rowIds.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Pick-one list drawn as a glass card over a dim scrim (no platform Dialog, nothing to crash). */
@Composable
private fun ChoiceSheet(
    title: String,
    options: List<String>,
    label: (String) -> String,
    removable: Boolean,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
    onPick: (String) -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .padding(horizontal = 28.dp)
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .glassCard(28.dp)
                .clickable(enabled = false) {}
                .verticalScroll(rememberScrollState())
                .padding(vertical = 14.dp),
        ) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            options.forEach { id ->
                Text(
                    label(id), color = Color.White, fontSize = 16.sp,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(id) }.padding(horizontal = 24.dp, vertical = 14.dp),
                )
            }
            if (removable) {
                Text(
                    "Kosongkan slot", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onRemove).padding(horizontal = 24.dp, vertical = 14.dp),
                )
            }
        }
    }
}
