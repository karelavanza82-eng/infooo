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
    /** Height the layout fits in (the last shortcut row ends near 712). */
    const val DESIGN_HEIGHT = 730f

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
        CcLayout.Hiosly,
        "iOS 26: empat tile lebar di kiri, musik dan dua slider di kanan, tile bulat, tile lebar dua kolom, lalu baris shortcut (+)",
        topButtons = true,
        items = listOf(
            // ---- left column: four wide tiles (Wi-Fi, Bluetooth, Cellular, AirDrop) ----
            pill("wifi", L, 70f, 52f), pill("bt", L, 130f, 52f), pill("cell", L, 190f, 52f), pill("quickshare", L, 250f, 52f),
            // ---- right column: music card, then brightness + volume ----
            CcItem(ItemKind.MediaCompact, R, 70f, 138f, 118f),
            CcItem(ItemKind.Brightness, R, 196f, 65f, 106f),
            CcItem(ItemKind.Volume, R + 73f, 196f, 65f, 106f),
            // ---- row of four round tiles ----
            round("rotlock", 34f, 312f), round("camera", 110f, 312f), round("screenrecord", 187f, 312f), round("qr", 263f, 312f),
            // ---- three rows of two wide tiles ----
            pill("flashlight", L, 384f, 56f), pill("dnd", R, 384f, 56f),
            pill("shazam", L, 448f, 56f), pill("hotspot", R, 448f, 56f),
            pill("battery", L, 512f, 56f), pill("airplane", R, 512f, 56f),
            // ---- shortcut rows on the MAIN page: the first free slot is the dashed + ----
            round(null, 34f, 582f), round(null, 110f, 582f), round(null, 187f, 582f), round(null, 263f, 582f),
            round(null, 34f, 650f), round(null, 110f, 650f), round(null, 187f, 650f), round(null, 263f, 650f),
        ),
    )

    val all: List<CcPreset> = listOf(hiosly)

    fun get(layout: CcLayout): CcPreset = all.firstOrNull { it.layout == layout } ?: all.first()

    /** Every tile the layout shows, so the shade keeps their state fresh. */
    val allTileIds: List<String> = all.flatMap { p -> p.items.mapNotNull { it.tile } }.distinct()
}
