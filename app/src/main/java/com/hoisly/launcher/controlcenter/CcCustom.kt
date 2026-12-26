package com.hoisly.launcher.controlcenter

import android.content.Context
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.hoisly.launcher.ui.theme.Text

/** One block of the user's own main page. Size is in grid cells (4 columns). */
internal data class CcSlot(val key: String, val w: Int, val h: Int, val hidden: Boolean = false)
internal data class CcCell(val col: Int, val row: Int)

internal object CcCustom {
    const val COLS = 4
    const val MAX_ROWS = 10
    /** Up to this many rows are drawn at full size; a taller layout is scaled down to fit. */
    const val FULL_ROWS = 8
    const val CELL = 62f
    const val TOP = 70f
    const val GAP_X = (CC_CONTENT_W - COLS * CELL) / (COLS - 1)
    const val GAP_Y = 14f

    var editing by mutableStateOf(false)
    private var saved by mutableStateOf<List<CcSlot>?>(null)

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("cc_custom", Context.MODE_PRIVATE)

    /** Setelah preset dipulihkan: buang cache, baca ulang dari penyimpanan. */
    fun reload() { saved = null }

    fun slots(ctx: Context): List<CcSlot> = saved ?: prefs(ctx).getString("slots_v2", "").orEmpty()
        .split(";").mapNotNull { entry ->
            val p = entry.split("|")
            if (p.size != 4) null
            else CcSlot(p[0], p[1].toIntOrNull() ?: 1, p[2].toIntOrNull() ?: 1, p[3] == "1")
        }.also { saved = it }

    fun save(ctx: Context, list: List<CcSlot>) {
        saved = list
        prefs(ctx).edit()
            .putString("slots_v2", list.joinToString(";") { "${it.key}|${it.w}|${it.h}|${if (it.hidden) 1 else 0}" })
            .apply()
    }

    private val widePills: Set<String> by lazy {
        CcPresets.get(CcLayout.Hiosly).items.filter { it.kind == ItemKind.Pill }.mapNotNull { it.tile }.toSet()
    }

    fun defaultSlot(key: String) = when (key) {
        "conn", "media" -> CcSlot(key, 2, 2)
        "bright", "vol" -> CcSlot(key, 1, 2)
        in widePills -> CcSlot(key, 2, 1)
        else -> CcSlot(key, 1, 1)
    }

    /** Saved order first, then anything new. Entries that are not available right now are kept in storage. */
    fun merge(stored: List<CcSlot>, available: List<String>): List<CcSlot> {
        val known = stored.map { it.key }.toSet()
        return (stored + available.filter { it !in known }.map(::defaultSlot)).map {
            val (w, h) = clamp(it.key, it.w, it.h)
            it.copy(w = w, h = h)
        }
    }

    /** First-fit packing in order, the same rule as the preview. */
    fun pack(list: List<CcSlot>): Map<String, CcCell> {
        val used = HashSet<Int>()
        val out = LinkedHashMap<String, CcCell>()
        for (s in list) {
            var row = 0
            search@ while (true) {
                for (col in 0..(COLS - s.w)) {
                    val cells = (0 until s.h).flatMap { dy -> (0 until s.w).map { dx -> (row + dy) * COLS + col + dx } }
                    if (cells.none { it in used }) {
                        used += cells
                        out[s.key] = CcCell(col, row)
                        break@search
                    }
                }
                row++
            }
        }
        return out
    }

    fun rows(list: List<CcSlot>): Int {
        val cells = pack(list)
        return list.maxOfOrNull { (cells[it.key]?.row ?: 0) + it.h } ?: 0
    }

    /** The blocks that fit on screen; the rest stay saved and return when there is room. */
    fun fitting(list: List<CcSlot>): List<CcSlot> {
        val cells = pack(list)
        return list.filter { cells.getValue(it.key).row + it.h <= MAX_ROWS }
    }

    /** Sizes each kind of block can draw properly. */
    fun clamp(key: String, w: Int, h: Int): Pair<Int, Int> = when (key) {
        "conn" -> 2 to 2
        "media" -> if (w >= 3) 4 to 2 else 2 to 2
        "bright", "vol" -> 1 to h.coerceIn(2, 3)
        else -> w.coerceIn(1, COLS) to h.coerceIn(1, 2)
    }

    fun x(col: Int) = CC_LEFT + col * (CELL + GAP_X)
    // Baris 2 ke bawah mulai di 216, sama persis dengan layout asli.
    fun y(row: Int) = if (row < 2) TOP + row * (CELL + GAP_Y) else 216f + (row - 2) * (CELL + GAP_Y)
    fun width(w: Int) = w * CELL + (w - 1) * GAP_X
    fun height(h: Int) = h * CELL + (h - 1) * GAP_Y
}

/**
 * Long-press on empty space starts edit mode; a tap on empty space ends it.
 * [onBlock] says whether a point (px) is on a control, which keeps its own gestures.
 */
internal fun Modifier.ccEditEntry(enabled: Boolean, onBlock: (Offset) -> Boolean): Modifier =
    if (!enabled) this else pointerInput(onBlock) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = true)
            if (onBlock(down.position)) return@awaitEachGesture
            if (CcCustom.editing) {
                down.consume()
                val up = waitForUpOrCancellation()
                if (up != null) { up.consume(); CcCustom.editing = false }
                return@awaitEachGesture
            }
            val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation(); true }
            if (ended == null) {
                CcCustom.editing = true
                // Swallow the rest of this touch, so lifting the finger does not close the shade.
                do {
                    val event = awaitPointerEvent()
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
        }
    }

@Composable
internal fun CcCustomCanvas(
    stored: List<CcSlot>,
    available: List<String>,
    states: Map<String, TileUi>,
    media: MediaItem?,
    host: ShadeService?,
    actions: PresetActions,
    modifier: Modifier,
    entrance: (() -> Float)?,
) {
    val ctx = LocalContext.current
    val all = CcCustom.merge(stored, available)
    val wanted = all.filter { !it.hidden && it.key in available }
    val shown = CcCustom.fitting(wanted)
    val cells = CcCustom.pack(wanted)
    val editing = CcCustom.editing
    val unit = with(LocalDensity.current) { 1f.u.toPx() }
    val onBlock: (Offset) -> Boolean = remember(shown, unit) {
        { p: Offset ->
            val px = p.x / unit
            val py = p.y / unit
            py < CcCustom.TOP - 8f || shown.any { s ->
                val c = cells.getValue(s.key)
                px >= CcCustom.x(c.col) && px <= CcCustom.x(c.col) + CcCustom.width(s.w) &&
                    py >= CcCustom.y(c.row) && py <= CcCustom.y(c.row) + CcCustom.height(s.h)
            }
        }
    }

    val bottom = CcCustom.y((CcCustom.rows(shown) - 1).coerceAtLeast(0)) + CcCustom.CELL
    val fit by animateFloatAsState(
        ((CcCustom.y(CcCustom.FULL_ROWS - 1) + CcCustom.CELL) / bottom).coerceAtMost(1f),
        spring(dampingRatio = 0.9f, stiffness = 380f), label = "fit",
    )

    Box(
        modifier.fillMaxSize()
            .graphicsLayer { scaleX = fit; scaleY = fit; transformOrigin = TransformOrigin(0.5f, 0f) }
            .ccEditEntry(true, onBlock),
    ) {
        shown.forEach { slot ->
            key(slot.key) {
                CcBlock(slot, cells.getValue(slot.key), all, available, states, media, host, actions, entrance, unit)
            }
        }
        if (editing) {
            val hidden = all.lastOrNull { it.hidden && it.key in available }
            Chip("Reset", CC_LEFT) { CcCustom.save(ctx, emptyList()) }
            Chip("+ Tambah", CC_LEFT + 105f) {
                if (hidden != null) {
                    val next = all.filter { it.key != hidden.key } + hidden.copy(hidden = false)
                    if (CcCustom.fitting(next.filter { !it.hidden && it.key in available }).size > shown.size) CcCustom.save(ctx, next)
                } else {
                    CcCustom.editing = false
                    actions.onAdd()
                }
            }
            Chip("Selesai", CC_LEFT + 210f) { CcCustom.editing = false }
            if (wanted.size > shown.size) {
                Text(
                    "${wanted.size - shown.size} tile belum muat, kecilkan blok lain", color = Color.White, fontSize = 11.us,
                    modifier = Modifier.offset(CC_LEFT.u, 57.u),
                )
            }
        } else {
            PlainButton(Icons.Rounded.Add, "Tambah", CC_LEFT, actions.onAdd)
            PlainButton(Icons.Rounded.PowerSettingsNew, "Power", CC_LEFT + CC_CONTENT_W - 30f, actions.onPower)
        }
    }
}

/** Bare glyph, placed exactly like the + and power of the stock layout. */
@Composable
private fun PlainButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, x: Float, onClick: () -> Unit) {
    Box(
        Modifier.offset((x - 5f).u, 19.u).size(40.u).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = Color.White, modifier = Modifier.size(24.u)) }
}

@Composable
private fun Chip(label: String, x: Float, onClick: () -> Unit) {
    Box(
        Modifier.offset(x.u, 22.u).size((if (label.length > 1) 81f else 34f).u, 34.u)
            .clip(CircleShape).background(Color.White.copy(alpha = 0.16f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White, fontSize = 13.us) }
}

@Composable
private fun CcBlock(
    slot: CcSlot,
    cell: CcCell,
    all: List<CcSlot>,
    available: List<String>,
    states: Map<String, TileUi>,
    media: MediaItem?,
    host: ShadeService?,
    actions: PresetActions,
    entrance: (() -> Float)?,
    unit: Float,
) {
    val ctx = LocalContext.current
    val editing = CcCustom.editing
    // Finger offsets in reference units while this block is being moved or resized.
    var move by remember { mutableStateOf<Offset?>(null) }
    var stretch by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    val tx = CcCustom.x(cell.col)
    val ty = CcCustom.y(cell.row)
    val soft = spring<androidx.compose.ui.unit.Dp>(dampingRatio = 0.72f, stiffness = 380f)
    val x by animateDpAsState((move?.x ?: tx).u, if (move != null) snap() else soft, label = "x")
    val y by animateDpAsState((move?.y ?: ty).u, if (move != null) snap() else soft, label = "y")
    val w by animateDpAsState((stretch?.first ?: CcCustom.width(slot.w)).u, if (stretch != null) snap() else soft, label = "w")
    val h by animateDpAsState((stretch?.second ?: CcCustom.height(slot.h)).u, if (stretch != null) snap() else soft, label = "h")
    val lift by animateFloatAsState(if (move != null) 1.08f else 1f, spring(dampingRatio = 0.6f), label = "lift")

    // The gesture loops outlive recompositions, so they read the latest values through these.
    val latestAll by rememberUpdatedState(all)
    val latestSlot by rememberUpdatedState(slot)
    val latestCell by rememberUpdatedState(cell)
    val latestAvailable by rememberUpdatedState(available)

    fun visible(list: List<CcSlot>) = list.filter { !it.hidden && it.key in latestAvailable }
    fun commit(list: List<CcSlot>) {
        // Refuse a change that would push more blocks off the screen.
        if (CcCustom.fitting(visible(list)).size >= CcCustom.fitting(visible(latestAll)).size) CcCustom.save(ctx, list)
    }

    Box(
        Modifier.zIndex(if (move != null || stretch != null) 1f else 0f)
            .offset(x, y).size(w, h)
            .ccStagger(entrance, ty).ccPageLag(ty, CcCustom.height(slot.h))
            .graphicsLayer { scaleX = lift; scaleY = lift },
    ) {
        val fill = Modifier.fillMaxSize()
        when (slot.key) {
            "conn" -> ConnectivityCluster(states, actions, fill)
            "media" -> if (slot.w > 2) IosMediaCard(media, host, fill) else IosMediaCompact(media, host, fill)
            "bright" -> Sliders(fill, fill, heightU = CcCustom.height(slot.h), showVolume = false)
            "vol" -> Sliders(fill, fill, heightU = CcCustom.height(slot.h), showBrightness = false)
            else -> states[slot.key]?.let { ui ->
                val click = { actions.onTile(slot.key) }
                val long = { actions.onLongTile(slot.key) }
                if (slot.w > 1 && slot.h == 1) IosPill(ui, click, long, fill)
                else CcTile(ui, slot, click, long)
            }
        }
        if (!editing) return@Box

        // Cover that takes every touch in edit mode and moves the block.
        Box(
            Modifier.fillMaxSize().swipeExempt().pointerInput(slot.key, unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    var at = Offset(CcCustom.x(latestCell.col), CcCustom.y(latestCell.row))
                    var last: String? = null
                    drag(down.id) { change ->
                        at += change.positionChange() / unit
                        change.consume()
                        move = at
                        val cx = at.x + CcCustom.width(latestSlot.w) / 2
                        val cy = at.y + CcCustom.height(latestSlot.h) / 2
                        val places = CcCustom.pack(visible(latestAll))
                        val over = visible(latestAll).firstOrNull { o ->
                            val c = places.getValue(o.key)
                            o.key != latestSlot.key &&
                                cx >= CcCustom.x(c.col) && cx <= CcCustom.x(c.col) + CcCustom.width(o.w) &&
                                cy >= CcCustom.y(c.row) && cy <= CcCustom.y(c.row) + CcCustom.height(o.h)
                        }?.key
                        if (over != null && over != last) {
                            val from = latestAll.indexOfFirst { it.key == latestSlot.key }
                            val to = latestAll.indexOfFirst { it.key == over }
                            commit(latestAll.toMutableList().apply { add(to, removeAt(from)) })
                        }
                        last = over
                    }
                    move = null
                }
            },
        )
        // Remove badge.
        Box(
            Modifier.offset((-7).u, (-7).u).size(26.u).swipeExempt().clip(CircleShape).background(Color(0xFF77726B))
                .clickable { CcCustom.save(ctx, latestAll.map { if (it.key == latestSlot.key) it.copy(hidden = true) else it }) },
            contentAlignment = Alignment.Center,
        ) { Text("\u2212", color = Color.White, fontSize = 18.us) }
        // Thick corner handle: the size follows the finger, then springs to the grid.
        if (slot.key != "conn") {
            Canvas(
                Modifier.align(Alignment.BottomEnd).offset(10.u, 10.u).size(44.u).swipeExempt().pointerInput(slot.key, unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        var width = CcCustom.width(latestSlot.w)
                        var height = CcCustom.height(latestSlot.h)
                        drag(down.id) { change ->
                            val d = change.positionChange() / unit
                            change.consume()
                            width += d.x
                            height += d.y
                            val (minW, minH) = CcCustom.clamp(latestSlot.key, 1, 1)
                            val (maxW, maxH) = CcCustom.clamp(latestSlot.key, CcCustom.COLS, CcCustom.COLS)
                            stretch = rubber(width, CcCustom.width(minW), CcCustom.width(maxW)) to
                                rubber(height, CcCustom.height(minH), CcCustom.height(maxH))
                            val cw = Math.round((width + CcCustom.GAP_X) / (CcCustom.CELL + CcCustom.GAP_X))
                            val ch = Math.round((height + CcCustom.GAP_Y) / (CcCustom.CELL + CcCustom.GAP_Y))
                            val (nw, nh) = CcCustom.clamp(latestSlot.key, cw, ch)
                            if (nw != latestSlot.w || nh != latestSlot.h) {
                                commit(latestAll.map { if (it.key == latestSlot.key) it.copy(w = nw, h = nh) else it })
                            }
                        }
                        stretch = null
                    }
                },
            ) {
                val inset = 7.dp.toPx()
                val d = size.width - inset * 2
                drawArc(
                    Color.White, startAngle = 0f, sweepAngle = 90f, useCenter = false,
                    topLeft = Offset(inset, inset), size = androidx.compose.ui.geometry.Size(d, d),
                    style = Stroke(6.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}

/** Past its limits a block still gives a little, like iOS. */
private fun rubber(v: Float, min: Float, max: Float) = when {
    v < min -> min - (min - v) * 0.15f
    v > max -> max + (v - max) * 0.15f
    else -> v
}

@Composable
private fun CcTile(ui: TileUi, slot: CcSlot, onClick: () -> Unit, onLongClick: () -> Unit) {
    val on = ui.active && !ui.stateless
    val icon by animateDpAsState((if (slot.w > 1 && slot.h > 1) 46f else 28f).u, spring(dampingRatio = 0.72f), label = "icon")
    // Only a small round shortcut turns white; bigger blocks keep dark glass with a coloured badge.
    val small = slot.w == 1 && slot.h == 1
    val tint = if (on && small) tileAccent(ui.id) else Color.White
    val badge = if (on && !small) connAccent(ui.id) else Color.Transparent
    GlassButton(
        Modifier.fillMaxSize(), RoundedCornerShape(31.u), if (on && slot.w == 1 && slot.h == 1) G.white else G.fill, onClick, onLongClick,
        zoom = TileZoomSpec(ui, onClick, onLongClick),
    ) {
        Column(
            Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val bitmap = ui.bitmap
            if (bitmap != null) Image(bitmap, null, Modifier.size(icon).clip(CircleShape))
            else Box(Modifier.size(icon * 1.5f).clip(CircleShape).background(badge), contentAlignment = Alignment.Center) {
                Icon(tileIcon(ui), ui.label, tint = tint, modifier = Modifier.size(icon))
            }
            if (slot.w > 1) {
                Text(
                    ui.label, color = Color.White, fontSize = 13.us, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.u, start = 8.u, end = 8.u),
                )
            }
        }
    }
}
