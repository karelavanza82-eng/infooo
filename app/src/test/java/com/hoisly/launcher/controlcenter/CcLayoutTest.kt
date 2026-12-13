package com.hoisly.launcher.controlcenter

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.LinkOff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CcLayoutTest {
    @Test
    fun storedNameRoundTrips() {
        CcLayout.entries.forEach { assertEquals(it, CcLayout.fromStored(it.name)) }
    }

    @Test
    fun unknownOrOldNamesFallBackToTheOneLayout() {
        assertEquals(CcLayout.Hiosly, CcLayout.fromStored(null))
        assertEquals(CcLayout.Hiosly, CcLayout.fromStored("Ios"))
        assertEquals(CcLayout.Hiosly, CcLayout.fromStored("Hiosly1"))
        assertEquals(CcLayout.Hiosly, CcLayout.fromStored("Hiosly3"))
    }

    @Test
    fun onlyOneLayoutIsLeft() {
        assertEquals(1, CcLayout.entries.size)
        assertEquals(1, CcPresets.all.size)
    }

    @Test
    fun mainPageMatchesTheReference() {
        val main = CcPresets.get(CcLayout.Hiosly).items.filter { it.page == 0 }
        // Top row of the iOS 26 reference: the 2x2 connectivity block on the left, Now Playing on the right.
        assertEquals(1, main.count { it.kind == ItemKind.Connectivity && it.x == 34f && it.y == 70f })
        assertEquals(1, main.count { it.kind == ItemKind.MediaCompact && it.x == 187f && it.y == 70f })
        // Both sliders sit in the right column, as a pair.
        assertEquals(1, main.count { it.kind == ItemKind.Brightness })
        assertEquals(1, main.count { it.kind == ItemKind.Volume })
        // Rotation lock + screen mirroring beside the sliders, Focus underneath them, then stopwatch, calculator,
        // camera and QR in one row and the flashlight below (every one of them can be swapped in Edit tiles).
        assertEquals(
            listOf("rotlock", "mirror", "timer", "calculator", "camera", "qr", "flashlight"),
            main.filter { it.kind == ItemKind.Round }.map { it.tile },
        )
        assertEquals(listOf("dnd"), main.filter { it.kind == ItemKind.Pill }.map { it.tile })
    }

    @Test
    fun extraShortcutsStartEmptyOnPageOne() {
        val preset = CcPresets.get(CcLayout.Hiosly)
        val extra = preset.items.filter { it.page == 1 }
        assertTrue(extra.isNotEmpty())
        assertTrue("page 1 ships with no tiles", extra.all { it.tile == null })
        // Defaults are only the page-0 tiles; the empty slots are room to add more later.
        assertEquals(1, preset.defaults().highlight.size)
        assertEquals(7, preset.defaults().grid.size)
        assertTrue(preset.pillSlots > preset.defaults().highlight.size)
        assertTrue(preset.roundSlots > preset.defaults().grid.size)
    }

    @Test
    fun everyLayoutHasAPresetThatFitsTheScreen() {
        CcLayout.entries.forEach { layout ->
            val preset = CcPresets.get(layout)
            assertTrue(preset.items.isNotEmpty())
            preset.items.forEach {
                assertTrue("$layout ${it.kind} right edge", it.x + it.w <= 360f)
                assertTrue("$layout ${it.kind} bottom edge", it.y + it.h <= CcPresets.DESIGN_HEIGHT)
            }
            // The sliders always come as a pair.
            assertEquals(preset.items.count { it.kind == ItemKind.Brightness }, preset.items.count { it.kind == ItemKind.Volume })
        }
    }

    @Test
    fun layoutPickerShowsEveryTileOfEveryLayout() {
        CcPresets.all.forEach { preset ->
            preset.items.mapNotNull { it.tile }.forEach {
                assertTrue("${preset.layout} tile $it has no preview", PreviewTiles.states.containsKey(it))
            }
        }
        listOf("airplane", "hotspot", "wifi", "cell", "bt", "datasaver").forEach {
            assertTrue("connectivity block tile $it has no preview", PreviewTiles.states.containsKey(it))
        }
    }

    @Test
    fun oneIconAndOneAccentPerTileInEveryLayout() {
        // The airplane is the plain upright glyph and the hotspot the broken link, wherever they are drawn.
        assertSame(Icons.Rounded.AirplanemodeActive, tileIcon(PreviewTiles.states.getValue("airplane")))
        assertSame(Icons.Rounded.LinkOff, tileIcon(PreviewTiles.states.getValue("hotspot")))
        assertSame(IosIcons.Wifi, tileIcon(PreviewTiles.states.getValue("wifi")))
        assertSame(IosIcons.Cellular, tileIcon(PreviewTiles.states.getValue("cell")))
        assertSame(IosIcons.Bluetooth, tileIcon(PreviewTiles.states.getValue("bt")))
        assertEquals(G.orange, tileAccent("airplane"))
        assertEquals(G.blue, tileAccent("wifi"))
    }

    @Test
    fun notificationTextFollowsTheBackdrop() {
        assertTrue(ShadeBackdrop.isLight(0.9f, 0.1f))
        assertFalse(ShadeBackdrop.isLight(0.2f, 0f))
        // A heavy dim scrim makes even a bright wallpaper dark again.
        assertFalse(ShadeBackdrop.isLight(0.9f, 0.85f))
    }

    @Test
    fun noDashedPlusSlotAnyMore() {
        // Every slot either ships with a tile or is an empty slot on the shortcuts page (page 1), never on the main page.
        val main = CcPresets.get(CcLayout.Hiosly).items.filter { it.page == 0 }
        assertTrue(main.filter { it.kind == ItemKind.Round || it.kind == ItemKind.Pill }.all { it.tile != null })
    }

    @Test
    fun editTilesDefaultsFillTheShippedSlots() {
        CcPresets.all.forEach { preset ->
            val d = preset.defaults()
            // Only slots that ship with a tile are filled; the rest stay free for the user.
            assertEquals("${preset.layout} wide", preset.items.count { it.kind == ItemKind.Pill && it.tile != null }, d.highlight.size)
            assertEquals("${preset.layout} round", preset.items.count { it.kind == ItemKind.Round && it.tile != null }, d.grid.size)
            assertTrue("${preset.layout} no tile in both lists", d.highlight.none { it in d.grid })
        }
    }
}
