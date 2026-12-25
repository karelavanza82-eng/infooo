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
    /** Height the layout fits in (the last tile of page 0 ends near 502). */
    const val DESIGN_HEIGHT = 690f

    private fun pill(id: String?, x: Float, y: Float, h: Float = 62f, page: Int = 0) =
        CcItem(ItemKind.Pill, x, y, 138f, h, id, page)
    private fun round(id: String?, x: Float, y: Float, page: Int = 0) = CcItem(ItemKind.Round, x, y, 62f, 62f, id, page)

    // Column x positions: two 138dp columns with a 15dp gap inside the 291dp content width.
    private const val L = 34f
    private const val R = 187f

    /**
     * Copied from the iOS 26 reference photo:
     *  - top: the connectivity block (airplane, hotspot, big Wi-Fi + four small buttons) next to Now Playing
     *  - rotation lock + screen mirroring, the Focus pill, and the brightness / volume sliders on the right
     *  - a row of four round tiles (stopwatch, calculator, camera, flashlight) in one line
     * Every round / wide tile is a slot: Edit tiles can swap any of them (stopwatch, calculator ... or an app).
     * There is NO dashed + slot any more. Tiles added with the + at the top left continue on the shortcuts page.
     */
    private val hiosly = CcPreset(
        CcLayout.Hiosly,
        "iOS 26: blok konektivitas dan musik di atas, rotation lock + mirroring, Focus, dua slider, lalu tile bulat yang bisa diganti",
        topButtons = true,
        items = listOf(
            // ---- page 0: same arrangement as the iOS 26 reference photo ----------------
            CcItem(ItemKind.Connectivity, L, 70f, 138f, 138f),
            CcItem(ItemKind.MediaCompact, R, 70f, 138f, 138f),
            round("rotlock", L, 216f), round("mirror", L + 76f, 216f),
            pill("dnd", L, 292f, 62f),
            // Kapsul selebar tile bulat, setinggi blok konektivitas (rasio ~2,23 seperti iOS).
            CcItem(ItemKind.Brightness, R, 216f, 62f, 138f),
            CcItem(ItemKind.Volume, R + 76f, 216f, 62f, 138f),
            round("timer", 34f, 368f), round("calculator", 110f, 368f), round("camera", 187f, 368f),
            round("flashlight", 263f, 368f),
            // ---- page 1 (rail: note icon): empty slots that tiles / apps added from the editor fill, in order ----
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

    fun get(layout: CcLayout): CcPreset = all.firstOrNull { it.layout == layout } ?: all.first()

    /** Every tile the layout shows, so the shade keeps their state fresh. */
    val allTileIds: List<String> = all.flatMap { p -> p.items.mapNotNull { it.tile } }.distinct()
}
