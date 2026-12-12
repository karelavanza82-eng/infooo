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
    fun mainPageMatchesTheVideoReference() {
        val main = CcPresets.get(CcLayout.Hiosly).items.filter { it.page == 0 }
        // Left column: four wide tiles. Right column: music card and the two sliders.
        assertEquals(listOf("wifi", "bt", "cell", "quickshare"), main.filter { it.kind == ItemKind.Pill && it.x == 34f && it.y < 300f }.map { it.tile })
        assertEquals(0, main.count { it.kind == ItemKind.Connectivity })
        assertEquals(1, main.count { it.kind == ItemKind.MediaCompact && it.x == 187f && it.y == 70f })
        assertEquals(1, main.count { it.kind == ItemKind.Brightness })
        assertEquals(1, main.count { it.kind == ItemKind.Volume })
        // First row of round tiles, then three rows of two wide tiles.
        assertEquals(
            listOf("rotlock", "camera", "screenrecord", "qr"),
            main.filter { it.kind == ItemKind.Round && it.tile != null }.map { it.tile },
        )
        assertEquals(
            listOf("flashlight", "dnd", "shazam", "hotspot", "battery", "airplane"),
            main.filter { it.kind == ItemKind.Pill && it.y >= 384f }.map { it.tile },
        )
    }

    @Test
    fun shortcutSlotsLiveOnTheMainPage() {
        val preset = CcPresets.get(CcLayout.Hiosly)
        // Shortcuts are added straight from the main page: no second page any more.
        assertTrue(preset.items.all { it.page == 0 })
        val empty = preset.items.filter { it.kind == ItemKind.Round && it.tile == null }
        assertEquals(8, empty.size)
        assertEquals(10, preset.defaults().highlight.size)
        assertEquals(4, preset.defaults().grid.size)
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
