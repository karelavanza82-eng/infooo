package com.hoisly.launcher.controlcenter

import org.junit.Assert.assertEquals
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
}
