package com.hoisly.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetQuoteJsonTest {
    private fun layout(vararg widgets: WidgetItem) = LayoutData(listOf(widgets.toList()), emptyList(), today = emptyList())

    @Test
    fun quoteTextAndAuthorSurviveSaveAndLoad() {
        val quote = WidgetItem("q", WidgetKind.Quote, WidgetSize.Medium, quoteText = "Stay humble", quoteAuthor = "Me")
        val parsed = layoutFromJson(layout(quote).toJson(), GridSpec.Default)!!
        assertEquals(quote, parsed.pages[0][0])
    }

    @Test
    fun quoteWithoutOwnTextKeepsTheDailyQuote() {
        val quote = WidgetItem("q", WidgetKind.Quote, WidgetSize.Small)
        val parsed = layoutFromJson(layout(quote).toJson(), GridSpec.Default)!!
        assertNull((parsed.pages[0][0] as WidgetItem).quoteText)
    }

    @Test
    fun newKindsKeepTheirSizesAndOldHiosly2LayoutsStillLoad() {
        val sun = WidgetItem("s", WidgetKind.SunProgress, WidgetSize.Large)
        val prayer = WidgetItem("p", WidgetKind.Prayer, WidgetSize.Medium)
        assertEquals(listOf<HomeItem>(sun, prayer), layoutFromJson(layout(sun, prayer).toJson(), GridSpec.Default)!!.pages.flatten())
        // A layout saved by a build with Hiosly 2 designs: the clock has "variant": 2 and loads as the single design now.
        val old = layout(WidgetItem("c", WidgetKind.Clock, WidgetSize.Small)).toJson().replace("\"variant\":1", "\"variant\":2")
        assertEquals(1, (layoutFromJson(old, GridSpec.Default)!!.pages[0][0] as WidgetItem).variant)
    }

    @Test
    fun removedColourOfTheDayWidgetIsDroppedFromOldLayouts() {
        val json = layout(WidgetItem("c", WidgetKind.Clock, WidgetSize.Small)).toJson().replace("\"CLOCK\"", "\"ColorDay\"").replace("\"Clock\"", "\"ColorDay\"")
        assertEquals(0, layoutFromJson(json, GridSpec.Default)!!.pages.flatten().filterIsInstance<WidgetItem>().size)
    }

    @Test
    fun digitalClockKeepsItsStyleAndOnlyComesSmall() {
        val clock = WidgetItem("d", WidgetKind.DigitalClock, WidgetSize.Small, visualStyle = WidgetVisualStyle.LiquidLight)
        assertEquals(listOf(WidgetSize.Small, WidgetSize.Medium), WidgetKind.DigitalClock.sizes)
        assertEquals(clock, layoutFromJson(layout(clock).toJson(), GridSpec.Default)!!.pages[0][0])
        // A size it does not come in falls back to the one it has.
        val wide = layout(clock).toJson().replace("\"size\":\"Small\"", "\"size\":\"Large\"")
        assertEquals(WidgetSize.Small, (layoutFromJson(wide, GridSpec.Default)!!.pages[0][0] as WidgetItem).size)
    }
}
