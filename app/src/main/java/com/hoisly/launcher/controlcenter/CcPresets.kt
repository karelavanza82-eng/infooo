package com.hoisly.launcher.controlcenter

/** What a block of the Control Center layout is. */
enum class ItemKind { Pill, Round, Connectivity, MediaWide, MediaCompact, Brightness, Volume }

/**
 * One block placed in reference dp (a 360dp-wide portrait screen).
 * [tile] is the default tile id of Pill / Round blocks (null = empty slot the user can fill later).
 * [page] 0 = the main page, 1 = the extra "Shortcuts" page the user fills through the + button.
 */
data class CcItem(
    val kind: ItemKind, val x: Float, val y: Float, val w: Float, val h: Float,
    val tile: String? = null, val page: Int = 0,
)

/** Only one layout is left: the iOS-style one. The enum stays so old saved names still resolve. */
enum class CcLayout(val title: String) {
    Hiosly("Hiosly");

    companion object {
        /** Unknown or old names (Hiosly2..4, "Ios", "MusicTop"...) map to the one layout. */
        fun fromStored(name: String?): CcLayout = entries.firstOrNull { it.name == name } ?: Hiosly
    }
}

class CcPreset(val layout: CcLayout, val description: String, val topButtons: Boolean, val items: List<CcItem>) {
    /** Wide-tile slots and round-tile slots: what the Edit tiles screen fills, in reading order. */
    val pillSlots: Int get() = items.count { it.kind == ItemKind.Pill }
    val roundSlots: Int get() = items.count { it.kind == ItemKind.Round }

    /** The tiles this layout ships with (also what "Reset" in Edit tiles goes back to). */
    fun defaults() = TileLayout(
        highlight = items.filter { it.kind == ItemKind.Pill }.mapNotNull { it.tile },
        grid = items.filter { it.kind == ItemKind.Round }.mapNotNull { it.tile },
    )
}

object CcPresets {
    /** Height the layout fits in (the last tile ends near 626). */
    const val DESIGN_HEIGHT = 690f

    private fun pill(id: String?, x: Float, y: Float, h: Float = 62f, page: Int = 0) =
        CcItem(ItemKind.Pill, x, y, 138f, h, id, page)
    private fun round(id: String?, x: Float, y: Float, page: Int = 0) = CcItem(ItemKind.Round, x, y, 62f, 62f, id, page)

    // Column x positions: two 138dp columns with a 15dp gap inside the 291dp content width.
    private const val L = 34f
    private const val R = 187f

    /**
     * iOS Control Center reference layout:
     * - top: connectivity cluster at left and Now Playing card at right
     * - middle: rotation lock + screen mirroring on the left, brightness + volume sliders on the right
     * - lower: Focus pill, four round controls, then QR scanner
     * The + button is always rendered on this main page by PresetCanvas.
     */
    private val hiosly = CcPreset(
        CcLayout.Hiosly, "Konektivitas dan musik di atas, slider vertikal, Focus, dan shortcut bulat", topButtons = true,
        items = listOf(
            // Top modules: 2x2 connectivity and Now Playing.
            CcItem(ItemKind.Connectivity, L, 60f, 138f, 138f),
            CcItem(ItemKind.MediaWide, R, 60f, 138f, 138f),

            // Second band: two round controls on the left, vertical sliders on the right.
            round("rotlock", L, 218f),
            round("mirror", 110f, 218f),
            CcItem(ItemKind.Brightness, R, 218f, 65f, 145f),
            CcItem(ItemKind.Volume, 263f, 218f, 65f, 145f),

            // Focus and the quick actions row, matching the reference order.
            pill("dnd", L, 300f, 62f),
            round("flashlight", L, 380f),
            round("timer", 110f, 380f),
            round("calculator", 187f, 380f),
            round("camera", 263f, 380f),
            round("qr", L, 456f),

            // Extra shortcut page remains available for overflow; the main page owns the + button.
            round(null, 34f, 70f, 1), round(null, 110f, 70f, 1), round(null, 187f, 70f, 1), round(null, 263f, 70f, 1),
            round(null, 34f, 146f, 1), round(null, 110f, 146f, 1), round(null, 187f, 146f, 1), round(null, 263f, 146f, 1),
            round(null, 34f, 222f, 1), round(null, 110f, 222f, 1), round(null, 187f, 222f, 1), round(null, 263f, 222f, 1),
            round(null, 34f, 298f, 1), round(null, 110f, 298f, 1), round(null, 187f, 298f, 1), round(null, 263f, 298f, 1),
            pill(null, L, 382f, page = 1), pill(null, R, 382f, page = 1),
            pill(null, L, 452f, page = 1), pill(null, R, 452f, page = 1),
        ),
    )

    val all: List<CcPreset> = listOf(hiosly)

    fun get(layout: CcLayout): CcPreset = all.first { it.layout == layout }

    /** Every tile the layout shows, so the shade keeps their state fresh. */
    val allTileIds: List<String> = all.flatMap { p -> p.items.mapNotNull { it.tile } }.distinct()
}
