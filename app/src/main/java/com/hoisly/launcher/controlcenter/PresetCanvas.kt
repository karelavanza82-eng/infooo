package com.hoisly.launcher.controlcenter

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
) {
    // Which tile fills each wide / round slot, worked out once (pure, so recomposition cannot shift it).
    val slotTiles: List<String?> = resolveSlotTiles(preset, assignment)
    Box(modifier.fillMaxSize()) {
        preset.items.forEachIndexed { index, item ->
            when (item.kind) {
                ItemKind.Pill, ItemKind.Round -> {
                    val id = slotTiles[index]
                    val ui = id?.let { states[it] }
                    if (id != null && ui != null) {
                        if (item.kind == ItemKind.Pill) {
                            IosPill(ui, { actions.onTile(id) }, { actions.onLongTile(id) }, Modifier.at(item.x, item.y, item.w, item.h))
                        } else {
                            IosCircle(ui, item.w.u, { actions.onTile(id) }, { actions.onLongTile(id) }, Modifier.offset(item.x.u, item.y.u))
                        }
                    }
                }
                ItemKind.Connectivity -> ConnectivityCluster(states, actions, Modifier.at(item.x, item.y, item.w, item.h))
                ItemKind.MediaWide -> IosMediaCard(media, host, Modifier.at(item.x, item.y, item.w, item.h))
                ItemKind.MediaCompact -> IosMediaCompact(media, host, Modifier.at(item.x, item.y, item.w, item.h))
                ItemKind.Brightness, ItemKind.Volume -> Unit // drawn together below
            }
        }
        val b = preset.items.firstOrNull { it.kind == ItemKind.Brightness }
        val v = preset.items.firstOrNull { it.kind == ItemKind.Volume }
        if (b != null && v != null) {
            Sliders(
                brightnessModifier = Modifier.at(b.x, b.y, b.w, b.h),
                volumeModifier = Modifier.at(v.x, v.y, v.w, v.h),
                preview = !liveSliders,
            )
        }
        // Drawn last so nothing in any layout can ever cover them: + opens the editor, power opens the power menu.
        TopButton(Icons.Rounded.Add, "Atur Control Center", CC_LEFT, actions.onAdd)
        TopButton(Icons.Rounded.PowerSettingsNew, "Power", CC_LEFT + CC_CONTENT_W - 30f, actions.onPower)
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
        Modifier.offset((x - 5f).u, 19.u).size(40.u).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size(24.u))
    }
}

/** Rounded rectangle tile: glyph on the left, label and state on the right; white with dark text when on. */
@Composable
internal fun IosPill(ui: TileUi, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier) {
    val on = ui.active && !ui.stateless
    val text = if (on) G.ink else Color.White
    GlassButton(modifier, RoundedCornerShape(26.u), if (on) G.white else G.fill, onClick, onLongClick) {
        Row(Modifier.fillMaxSize().padding(start = 14.u, end = 8.u), verticalAlignment = Alignment.CenterVertically) {
            Icon(tileIcon(ui), null, tint = if (on) tileAccent(ui.id) else Color.White, modifier = Modifier.size(28.u))
            Column(Modifier.weight(1f).padding(start = 10.u)) {
                Text(
                    ui.label, color = text, fontSize = 14.us, lineHeight = 16.us, fontFamily = Op.Body,
                    fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (!ui.stateless && ui.id != "wifi") {
                    Text(
                        if (ui.active) "On" else "Off", color = text.copy(alpha = 0.55f), fontSize = 13.us, lineHeight = 15.us,
                        fontFamily = Op.Body, maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Round tile: dark when off, white with a coloured glyph when on. */
@Composable
internal fun IosCircle(ui: TileUi, size: Dp, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier) {
    val on = ui.active && !ui.stateless
    GlassButton(modifier.size(size), CircleShape, if (on) G.white else G.fill, onClick, onLongClick) {
        val bmp = ui.bitmap
        if (bmp != null) {
            Image(bmp, null, modifier = Modifier.size(size * 0.55f).clip(CircleShape))
        } else {
            Icon(tileIcon(ui), null, tint = if (on) tileAccent(ui.id) else Color.White, modifier = Modifier.size(size * 0.46f))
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
    var detailOpen by remember(ui?.id) { mutableStateOf(false) }
    GlassButton(modifier.size(size), CircleShape, if (on) G.white else offFill, onClick, onLongClick = { detailOpen = ui != null }) {
        Icon(
            if (ui != null) tileIcon(ui) else fallbackIcon, null,
            tint = if (on && ui != null) tileAccent(ui.id) else Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
    if (detailOpen && ui != null) TileDetailDialog(ui, onClick, onLongClick) { detailOpen = false }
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
    Box(modifier.glass(RoundedCornerShape(36.u), G.fill, GlassProfile.Panel)) {
        ClusterButton(states, actions, "airplane", 14f, 14f, 48f, 26f)
        ClusterButton(states, actions, "hotspot", 76f, 14f, 48f, 26f)
        ClusterButton(states, actions, "wifi", 13f, 74f, 50f, 29f)
        ClusterButton(states, actions, "cell", 75f, 75f, 23f, 14f)
        ClusterButton(states, actions, "bt", 103f, 75f, 23f, 13f)
        ClusterButton(states, actions, "datasaver", 75f, 103f, 23f, 13f)
        // The globe opens Android's internet panel.
        GlassButton(
            Modifier.offset(103.u, 103.u).size(23.u), CircleShape, G.fillDeep,
            onClick = actions.onInternet,
        ) {
            Icon(Icons.Rounded.Public, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(14.u))
        }
    }
}
