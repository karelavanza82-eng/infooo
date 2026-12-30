package com.hoisly.launcher.controlcenter

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/**
 * Landscape Control Center: the preset's blocks packed over the full screen width (see [CcLandscape]),
 * each block popping in with a short staggered scale + fade. Only graphicsLayer is animated, so the
 * animation costs no recomposition.
 *
 * [progress] is 0..1 while the panel opens (read inside graphicsLayer only).
 */
@Composable
internal fun LandscapeMain(
    states: Map<String, TileUi>,
    placed: PlacedTiles,
    media: List<MediaItem>,
    tiles: TileRepository,
    host: ShadeService,
    layout: CcLayout,
    progress: () -> Float,
) {
    val ctx = LocalContext.current
    val preset = remember(layout) { CcPresets.get(layout) }
    val actions = remember(tiles, host, ctx) { shadeActions(tiles, host, ctx) }
    val assignment = remember(placed) { TileLayout(placed.highlight.map { it.id }, placed.grid.map { it.id }) }
    val slotTiles = remember(preset, assignment) { resolveSlotTiles(preset, assignment) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sideL = 44f
        val sideR = 56f // page rail on the right edge
        val (top, bottom, visibleH) = landscapeSafeArea(maxHeight.value)
        val gap = 12f
        val availW = maxWidth.value - sideL - sideR
        val availH = visibleH - top - bottom

        val blocks = CcLandscape.blocks(preset, slotTiles) { states.containsKey(it) }
        val grid = CcLandscape.best(blocks, availW, availH, gap, minCell = 40f)
        val cols = grid.cols.coerceAtLeast(1)
        val cellH = (availH - (grid.rows - 1) * gap) / grid.rows
        val cellW = minOf((availW - (cols - 1) * gap) / cols, cellH * 1.5f)
        val gridW = cols * cellW + (cols - 1) * gap
        val originX = sideL + (availW - gridW) / 2f

        fun pop(col: Int, row: Int): GraphicsLayerScope.() -> Unit = {
            val start = 0.035f * (col + row)
            val t = ((progress() - start) / 0.55f).coerceIn(0f, 1f)
            val e = 1f - (1f - t) * (1f - t) * (1f - t)
            alpha = e
            scaleX = 0.86f + 0.14f * e
            scaleY = 0.86f + 0.14f * e
            transformOrigin = TransformOrigin(0.5f, 0.3f)
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }

        fun xOf(col: Int) = originX + col * (cellW + gap)
        fun yOf(row: Int) = top + row * (cellH + gap)
        fun wOf(b: LBlock) = b.cols * cellW + (b.cols - 1) * gap
        fun hOf(b: LBlock) = b.rows * cellH + (b.rows - 1) * gap

        grid.placed.forEach { p ->
            val b = p.block
            val w = wOf(b)
            val h = hOf(b)
            if (b.kind == ItemKind.Brightness || b.kind == ItemKind.Volume) return@forEach
            Box(
                Modifier.offset(xOf(p.col).dp, yOf(p.row).dp).size(w.dp, h.dp)
                    .graphicsLayer(pop(p.col, p.row)),
                contentAlignment = Alignment.Center,
            ) {
                when (b.kind) {
                    ItemKind.Pill -> states[b.tile]?.let { ui ->
                        CompositionLocalProvider(LocalUnit provides h / 62f) {
                            IosPill(ui, { actions.onTile(b.tile!!) }, { actions.onLongTile(b.tile!!) }, Modifier.fillMaxSize())
                        }
                    }
                    ItemKind.Round -> states[b.tile]?.let { ui ->
                        IosCircle(ui, (minOf(w, h) * 0.94f).dp, { actions.onTile(b.tile!!) }, { actions.onLongTile(b.tile!!) }, Modifier)
                    }
                    ItemKind.Connectivity -> {
                        val side = minOf(w, h)
                        CompositionLocalProvider(LocalUnit provides side / 138f) {
                            ConnectivityCluster(states, actions, Modifier.size(side.dp))
                        }
                    }
                    ItemKind.MediaWide -> CompositionLocalProvider(LocalUnit provides h / 139f) {
                        IosMediaCard(media.firstOrNull(), host, Modifier.fillMaxSize())
                    }
                    ItemKind.MediaCompact -> {
                        val side = minOf(w, h)
                        CompositionLocalProvider(LocalUnit provides side / 138f) {
                            IosMediaCompact(media.firstOrNull(), host, Modifier.size(side.dp))
                        }
                    }
                    else -> Unit
                }
            }
        }

        // Brightness and volume are drawn together (one call), so both must have been placed.
        val b = grid.placed.firstOrNull { it.block.kind == ItemKind.Brightness }
        val v = grid.placed.firstOrNull { it.block.kind == ItemKind.Volume }
        if (b != null && v != null) {
            val h = hOf(b.block)
            CompositionLocalProvider(LocalUnit provides h / 138f) {
                Sliders(
                    brightnessModifier = Modifier.offset(xOf(b.col).dp, yOf(b.row).dp).size(cellW.dp, h.dp).graphicsLayer(pop(b.col, b.row)),
                    volumeModifier = Modifier.offset(xOf(v.col).dp, yOf(v.row).dp).size(cellW.dp, h.dp).graphicsLayer(pop(v.col, v.row)),
                )
            }
        }

        // + (edit tiles) and power, drawn last so nothing covers them.
        CornerButton(Icons.Rounded.Add, "Atur Control Center", Modifier.offset(sideL.dp, 6.dp), actions.onAdd)
        CornerButton(
            Icons.Rounded.PowerSettingsNew, "Power",
            Modifier.offset((maxWidth.value - sideR - 40f).dp, 6.dp), actions.onPower,
        )
    }
}

@Composable
private fun CornerButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}

/** (jarak atas, jarak bawah, tinggi yang benar-benar terlihat) dalam dp. Panel bisa lebih tinggi dari layar. */
@Composable
internal fun landscapeSafeArea(maxH: Float): Triple<Float, Float, Float> {
    val m = LocalContext.current.resources.displayMetrics
    LocalConfiguration.current // hitung ulang saat diputar
    val h = minOf(maxH, m.heightPixels / m.density)
    return Triple(42f, maxOf(38f, h * 0.12f), h)
}
