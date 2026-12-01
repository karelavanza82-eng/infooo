package com.hoisly.launcher.controlcenter

/** What a block of a Control Center preset is. */
enum class ItemKind { Pill, Round, Connectivity, MediaWide, MediaCompact, Brightness, Volume }

/** One block placed in reference dp (a 360dp-wide portrait screen). [tile] is the tile id of Pill / Round blocks. */
data class CcItem(val kind: ItemKind, val x: Float, val y: Float, val w: Float, val h: Float, val tile: String? = null)

/** Built-in tile arrangements, copied from reference control centers. Only the arrangement: icons stay Hoisly's. */
enum class CcLayout(val title: String) {
    Hiosly1("Hiosly 1"),
    Hiosly2("Hiosly 2"),
    Hiosly3("Hiosly 3"),
    Hiosly4("Hiosly 4");

    companion object {
        /** Unknown or old names (earlier "Ios", "MusicTop"...) map to the first preset. */
        fun fromStored(name: String?): CcLayout = entries.firstOrNull { it.name == name } ?: Hiosly1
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
    /** Height all presets fit in (tiles end near 670). */
    const val DESIGN_HEIGHT = 690f

    /** Presets 2-4 start at the top edge in their reference; shifted down so the + and power buttons fit above them. */
    private fun List<CcItem>.down(dy: Float = 24f) = map { it.copy(y = it.y + dy) }

    private fun pill(id: String, x: Float, y: Float, w: Float = 138f, h: Float = 62f) = CcItem(ItemKind.Pill, x, y, w, h, id)
    private fun round(id: String, x: Float, y: Float, s: Float = 62f) = CcItem(ItemKind.Round, x, y, s, s, id)
    private fun media(x: Float, y: Float) = CcItem(ItemKind.MediaWide, x, y, 291f, 139f)
    private fun connect(x: Float, y: Float) = CcItem(ItemKind.Connectivity, x, y, 138f, 138f)
    private fun bright(x: Float, y: Float) = CcItem(ItemKind.Brightness, x, y, 62f, 138f)
    private fun volume(x: Float, y: Float) = CcItem(ItemKind.Volume, x, y, 62f, 138f)

    private val hiosly1 = CcPreset(
        CcLayout.Hiosly1, "Tile lebar, musik kecil di tengah di antara dua slider", topButtons = true,
        items = listOf(
            pill("wifi", 34f, 70f), pill("cell", 187f, 70f),
            pill("hotspot", 34f, 146f), pill("bt", 187f, 146f),
            round("rotlock", 34f, 221f), CcItem(ItemKind.MediaCompact, 111f, 221f, 138f, 138f), round("darkmode", 263f, 221f),
            bright(34f, 298f), volume(262f, 298f),
            pill("dnd", 111f, 374f),
            round("shazam", 34f, 450f), pill("airplane", 111f, 450f), round("flashlight", 263f, 450f),
            pill("battery", 34f, 526f), pill("screenrecord", 187f, 526f),
            pill("night", 34f, 602f), pill("extradim", 187f, 602f),
        ),
    )

    private val hiosly2 = CcPreset(
        CcLayout.Hiosly2, "Musik lebar di atas, blok konektivitas di kiri, slider di bawahnya", topButtons = true,
        items = listOf(
            media(34f, 47f),
            connect(34f, 200f), round("rotlock", 187f, 200f), round("alarm", 263f, 200f),
            pill("dnd", 187f, 277f),
            bright(34f, 354f), volume(110f, 354f), round("flashlight", 187f, 354f), round("calculator", 263f, 354f),
            pill("screenrecord", 187f, 430f),
            round("camera", 34f, 506f), round("mirror", 110f, 506f), pill("battery", 187f, 506f),
            round("qr", 34f, 583f), round("darkmode", 110f, 583f), pill("shazam", 187f, 583f),
        ).down(),
    )

    private val hiosly3 = CcPreset(
        CcLayout.Hiosly3, "Konektivitas dan slider di atas, musik lebar di tengah, tombol bulat di bawah", topButtons = true,
        items = listOf(
            connect(34f, 47f), bright(186f, 47f), volume(262f, 47f),
            media(34f, 200f),
            round("darkmode", 34f, 352f), round("airplane", 110f, 352f), round("hotspot", 186f, 352f), round("rotlock", 262f, 352f),
            round("battery", 34f, 428f), round("screenrecord", 110f, 428f), round("camera", 186f, 428f), round("shazam", 262f, 428f),
            pill("flashlight", 34f, 504f), pill("dnd", 186f, 504f),
        ).down(),
    )

    private val hiosly4 = CcPreset(
        CcLayout.Hiosly4, "Musik lebar di atas, daftar tile di kiri, slider dan tombol bulat di kanan", topButtons = true,
        items = listOf(
            media(34f, 47f),
            pill("wifi", 34f, 199f, h = 61f), pill("bt", 34f, 277f, h = 61f), pill("cell", 34f, 352f, h = 61f),
            pill("dnd", 34f, 429f, h = 61f), pill("battery", 34f, 505f, h = 61f),
            bright(187f, 199f), volume(263f, 199f),
            round("flashlight", 187f, 352f, 61f), round("rotlock", 263f, 352f, 61f),
            round("calculator", 187f, 429f, 61f), round("shazam", 263f, 429f, 61f),
            round("qr", 187f, 505f, 61f), round("alarm", 263f, 505f, 61f),
            round("night", 34f, 581f, 61f), round("screenrecord", 110f, 581f, 61f),
            round("camera", 187f, 581f, 61f), round("darkmode", 263f, 581f, 61f),
        ).down(),
    )

    val all: List<CcPreset> = listOf(hiosly1, hiosly2, hiosly3, hiosly4)

    fun get(layout: CcLayout): CcPreset = all.first { it.layout == layout }

    /** Every tile any preset shows, so the shade keeps their state fresh. */
    val allTileIds: List<String> = all.flatMap { p -> p.items.mapNotNull { it.tile } }.distinct()
}
