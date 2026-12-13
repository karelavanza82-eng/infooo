package com.hoisly.launcher.ui.widgets

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class CountdownTest {
    private val words = RefWords("days", "years old", "Passed", "In")
    private val now = LocalDateTime.of(2026, 7, 2, 12, 0)
    private val today = now.toLocalDate().toEpochDay()
    private fun config(mode: RefMode, day: Long, start: Long = today) =
        RefConfig("Trip", day, mode, RefPalette.BLUE, RefText.COLORFUL, "x", start)

    @Test
    fun configSurvivesEncodingAndSeparatorsAreStripped() {
        val cfg = config(RefMode.EVENT, today + 10, today - 3)
        assertEquals(cfg, RefConfig.parse(cfg.encode()))
        assertEquals("a b c", RefConfig.parse(cfg.copy(title = "a|b\nc").encode()).title)
    }

    @Test
    fun emptyTitleIsKeptOnlyWhileEditing() {
        val raw = config(RefMode.PASSED, today).copy(title = "").encode()
        assertEquals("", RefConfig.parse(raw, keepBlank = true).title)
        assertEquals("Work from home", RefConfig.parse(raw).title)
    }

    @Test
    fun listKeepsThreeRowsAndFillsMissingOnes() {
        val first = config(RefMode.UNTIL, today + 1)
        val rows = refRows(first.encode())
        assertEquals(REF_LIST_ROWS, rows.size)
        assertEquals(first, rows[0])
        assertEquals(RefMode.YEAR, rows[1].mode)
    }

    @Test
    fun eventProgressRunsFromStartToTarget() {
        val half = refValue(config(RefMode.EVENT, today + 5, today - 5), now, words)
        assertEquals("5", half.number)
        assertEquals(0.5f, half.fraction!!, 0.001f)
        assertEquals(1f, refValue(config(RefMode.EVENT, today - 1, today - 5), now, words).fraction!!, 0.001f)
    }

    @Test
    fun passedDaysNeverGoNegative() {
        assertEquals("239", refValue(config(RefMode.PASSED, today - 239), now, words).number)
        assertEquals("0", refValue(config(RefMode.PASSED, LocalDate.of(2027, 1, 1).toEpochDay()), now, words).number)
    }
}
