package com.hoisly.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetShareTest {
    @Test
    fun roundTripReassemblesFramesInAnyOrderAndKeepsOnlyShareableSettings() {
        val built = PresetShare.build(
            name = "Midnight Blue",
            layoutJson = "{\"pages\":2,\"widgets\":[]}",
            settings = mapOf(
                "icon_pack_package" to "com.example.icons",
                "glass_mode" to "frosted",
                "hidden_apps" to setOf("com.private.app"),
                "custom_labels" to "{\"com.private.app\":\"Secret\"}",
                "pin_code" to "1234",
                "onboarding_done" to true,
                "unknown_personal_setting" to "do-not-share",
            ),
        )

        assertTrue(built.frames.isNotEmpty())
        assertFalse(built.tooBig)
        val assembler = PresetShare.Assembler()
        built.frames.asReversed().forEach { encoded ->
            val frame = PresetShare.parseFrame(encoded)
            assertNotNull(frame)
            assertTrue(assembler.add(frame!!))
        }

        assertTrue(assembler.isComplete)
        val shared = assembler.result()
        assertNotNull(shared)
        assertEquals("Midnight Blue", shared!!.name)
        assertEquals("{\"pages\":2,\"widgets\":[]}", shared.layoutJson)
        assertEquals("com.example.icons", shared.settings["icon_pack_package"])
        assertEquals("frosted", shared.settings["glass_mode"])
        assertFalse(shared.settings.containsKey("hidden_apps"))
        assertFalse(shared.settings.containsKey("custom_labels"))
        assertFalse(shared.settings.containsKey("pin_code"))
        assertFalse(shared.settings.containsKey("onboarding_done"))
        assertFalse(shared.settings.containsKey("unknown_personal_setting"))
        assertNull(shared.wallpaper)
        assertTrue(shared.photos.isEmpty())
        assertTrue(shared.icons.isEmpty())
    }

    @Test
    fun sharedLayoutDropsPersonalMediaAndDeviceBoundWidgetsButKeepsWidgetPositions() {
        val photo = WidgetItem("photo-widget", WidgetKind.Photo, WidgetSize.Small, photo = 123L)
        val quote = WidgetItem("quote-widget", WidgetKind.Quote, WidgetSize.Small, quoteText = "Private note", quoteAuthor = "Me")
        val stack = WidgetStack(
            "stack-widget", WidgetSize.Small,
            listOf(
                WidgetItem("stack-photo", WidgetKind.Photo, WidgetSize.Small, photo = 456L),
                WidgetItem("stack-clock", WidgetKind.Clock, WidgetSize.Small),
            ),
        )
        val hosted = AppWidgetItem("hosted-widget", 42, "com.example/.WidgetProvider", Span(2, 2))
        val mixedStack = WidgetStack(
            "mixed-stack", WidgetSize.Small,
            listOf(WidgetItem("mixed-child", WidgetKind.Clock, WidgetSize.Small), AppWidgetItem("mixed-hosted", 43, "com.example/.OtherProvider", Span(2, 2))),
        )
        val layout = LayoutData(
            pages = listOf(listOf(AppItem("com.example.app"), photo, quote, hosted, stack, mixedStack)),
            dock = emptyList(),
            removed = setOf("com.private.removed"),
            cells = mapOf("photo-widget" to 1, "quote-widget" to 2, "hosted-widget" to 3, "stack-widget" to 4, "mixed-stack" to 5),
            known = setOf("com.example.app", "com.private.removed"),
        )

        val shared = PresetShare.shareSafeLayout(layout)
        val widgets = shared.pages.flatten().filterIsInstance<WidgetItem>()
        assertNull(widgets.first { it.id == "photo-widget" }.photo)
        assertNull(widgets.first { it.id == "quote-widget" }.quoteText)
        assertNull(widgets.first { it.id == "quote-widget" }.quoteAuthor)
        assertFalse(shared.pages.flatten().any { it is AppWidgetItem })
        val sharedStack = shared.pages.flatten().filterIsInstance<WidgetStack>().single()
        assertNull((sharedStack.items.first { it.id == "stack-photo" } as WidgetItem).photo)
        assertTrue(shared.removed.isEmpty())
        assertNull(shared.known)
        assertFalse(shared.cells.containsKey("hosted-widget"))
        assertTrue(shared.cells.containsKey("stack-widget"))
        assertEquals(5, shared.cells["mixed-child"] ?: -1)
    }

    @Test
    fun parserRejectsFrameCountsOutsideSupportedLimitAndOversizedChunks() {
        assertNull(PresetShare.parseFrame("HSLY1|abc|0|61|AQ"))
        assertNull(PresetShare.parseFrame("HSLY1|abc|0|1|${"A".repeat(900)}"))
        assertNull(PresetShare.parseFrame("HSLY1|bad session|0|1|AQ"))
    }

    @Test
    fun assemblerDoesNotReplaceAnAlreadyReceivedFrame() {
        val assembler = PresetShare.Assembler()
        val first = PresetShare.Frame("session", 0, 2, byteArrayOf(1, 2, 3))
        val conflicting = PresetShare.Frame("session", 0, 2, byteArrayOf(9, 9, 9))
        assertTrue(assembler.add(first))
        assertFalse(assembler.add(conflicting))
        assertEquals(1, assembler.received)
        assertFalse(assembler.isComplete)
    }

    @Test
    fun assemblerResetsWhenAnotherShareSessionStarts() {
        val assembler = PresetShare.Assembler()
        assertTrue(assembler.add(PresetShare.Frame("first", 0, 2, byteArrayOf(1))))
        assertTrue(assembler.add(PresetShare.Frame("second", 0, 1, byteArrayOf(2))))
        assertEquals(1, assembler.received)
        assertEquals(1, assembler.expected)
        assertTrue(assembler.isComplete)
    }
}
