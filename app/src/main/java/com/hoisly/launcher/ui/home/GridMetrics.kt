package com.hoisly.launcher.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import com.hoisly.launcher.data.GridSpec
import com.hoisly.launcher.settings.AreaLook
import com.hoisly.launcher.settings.GridAlignment
import com.hoisly.launcher.settings.GridMargins
import com.hoisly.launcher.settings.IconArea
import com.hoisly.launcher.settings.SettingsState
import com.hoisly.launcher.ui.icon.rememberLabelLineHeight
import com.hoisly.launcher.ui.theme.Tokens

/** Icons and names of one area (home pages, dock or folders) at the current density and font scale. */
@Immutable
data class AreaMetrics(
    val iconSize: Dp,
    val labelScale: Float,
    val showLabels: Boolean,
    /** Adjustable distance between the icon and its name. */
    val labelGap: Dp,
    /** Label gap and one line of name text; zero without names. */
    val labelBlock: Dp,
)

/** The resolved look of [area]; each area passes its own metrics down, nothing reads them from a parent. */
@Composable
fun rememberAreaMetrics(settings: SettingsState, area: IconArea): AreaMetrics {
    val look: AreaLook = settings.look(area)
    val line = rememberLabelLineHeight(look.labelScale)
    val gap = settings.labelSpacing.dp
    return remember(look, line, gap) { areaMetrics(look, line, gap) }
}

fun areaMetrics(look: AreaLook, labelLine: Dp, labelGap: Dp = LabelGap): AreaMetrics =
    AreaMetrics(look.iconSize, look.labelScale, look.showLabels, labelGap, if (look.showLabels) labelGap + labelLine else 0.dp)

/**
 * Where the cells of a grid go inside the area left for it, in dp from the area's top-start
 * corner. One value serves measuring, drawing, hit tests, the drop marker and the settings
 * preview, so they can't disagree.
 */
@Immutable
data class GridFrame(
    val grid: GridSpec,
    /** Effective margins and the grid's offset from the top (margin plus alignment). */
    val side: Dp,
    val top: Dp,
    val cellWidth: Dp,
    val cellHeight: Dp,
    /** Icon size drawn in this grid: the requested one, smaller when the cells are too small for it. */
    val iconSize: Dp,
    /** False when a name doesn't fit under the icon; the saved choice stays as it is. */
    val showLabels: Boolean,
) {
    val width: Dp get() = cellWidth * grid.columns
    val height: Dp get() = cellHeight * grid.rows

    /** Width of an icon's touch area: the icon with a margin, never wider than its cell. */
    val itemWidth: Dp get() = min(iconSize + ItemSideMargin * 2, cellWidth)
}

/** Extra width of an icon's touch area (and label) on each side of the icon. */
private val ItemSideMargin = 8.dp

/**
 * Lays [grid] out in [area]. Margins that would leave less than a touch target per cell are
 * reduced for this layout only (a split screen, a big font); the saved values don't change.
 * Cells grow to fill the height up to a cap that moves with the icon size; when the cap is
 * reached the grid sits at the top, the middle or the bottom of the free space ([alignment]).
 */
fun gridFrame(
    area: DpSize,
    grid: GridSpec,
    margins: GridMargins,
    alignment: GridAlignment,
    metrics: AreaMetrics,
    maxCellHeight: Dp = Tokens.MaxCellHeight,
): GridFrame {
    val width = max(area.width, 0.dp)
    val height = max(area.height, 0.dp)
    val side = margins.side.coerceIn(0.dp, max((width - Tokens.MinCellSize * grid.columns) / 2, 0.dp))
    // Top and bottom give way in proportion, so the rows keep at least a touch target each.
    // The bottom margin is the gap under the widgets (see HomeLayoutParts), not height taken from the rows.
    val vertical = margins.top
    val room = max(height - Tokens.MinCellSize * grid.rows, 0.dp)
    val shrink = if (vertical > room && vertical > 0.dp) room / vertical else 1f
    val top = margins.top * shrink
    val bottom = 0.dp
    val cellWidth = (width - side * 2) / grid.columns
    val available = max(height - top - bottom, 0.dp)
    // Bigger icons need taller cells; the cap moves with them.
    // Own row gap: a cell is the icon, its name and the gap; without one the old cap applies (folders).
    // Default row gap = "iOS": every cell is SQUARE (row pitch = column pitch, like iOS), so a 2x2 widget is a true square that
    // ends exactly on the icons next to it, and wide / large widgets keep iOS proportions. Any other row gap is manual.
    // ONE continuous scale: the row pitch is the iOS pitch (square cell) plus (rowGap - default). So 15 = iOS, 16 = exactly 1dp more,
    // 14 = exactly 1dp less. (Before, 15 was a special switch to another formula, so 15 -> 16 jumped by many dp.)
    // The pitch depends ONLY on the screen, never on icon size or names; it only grows past that when icon + name would overlap.
    val iosPitch = max(Tokens.MinCellSize, min(cellWidth, available / grid.rows))
    val cellCap = margins.rowGap?.let { gap ->
        val content = metrics.iconSize + (if (metrics.showLabels) metrics.labelBlock else 0.dp)
        max(iosPitch + (gap - Tokens.GridRowGapDefault), content)
    } ?: max(maxCellHeight + (metrics.iconSize - Tokens.IconSize), 0.dp)
    // With an own row gap the rows are exactly icon + name + gap, whatever the screen height: the slider always does something
    // (rows that no longer fit are simply further down). Without one (folders) the old fit-to-height rule stays.
    // Disamakan dengan foto acuan iPhone (1 satuan ref = 2 px di layar 1080): baris sedikit lebih rapat, dan sisa tinggi
    // layar ditaruh di atas supaya jarak baris terbawah ke kapsul Search sama.
    val cellHeight = if (margins.rowGap != null) max(cellCap - (3.75f * Tokens.ref).dp, metrics.iconSize + (if (metrics.showLabels) metrics.labelBlock else 0.dp))
        else min(available / grid.rows, cellCap)
    val lower = if (margins.rowGap != null) min((82f * Tokens.ref).dp, max(available - cellHeight * grid.rows, 0.dp)) else 0.dp
    val free = max(available - cellHeight * grid.rows, 0.dp)
    val offset = when (alignment) {
        GridAlignment.Top -> 0.dp
        GridAlignment.Center -> free / 2
        GridAlignment.Bottom -> free
    }
    val labels = metrics.showLabels && cellHeight - metrics.labelBlock >= Tokens.MinIconSize
    val fitHeight = if (labels) cellHeight - metrics.labelBlock else cellHeight
    val icon = min(metrics.iconSize, min(cellWidth - Tokens.MinIconGap, fitHeight))
        .coerceAtLeast(min(Tokens.MinIconSize, min(cellWidth, cellHeight)))
    // Default row gap: columns use the same pitch as rows, and a big icon stops where the name still fits inside that
    // gap, so icon-to-icon distance is the same sideways and downwards.
    if (margins.rowGap == Tokens.GridRowGapDefault) {
        val pitch = iosPitch
        val minGap = if (metrics.showLabels) max(metrics.labelBlock, Tokens.MinIconGap) else Tokens.MinIconGap
        val evenIcon = min(metrics.iconSize, pitch - minGap).coerceAtLeast(min(Tokens.MinIconSize, pitch))
        val evenSide = max((width - pitch * grid.columns) / 2, 0.dp)
        val spare = max(available - pitch * grid.rows, 0.dp)
        val evenOffset = when (alignment) {
            GridAlignment.Top -> 0.dp
            GridAlignment.Center -> spare / 2
            GridAlignment.Bottom -> spare
        }
        val named = metrics.showLabels && pitch - metrics.labelBlock >= Tokens.MinIconSize
        return GridFrame(grid, evenSide, top + evenOffset + min(lower, spare), pitch, pitch, evenIcon, named)
    }
    return GridFrame(grid, side, top + offset + lower, cellWidth, cellHeight, icon, labels)
}

/** Dock icon size: the dock's own, smaller when [slots] icons wouldn't fit [width] with a gap between them. */
fun dockIconSize(width: Dp, slots: Int, metrics: AreaMetrics): Dp =
    min(metrics.iconSize, max(width / slots.coerceAtLeast(1) - Tokens.MinIconGap, Tokens.MinIconSize))

/** What one icon in a grid or the dock is drawn with. */
@Immutable
data class IconSlot(
    val iconSize: Dp,
    /** Width of the icon's touch area and name. */
    val width: Dp,
    val showLabel: Boolean,
    val labelScale: Float,
    val labelGap: Dp = LabelGap,
)

fun GridFrame.iconSlot(metrics: AreaMetrics): IconSlot = IconSlot(iconSize, itemWidth, showLabels, metrics.labelScale, metrics.labelGap)
