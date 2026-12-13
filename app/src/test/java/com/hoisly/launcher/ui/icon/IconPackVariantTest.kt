package com.hoisly.launcher.ui.icon

import com.hoisly.launcher.settings.SettingsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconPackVariantTest {
    @Test
    fun bundledPackIdsAreUniqueAndResolve() {
        val ids = IosIconPack.Variant.entries.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        IosIconPack.Variant.entries.forEach { assertEquals(it, IosIconPack.Variant.fromId(it.id)) }
    }

    @Test
    fun installedPackageNamesAreNeverBundledVariants() {
        assertNull(IosIconPack.Variant.fromId("com.some.iconpack"))
        assertNull(IosIconPack.Variant.fromId(null))
        assertNotNull(IosIconPack.Variant.fromId("hoisly:ios-liquid"))
    }

    @Test
    fun oldBundledIdsMapToTheWhiteGlassPack() {
        listOf("hoisly:ios-light", "hoisly:ios-dark", "hoisly:ios-liquid", "hoisly:ios-white").forEach {
            assertEquals(IosIconPack.Variant.White, IosIconPack.Variant.fromId(it))
        }
    }

    @Test
    fun hoisly2FrostedIsABundledVariantOfItsOwn() {
        assertEquals(IosIconPack.Variant.Frosted, IosIconPack.Variant.fromId("hoisly:ios-frosted"))
        assertTrue(IosIconPack.Variant.entries.size >= 2)
    }

    @Test
    fun iconScaleReachesThreeHundredPercent() {
        assertEquals(3f, SettingsState.MAX_ICON_SCALE)
        assertEquals(3f, SettingsState(iconScale = 9f).sanitized().iconScale)
        assertTrue(SettingsState(iconScale = 2.5f).sanitized().iconScale == 2.5f)
    }
}
