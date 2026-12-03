package com.hoisly.launcher.controlcenter

/** One block of the landscape grid, sized in grid cells. [tile] is the tile id of Pill / Round blocks. */
internal data class LBlock(val kind: ItemKind, val tile: String?, val cols: Int, val rows: Int)

internal data class LPlaced(val block: LBlock, val col: Int, val row: Int)

/** [cols] is the number of columns actually used, so the caller can stretch them over the full width. */
internal data class LGrid(val rows: Int, val cols: Int, val placed: List<LPlaced>, val dropped: Int)

/**
 * Landscape Control Center: instead of a 360dp-wide column in the middle, the blocks of the chosen
 * preset (same tiles, same Edit-tiles assignment) are packed into a grid that uses the whole width.
 * Pure logic, so it is unit-tested without Android.
 */
internal object CcLandscape {

    /** Blocks in packing order: music, connectivity, sliders, then wide tiles, then round tiles. */
    fun blocks(preset: CcPreset, slotTiles: List<String?>, available: (String) -> Boolean): List<LBlock> {
        val big = ArrayList<Pair<Int, LBlock>>()
        val pills = ArrayList<LBlock>()
        val rounds = ArrayList<LBlock>()
        preset.items.forEachIndexed { index, item ->
            when (item.kind) {
                ItemKind.MediaWide -> big += 0 to LBlock(item.kind, null, 4, 2)
                ItemKind.MediaCompact -> big += 0 to LBlock(item.kind, null, 2, 2)
                ItemKind.Connectivity -> big += 1 to LBlock(item.kind, null, 2, 2)
                ItemKind.Brightness -> big += 2 to LBlock(item.kind, null, 1, 2)
                ItemKind.Volume -> big += 3 to LBlock(item.kind, null, 1, 2)
                ItemKind.Pill -> slotTiles.getOrNull(index)?.takeIf(available)?.let { pills += LBlock(item.kind, it, 2, 1) }
                ItemKind.Round -> slotTiles.getOrNull(index)?.takeIf(available)?.let { rounds += LBlock(item.kind, it, 1, 1) }
            }
        }
        return big.sortedBy { it.first }.map { it.second } + pills + rounds
    }

    /** First-fit packing, column by column, into [rows] x [maxCols] cells. Blocks that do not fit are dropped. */
    fun pack(blocks: List<LBlock>, rows: Int, maxCols: Int): LGrid {
        val used = Array(maxCols) { BooleanArray(rows) }
        val placed = ArrayList<LPlaced>()
        var dropped = 0
        var usedCols = 0
        for (b in blocks) {
            var done = false
            search@ for (c in 0..(maxCols - b.cols)) {
                for (r in 0..(rows - b.rows)) {
                    var free = true
                    for (dc in 0 until b.cols) for (dr in 0 until b.rows) if (used[c + dc][r + dr]) free = false
                    if (!free) continue
                    for (dc in 0 until b.cols) for (dr in 0 until b.rows) used[c + dc][r + dr] = true
                    placed += LPlaced(b, c, r)
                    usedCols = maxOf(usedCols, c + b.cols)
                    done = true
                    break@search
                }
            }
            if (!done) dropped++
        }
        return LGrid(rows, usedCols, placed, dropped)
    }

    /**
     * Tries 3, 4 and 5 rows for an [availW] x [availH] dp area and keeps the first arrangement that
     * drops nothing (otherwise the one that drops the fewest).
     */
    fun best(blocks: List<LBlock>, availW: Float, availH: Float, gap: Float, minCell: Float = 54f): LGrid {
        var best: LGrid? = null
        for (rows in 3..5) {
            val cell = (availH - (rows - 1) * gap) / rows
            if (cell < minCell && best != null) break
            val maxCols = ((availW + gap) / (cell + gap)).toInt().coerceAtLeast(1)
            val g = pack(blocks, rows, maxCols)
            if (best == null || g.dropped < best.dropped) best = g
            if (g.dropped == 0) break
        }
        return best!!
    }
}
