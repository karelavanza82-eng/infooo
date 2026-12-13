package com.hoisly.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPhotoAndColorTest {
    @Test
    fun onlyReallySeeThroughPicturesCountAsTransparent() {
        assertFalse(hasClearPixel(100, 100) { _, _ -> 255 })
        assertTrue(hasClearPixel(100, 100) { x, y -> if (x == 0 && y == 0) 0 else 255 })
        assertFalse(hasClearPixel(0, 0) { _, _ -> 0 })
    }

    @Test
    fun textColourAndCountdownListSurviveSaveAndLoad() {
        val clock = WidgetItem("c", WidgetKind.Clock, WidgetSize.Small, textColor = WidgetTextColor.Colorful)
        val list = WidgetItem("l", WidgetKind.CountdownList, WidgetSize.Medium, quoteText = "a\nb\nc")
        val layout = LayoutData(listOf(listOf(clock, list)), emptyList(), today = emptyList())
        assertEquals(listOf<HomeItem>(clock, list), layoutFromJson(layout.toJson(), GridSpec.Default)!!.pages.flatten())
    }
}
