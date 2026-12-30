package com.hoisly.launcher.controlcenter

import com.hoisly.launcher.ui.shape.IosShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.collectAsState
import com.hoisly.launcher.data.HomePresets
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.ui.glass.GlassProfile

/** Content margins taken from the reference: 34 on the left, 291 wide. */
internal const val CC_LEFT = 34f
internal const val CC_CONTENT_W = 291f

/** What the tiles and the two corner buttons do. The layout picker passes no-ops. */
internal class PresetActions(
    val onTile: (String) -> Unit = {},
    val onLongTile: (String) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onPower: () -> Unit = {},
    val onInternet: () -> Unit = {},
)

/**
 * Draws one preset (see [CcPresets]). The real shade AND the layout picker's miniatures call this
 * very function, so what you see in the picker is exactly what the shade shows: same icons, same
 * on/off colours, same corner + and power buttons in every layout.
 */
@Composable
internal fun PresetCanvas(
    preset: CcPreset,
    states: Map<String, TileUi>,
    media: MediaItem?,
    host: ShadeService?,
    actions: PresetActions,
    liveSliders: Boolean,
    modifier: Modifier = Modifier,
    /** The user's Edit tiles lists: wide tiles fill the wide slots, round tiles the round slots, in order. Null = the layout's own tiles. */
    assignment: TileLayout? = null,
    /** 0 = the main page of the reference layout, 1 = the Shortcuts page the user fills with +. */
    page: Int = 0,
    /** Opening animation clock (0..1, see ShadeController.entrance); null = no animation (layout picker). */
    entrance: (() -> Float)? = null,
) {
    // Which tile fills each wide / round slot, worked out once (pure, so recomposition cannot shift it).
    val slotTiles: List<String?> = resolveSlotTiles(preset, assignment)
    // Main page of the real shade: the user can rearrange it (long-press on empty space).
    val live = liveSliders && page == 0
    if (live) {
        val stored = CcCustom.slots(androidx.compose.ui.platform.LocalContext.current)
        // Urutan awal mengikuti posisi layout asli (atas ke bawah, kiri ke kanan).
        val order = preset.items.indices.sortedWith(
            compareBy<Int>({ preset.items[it].page }, { preset.items[it].y }, { preset.items[it].x }),
        )
        val available = order.mapNotNull { i ->
            when (preset.items[i].kind) {
                ItemKind.Connectivity -> "conn"
                ItemKind.MediaWide, ItemKind.MediaCompact -> "media"
                ItemKind.Brightness -> "bright"
                ItemKind.Volume -> "vol"
                ItemKind.Pill, ItemKind.Round -> slotTiles[i]?.takeIf { it in states }
            }
        }.distinct()
        CcCustomCanvas(stored, available, states, media, host, actions, modifier, entrance)
        return
    }
    Box(modifier.fillMaxSize()) {
        preset.items.forEachIndexed { index, item ->
            if (item.page != page) return@forEachIndexed
            when (item.kind) {
                ItemKind.Pill, ItemKind.Round -> {
                    val id = slotTiles[index]
                    val ui = id?.let { states[it] }
                    if (id != null && ui != null) {
                        if (item.kind == ItemKind.Pill) {
                            IosPill(ui, { actions.onTile(id) }, { actions.onLongTile(id) }, Modifier.at(item.x, item.y, item.w, item.h).ccStagger(entrance, item.y).ccPageLag(item.y, item.h))
                        } else {
                            IosCircle(ui, item.w.u, { actions.onTile(id) }, { actions.onLongTile(id) }, Modifier.offset(item.x.u, item.y.u).ccStagger(entrance, item.y).ccPageLag(item.y, item.h))
                        }
                    }
                }
                ItemKind.Connectivity -> ConnectivityCluster(states, actions, Modifier.at(item.x, item.y, item.w, item.h).ccStagger(entrance, item.y).ccPageLag(item.y, item.h))
                ItemKind.MediaWide -> IosMediaCard(media, host, Modifier.at(item.x, item.y, item.w, item.h).ccStagger(entrance, item.y).ccPageLag(item.y, item.h))
                ItemKind.MediaCompact -> IosMediaCompact(media, host, Modifier.at(item.x, item.y, item.w, item.h).ccStagger(entrance, item.y).ccPageLag(item.y, item.h))
                ItemKind.Brightness, ItemKind.Volume -> Unit // drawn together below
            }
        }
        val b = preset.items.firstOrNull { it.kind == ItemKind.Brightness && it.page == page }
        val v = preset.items.firstOrNull { it.kind == ItemKind.Volume && it.page == page }
        if (b != null && v != null) {
            Sliders(
                brightnessModifier = Modifier.at(b.x, b.y, b.w, b.h).ccStagger(entrance, b.y).ccPageLag(b.y, b.h),
                volumeModifier = Modifier.at(v.x, v.y, v.w, v.h).ccStagger(entrance, v.y).ccPageLag(v.y, v.h),
                preview = !liveSliders,
                heightU = b.h,
            )
        }
        // Drawn last so nothing in any layout can ever cover them: + opens the editor, power opens the power menu.
    }
}

/** Which tile fills each slot of [preset]: wide tiles fill the wide slots, round tiles the round slots, in order. */
internal fun resolveSlotTiles(preset: CcPreset, assignment: TileLayout?): List<String?> {
    var pill = 0
    var round = 0
    return preset.items.map { item ->
        when {
            item.kind != ItemKind.Pill && item.kind != ItemKind.Round -> null
            assignment == null -> item.tile
            item.kind == ItemKind.Pill -> assignment.highlight.getOrNull(pill++)
            else -> assignment.grid.getOrNull(round++)
        }
    }
}

/** A 24dp glyph with a 40dp touch target, centred where the old 30dp button was. */
@Composable
private fun TopButton(icon: ImageVector, description: String, x: Float, onClick: () -> Unit) {
    Box(
        Modifier.offset((x - 5f).u, 19.u).size(40.u).ccPageLag(19f, 40f).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size(24.u))
    }
}

/**
 * Wide tile of the iOS 26 photo: a stadium with the glyph in a round badge on the left, the name and a detected
 * state line (SSID, "Not Connected", "Off"...) on the right. White with dark text when on.
 */
@Composable
internal fun IosPill(
    ui: TileUi, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier,
    /** Halaman konektivitas: kotak tetap kaca gelap, hanya bulatan ikon yang berwarna saat aktif. */
    keepBox: Boolean = false,
) {
    val on = ui.active && !ui.stateless
    // Seperti referensi: kapsul aktif jadi putih, teks gelap, ikon berwarna.
    val white = false // capsule never turns white; only the icon badge is coloured
    val text = Color.White
    // The Focus pill: like the reference it only says "Focus" with a <> button; the applied preset's name is its small line.
    val focusState = if (ui.id == "dnd") LocalFocusPresets.current else null
    val sub = if (focusState != null) null
        else ui.detail ?: if (ui.stateless) null else if (ui.active) "On" else "Off"
    GlassButton(modifier, IosShape(50), G.fill, onClick, onLongClick, zoom = TileZoomSpec(ui, onClick, onLongClick)) {
        Row(Modifier.fillMaxSize().padding(start = 10.u, end = 10.u), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.u).clip(CircleShape)
                    .background(if (white) Color.Transparent else Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(tileIcon(ui), null, tint = if (white || on) connAccent(ui.id) else Color.White, modifier = Modifier.size(if (white) 28.u else 22.u))
            }
            Column(Modifier.weight(1f).padding(start = 9.u), verticalArrangement = Arrangement.Center) {
                Text(
                    // A long single word ("Calculator") shrinks a little instead of breaking in the middle.
                    ui.label, color = text, fontSize = if (ui.label.split(' ').any { it.length >= 10 }) 11.us else 13.us,
                    lineHeight = 15.us, fontFamily = Op.Body,
                    fontWeight = FontWeight.SemiBold, maxLines = if (focusState != null) 1 else 2, overflow = TextOverflow.Ellipsis,
                )
                if (sub != null) {
                    Text(
                        sub, color = text.copy(alpha = 0.55f), fontSize = 11.us, lineHeight = 13.us,
                        fontFamily = Op.Body, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (focusState != null) {
                // The <> : opens the preset list (saved looks), not the Do Not Disturb switch.
                Box(
                    Modifier.size(26.u).clip(CircleShape)
                        .clickable(remember { MutableInteractionSource() }, indication = null) { focusState.show() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.UnfoldMore, "Preset", tint = text.copy(alpha = 0.8f), modifier = Modifier.size(18.u))
                }
            }
        }
    }
}

/** Round tile: dark when off, white with a coloured glyph when on. */
@Composable
internal fun IosCircle(ui: TileUi, size: Dp, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier) {
    val on = ui.active && !ui.stateless
    GlassButton(modifier.size(size), CircleShape, if (on && ui.id == "rotlock") G.blue else if (on) G.white else G.fill, onClick, onLongClick, zoom = TileZoomSpec(ui, onClick, onLongClick)) {
        val bmp = ui.bitmap
        if (bmp != null) {
            Image(bmp, null, modifier = Modifier.size(size * 0.55f).clip(CircleShape))
        } else {
            Icon(tileIcon(ui), null, tint = if (on && ui.id != "rotlock") connAccent(ui.id) else Color.White, modifier = Modifier.size(size * 0.46f))
        }
    }
}

/**
 * Round button of the connectivity block / page. Same look as [IosCircle]: [offFill] when off,
 * white with the tile's coloured glyph when on, and the very same icon as everywhere else.
 */
@Composable
internal fun ConnectivityButton(
    ui: TileUi?,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    offFill: Color = G.fill,
    fallbackIcon: ImageVector = Icons.Rounded.Wifi,
) {
    val on = ui != null && ui.active && !ui.stateless
    // iOS: tombol konektivitas aktif = isi warna solid, ikon putih.
    GlassButton(modifier.size(size), CircleShape, if (on && ui != null) connAccent(ui.id) else offFill, onClick, onLongClick = onLongClick, zoom = ui?.let { TileZoomSpec(it, onClick, onLongClick) }) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                if (ui != null) tileIcon(ui) else fallbackIcon, null,
                tint = Color.White,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
private fun ClusterButton(
    states: Map<String, TileUi>, actions: PresetActions, id: String,
    x: Float, y: Float, size: Float, icon: Float,
) {
    ConnectivityButton(
        states[id], size.u, icon.u, { actions.onTile(id) }, { actions.onLongTile(id) },
        Modifier.offset(x.u, y.u), offFill = G.fillDeep,
    )
}

/** The 2x2 connectivity block: airplane, hotspot, a big Wi-Fi button and four small ones. */
@Composable
internal fun ConnectivityCluster(states: Map<String, TileUi>, actions: PresetActions, modifier: Modifier) {
    val expand = LocalConnectivityExpand.current
    Box(
        modifier.glass(IosShape(36.u), G.fill, GlassProfile.Panel)
            // Tapping the block itself (not on a button inside it) opens the big connectivity view of the video.
            .pointerInput(expand) { if (expand != null) detectTapGestures(onTap = { expand.show() }, onLongPress = { expand.show() }) },
    ) {
        // Di dalam blok, tahan di mana saja membuka popup koneksi (menu Wi-Fi / Bluetooth ada di dalam popup itu).
        val held = if (expand == null) actions else PresetActions(
            onTile = actions.onTile, onLongTile = { expand.show() }, onAdd = actions.onAdd, onPower = actions.onPower, onInternet = actions.onInternet,
        )
        androidx.compose.runtime.CompositionLocalProvider(LocalTileZoom provides null) {
            ClusterButton(states, held, "airplane", 12f, 12f, 50f, 26f)
            ClusterButton(states, held, "hotspot", 75f, 12f, 50f, 26f)
            ClusterButton(states, held, "wifi", 12f, 75f, 50f, 29f)
            ClusterButton(states, held, "cell", 75f, 75f, 23f, 14f)
            ClusterButton(states, held, "bt", 103f, 75f, 23f, 13f)
            ClusterButton(states, held, "datasaver", 75f, 103f, 23f, 13f)
            // The globe opens Android's internet panel.
            GlassButton(
                Modifier.offset(103.u, 103.u).size(23.u), CircleShape, G.fillDeep,
                onClick = actions.onInternet, onLongClick = { expand?.show() },
            ) {
                Icon(Icons.Rounded.Public, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(14.u))
            }
        }
    }
}

/**
 * Entrance of the controls: the whole group drops in from slightly above, stretches (the gaps grow too), swings a little
 * past its place and comes back up. Same top / bottom spring idea as the page bounce in AnimasiMantul.
 * Driven by [entrance] (0..1 over ShadeController.ENTRANCE_MS).
 */
internal fun Modifier.ccStagger(entrance: (() -> Float)?, y: Float): Modifier =
    if (entrance == null) this else graphicsLayer {
        val e = entrance()
        // Settled: exactly at rest, no leftover offset from the springs.
        if (e >= 0.999f) return@graphicsLayer
        val time = e * ShadeController.ENTRANCE_MS / 1000f
        // Kalem, tanpa pantulan: muncul pelan lalu mengecil sedikit ke ukuran asli.
        val p = (time / 0.36f).coerceIn(0f, 1f)
        val rest = (1f - p) * (1f - p) * (1f - p)
        alpha = (time / 0.22f).coerceIn(0f, 1f)
        translationY = -8.dp.toPx() * rest
        scaleX = 1f + 0.06f * rest
        scaleY = 1f + 0.06f * rest
    }

/** Under-damped spring from 0 to 1. */
private fun entranceSpring(time: Float, natural: Float, ratio: Float): Float {
    val damped = natural * kotlin.math.sqrt(1f - ratio * ratio)
    return 1f - kotlin.math.exp(-ratio * natural * time) *
        (kotlin.math.cos(damped * time) + ratio * natural / damped * kotlin.math.sin(damped * time))
}
