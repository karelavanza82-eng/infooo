package com.hoisly.launcher.controlcenter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CcLandscapeTest {

    private fun blocksOf(layout: CcLayout): List<LBlock> {
        val preset = CcPresets.get(layout)
        return CcLandscape.blocks(preset, resolveSlotTiles(preset, null)) { true }
    }

    @Test
    fun everyPresetFitsOnAPhoneInLandscape() {
        for (layout in CcLayout.entries) {
            val grid = CcLandscape.best(blocksOf(layout), availW = 760f, availH = 290f, gap = 12f)
            assertEquals("$layout dropped blocks", 0, grid.dropped)
        }
    }

    @Test
    fun blocksNeverOverlapOrLeaveTheGrid() {
        for (layout in CcLayout.entries) {
            val grid = CcLandscape.best(blocksOf(layout), 760f, 290f, 12f)
            val seen = HashSet<Pair<Int, Int>>()
            grid.placed.forEach { p ->
                assertTrue(p.row + p.block.rows <= grid.rows)
                assertTrue(p.col + p.block.cols <= grid.cols)
                for (c in 0 until p.block.cols) for (r in 0 until p.block.rows) {
                    assertTrue("overlap in $layout", seen.add((p.col + c) to (p.row + r)))
                }
            }
        }
    }

    @Test
    fun emptySlotsAreSkipped() {
        val preset = CcPresets.get(CcLayout.Hiosly1)
        val none = CcLandscape.blocks(preset, resolveSlotTiles(preset, null)) { false }
        assertTrue(none.none { it.kind == ItemKind.Pill || it.kind == ItemKind.Round })
    }

    @Test
    fun blocksThatDoNotFitAreCountedNotCrashed() {
        val grid = CcLandscape.pack(listOf(LBlock(ItemKind.MediaWide, null, 4, 2)), rows = 3, maxCols = 2)
        assertEquals(1, grid.dropped)
        assertEquals(0, grid.placed.size)
    }
}
