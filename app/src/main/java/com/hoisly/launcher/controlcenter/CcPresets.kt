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
     * Copied from the reference control center:
     *  - left: four wide tiles (Wi-Fi, Bluetooth, Cellular, share) next to Now Playing and the two sliders
     *  - a row of four round shortcuts
     *  - three rows of two wide tiles
     * Page 1 is empty on purpose: everything the user adds with + lands there.
     */
    private val hiosly = CcPreset(
        CcLayout.Hiosly, "Tile lebar di kiri, musik dan dua slider di kanan, empat tombol bulat, lalu tile lebar", topButtons = true,
        items = listOf(
            // ---- page 0 --------------------------------------------------------------
            pill("wifi", L, 70f, 60f), pill("bt", L, 138f, 60f), pill("cell", L, 206f, 60f), pill("quickshare", L, 274f, 60f),
            CcItem(ItemKind.MediaCompact, R, 70f, 138f, 138f),
            CcItem(ItemKind.Brightness, R, 216f, 65f, 118f),
            CcItem(ItemKind.Volume, R + 73f, 216f, 65f, 118f),
            round("rotlock", 34f, 348f), round("camera", 110f, 348f), round("screenrecord", 187f, 348f), round("qr", 263f, 348f),
            pill("flashlight", L, 424f), pill("dnd", R, 424f),
            pill("shazam", L, 494f), pill("hotspot", R, 494f),
            pill("battery", L, 564f), pill("airplane", R, 564f),
            // ---- page 1: empty slots, filled from "Atur Control Center" (+) ---------------
            round(null, 34f, 70f, 1), round(null, 110f, 70f, 1), round(null, 187f, 70f, 1), round(null, 263f, 70f, 1),
            round(null, 34f, 146f, 1), round(null, 110f, 146f, 1), round(null, 187f, 146f, 1), round(null, 263f, 146f, 1),
            round(null, 34f, 222f, 1), round(null, 110f, 222f, 1), round(null, 187f, 222f, 1), round(null, 263f, 222f, 1),
            round(null, 34f, 298f, 1), round(null, 110f, 298f, 1), round(null, 187f, 298f, 1), round(null, 263f, 298f, 1),
            pill(null, L, 382f, page = 1), pill(null, R, 382f, page = 1),
            pill(null, L, 452f, page = 1), pill(null, R, 452f, page = 1),
            pill(null, L, 522f, page = 1), pill(null, R, 522f, page = 1),
        ),
    )

    val all: List<CcPreset> = listOf(hiosly)

    fun get(layout: CcLayout): CcPreset = all.first { it.layout == layout }

    /** Every tile the layout shows, so the shade keeps their state fresh. */
    val allTileIds: List<String> = all.flatMap { p -> p.items.mapNotNull { it.tile } }.distinct()
}
