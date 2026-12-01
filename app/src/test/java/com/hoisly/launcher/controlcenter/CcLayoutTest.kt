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
    fun unknownOrOldNamesFallBackToFirstPreset() {
        assertEquals(CcLayout.Hiosly1, CcLayout.fromStored(null))
        assertEquals(CcLayout.Hiosly1, CcLayout.fromStored("Ios"))
        assertEquals(CcLayout.Hiosly1, CcLayout.fromStored("MusicTop"))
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
    fun editTilesDefaultsFillExactlyTheSlotsOfEachLayout() {
        CcPresets.all.forEach { preset ->
            val d = preset.defaults()
            assertEquals("${preset.layout} wide", preset.pillSlots, d.highlight.size)
            assertEquals("${preset.layout} round", preset.roundSlots, d.grid.size)
            assertTrue("${preset.layout} no tile in both lists", d.highlight.none { it in d.grid })
        }
    }
}
