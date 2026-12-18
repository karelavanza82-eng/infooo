package com.hoisly.launcher.ui.icon

import com.hoisly.launcher.settings.SettingsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PackColorTest {
    @Test
    fun defaultIsNoneAndAddsNothingToTheCacheKey() {
        assertTrue(PackColor.None.isNone)
        assertEquals("", PackColor.None.key)
    }

    @Test
    fun anyAdjustmentChangesTheCacheKey() {
        val a = PackColor(tintAmount = 1f)
        assertFalse(a.isNone)
        assertNotEquals(a.key, a.copy(hue = 30f).key)
        assertNotEquals(a.key, a.copy(tint = 0xFFFF5A5F.toInt()).key)
    }

    @Test
    fun settingsAreClamped() {
        val s = SettingsState(packHue = 999f, packSaturation = -3f, packBrightness = 9f, packTintAmount = Float.NaN).sanitized()
        assertEquals(180f, s.packHue)
        assertEquals(0f, s.packSaturation)
        assertEquals(0.5f, s.packBrightness)
        assertEquals(0f, s.packTintAmount)
    }

    /** 100x100 icon: rounded-ish dark tile (corners transparent), grey glyph square in the middle. */
    private fun darkTileWithGreyGlyph(): IntArray {
        val s = 100
        val px = IntArray(s * s)
        for (y in 0 until s) for (x in 0 until s) {
            val corner = (x < 6 || x >= 94) && (y < 6 || y >= 94)
            px[y * s + x] = if (corner) 0 else 0xFF101012.toInt()
        }
        for (y in 38 until 62) for (x in 38 until 62) px[y * s + x] = 0xFF8E8E93.toInt()
        return px
    }

    @Test
    fun tintRecoloursOnlyTheTileAndKeepsTheGlyph() {
        val px = darkTileWithGreyGlyph()
        assertTrue(recolorTile(px, 100, 100, 0xFFFF0000.toInt(), 1f))
        val tile = px[20 * 100 + 20]
        val r = (tile shr 16) and 0xFF; val g = (tile shr 8) and 0xFF; val b = tile and 0xFF
        assertTrue("tile must be clearly red, was #${Integer.toHexString(tile)}", r > 180 && g < 60 && b < 60)
        assertEquals(0xFF8E8E93.toInt(), px[50 * 100 + 50])
        assertEquals(0, px[1 * 100 + 1])
    }

    @Test
    fun iconWithoutATileIsLeftAlone() {
        val px = IntArray(100 * 100)
        for (y in 40 until 60) for (x in 40 until 60) px[y * 100 + x] = 0xFFFFFFFF.toInt()
        val copy = px.copyOf()
        assertFalse(recolorTile(px, 100, 100, 0xFFFF0000.toInt(), 1f))
        assertTrue(px.contentEquals(copy))
    }

    @Test
    fun blackTileBecomesTheTintAndWhiteGlyphStays() {
        val n = 100
        val px = IntArray(n * n)
        for (y in 5 until 95) for (x in 5 until 95) {
            val l = 10 + (y - 5) * 20 / 90 // black gradient, 10..30
            px[y * n + x] = (0xFF shl 24) or (l shl 16) or (l shl 8) or l
        }
        for (y in 40..60) for (x in 40..60) px[y * n + x] = 0xFFFFFFFF.toInt()
        assertTrue(recolorDarkTile(px, n, n, 0xFF00807C.toInt(), 1f))
        val tile = px[20 * n + 20]
        val r = (tile shr 16) and 0xFF; val g = (tile shr 8) and 0xFF
        assertTrue("black must turn teal, was #${Integer.toHexString(tile)}", g > 60 && g > r * 3)
        assertTrue("glyph must stay bright", ((px[50 * n + 50] shr 16) and 0xFF) > 200)
    }

    @Test
    fun lightTileIsNotTreatedAsBlack() {
        val n = 100
        val px = IntArray(n * n) { 0xFFEFEFEF.toInt() }
        assertFalse(recolorDarkTile(px, n, n, 0xFF00807C.toInt(), 1f))
    }
}
