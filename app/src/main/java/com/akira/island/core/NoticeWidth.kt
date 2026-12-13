package com.akira.island.core

/**
 * Tells the status bar when the island has really started to widen for a notification, so the bar
 * steps aside at that exact moment: not earlier (notice posted, island still idle) and not later.
 * Fed with the island's width on every layout; the result is [IslandBus.noticeWidening].
 */
object NoticeWidth {
    private const val GROWTH_PX = 2f

    private var lastWidth = 0f
    private var baseline = 0f
    private var noticeWas = false

    fun onWidth(widthPx: Float, noticeShowing: Boolean) {
        // Width just before the notice appeared is what the island has to outgrow.
        if (noticeShowing && !noticeWas) baseline = lastWidth
        noticeWas = noticeShowing
        lastWidth = widthPx
        val wide = widthPx > baseline + GROWTH_PX
        val next = if (noticeShowing) wide else IslandBus.noticeWidening.value && wide
        if (IslandBus.noticeWidening.value != next) IslandBus.noticeWidening.value = next
    }
}
