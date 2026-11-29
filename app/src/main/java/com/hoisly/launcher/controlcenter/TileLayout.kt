package com.hoisly.launcher.controlcenter

import android.content.Context
import android.os.Build
import android.content.pm.PackageManager
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

val LocalTileSizes = staticCompositionLocalOf<Map<String, Float>> { emptyMap() }

/** Which tiles are in the shade: up to five wide tiles on top, then up to fifteen round tiles in order. */
data class TileLayout(val highlight: List<String>, val grid: List<String>) {
    /** Tiles not placed anywhere, for the editor's "available" list. */
    fun unused(ctx: Context? = null): List<String> = TileCatalog.builtIn.filter { it !in highlight && it !in grid && (ctx == null || TileCatalog.isSupported(it, ctx)) }
}

/** Tiles of the iOS layout, in reading order: 4 wide, rotation lock, dark mode, DND, Shazam, airplane, torch, 4 wide. */
object IosSlots {
    val ids = listOf(
        "wifi", "cell", "hotspot", "bt",
        "rotlock", "darkmode", "dnd",
        "shazam", "airplane", "flashlight",
        "battery", "screenrecord", "night", "extradim",
    )
}

/** Every tile the shade knows, by id. App shortcuts ("app:<package>") are created on demand. */
object TileCatalog {
    /** Tiles that can be wide: they have an on/off state and a details screen. */
    val highlightable = listOf("battery", "dnd", "wifi", "bt", "cell", "nfc", "location", "darkmode", "airplane")

    val builtIn = listOf(
        "wifi", "bt", "cell", "flashlight", "airplane", "rotation", "quickshare", "night", "battery",
        "darkmode", "screenshot", "hotspot", "dnd", "location", "nfc", "datasaver", "camera_access",
        "mic_access", "caffeine", "extradim", "invert", "wallet", "alarm", "timer", "calculator", "camera",
        "screenrecord", "rotlock", "silent", "qr", "mirror", "shazam",
    )

    /** Hide controls that cannot exist on this device/API instead of offering dead shortcuts. */
    fun isSupported(id: String, ctx: Context): Boolean {
        val pm = ctx.packageManager
        return when (id) {
            "nfc" -> pm.hasSystemFeature(PackageManager.FEATURE_NFC)
            "camera_access", "mic_access" -> Build.VERSION.SDK_INT >= 31
            "screenrecord" -> Build.VERSION.SDK_INT >= 29
            "wallet" -> Build.VERSION.SDK_INT >= 30
            "quickshare" -> Build.VERSION.SDK_INT >= 29
            "hotspot" -> pm.hasSystemFeature(PackageManager.FEATURE_WIFI)
            "camera" -> pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
            else -> true
        }
    }

    fun create(id: String, ctx: Context): Tile? = when {
        id.startsWith(AppTile.PREFIX) -> AppTile(id.removePrefix(AppTile.PREFIX), ctx)
        else -> when (id) {
            "wifi" -> WifiTile()
            "bt" -> BluetoothTile()
            "cell" -> MobileDataTile()
            "flashlight" -> FlashlightTile(ctx)
            "airplane" -> AirplaneTile()
            "rotation" -> RotationTile()
            "quickshare" -> QuickShareTile()
            "night" -> EyeComfortTile()
            "battery" -> BatterySaverTile()
            "darkmode" -> DarkModeTile()
            "screenshot" -> ScreenshotTile()
            "hotspot" -> HotspotTile()
            "dnd" -> DndTile()
            "location" -> LocationTile()
            else -> extraTile(id)
        }
    }
}

/** Saves the layout in SharedPreferences and shares it between the shade and the editor. */
object TileLayoutStore {
    // Order copied from the OnePlus 12's sysui_qs_tiles, with Pixel equivalents for OnePlus-only tiles.
    /** Slots in the shade: five wide tiles, fifteen round ones (the + shortcut tile follows them). */
    const val MAX_HIGHLIGHT = 5
    const val MAX_GRID = 15

    val DEFAULT = TileLayout(
        highlight = listOf("wifi", "cell", "bt", "battery", "dnd"),
        grid = listOf(
            "flashlight", "screenrecord", "rotlock", "silent",
            "qr", "calculator", "mirror", "shazam",
        ),
    )

    private var flow: MutableStateFlow<TileLayout>? = null
    private var sizeFlow: MutableStateFlow<Map<String, Float>>? = null

    @Synchronized fun sizes(ctx: Context): StateFlow<Map<String, Float>> = sizeFlow ?: MutableStateFlow(loadSizes(ctx)).also { sizeFlow = it }

    fun saveSize(ctx: Context, id: String, value: Float) {
        val clean = value.coerceIn(0.75f, 1.35f)
        val current = sizes(ctx).value.toMutableMap().apply { put(id, clean) }
        prefs(ctx).edit().putString("tile_sizes", current.entries.joinToString(";") { "${it.key}:${it.value}" }).apply()
        (sizes(ctx) as MutableStateFlow).value = current
    }

    private fun loadSizes(ctx: Context): Map<String, Float> = prefs(ctx).getString("tile_sizes", null)?.split(";")?.mapNotNull { entry ->
        val parts = entry.split(":", limit = 2); if (parts.size == 2) parts[0] to (parts[1].toFloatOrNull()?.coerceIn(0.75f, 1.35f) ?: 1f) else null
    }?.toMap() ?: emptyMap()

    @Synchronized
    fun layout(ctx: Context): StateFlow<TileLayout> = flow ?: MutableStateFlow(load(ctx)).also { flow = it }

    fun save(ctx: Context, layout: TileLayout) {
        val highlight = layout.highlight.distinct().take(MAX_HIGHLIGHT)
        val clean = layout.copy(highlight = highlight, grid = layout.grid.distinct().filter { it !in highlight }.take(MAX_GRID))
        prefs(ctx).edit()
            .putString("highlight", clean.highlight.joinToString(","))
            .putString("grid", clean.grid.joinToString(","))
            .apply()
        (layout(ctx) as MutableStateFlow).value = clean
    }

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("tiles_ios", Context.MODE_PRIVATE)

    private fun load(ctx: Context): TileLayout {
        val p = prefs(ctx)
        val h = p.getString("highlight", null)?.split(",")?.filter { it.isNotBlank() }
        val g = p.getString("grid", null)?.split(",")?.filter { it.isNotBlank() }
        return if (h == null || g == null) DEFAULT else TileLayout(h.distinct().take(MAX_HIGHLIGHT), g.distinct().take(MAX_GRID))
    }
}
