package com.hoisly.launcher.controlcenter

import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * ONE place that decides what a tile looks like, so the layout, the connectivity
 * block, the connectivity page, the landscape page and the editor draw the very same icon and the
 * very same on/off colours: off = dark glass with a white glyph, on = white with a coloured glyph.
 */

/** The glyph of a tile. The airplane is always upright (never rotated). */
internal fun tileIcon(ui: TileUi): ImageVector = when (ui.id) {
    "hotspot" -> Icons.Rounded.LinkOff
    "airplane" -> Icons.Rounded.AirplanemodeActive
    else -> IosIcons.forTile(ui.id) ?: ui.icon
}

/** Colour of a tile's glyph on its white (active) surface. */
internal fun tileAccent(id: String): Color = when (id) {
    "wifi", "bt" -> G.blue
    "cell", "hotspot" -> G.green
    "airplane" -> G.orange
    "dnd" -> G.purple
    "rotlock" -> Color(0xFFFF453A)
    "battery", "night" -> Color(0xFFFFB800)
    else -> G.ink
}

/** Warna bulatan ikon di halaman konektivitas; ikon putih, jadi tidak boleh pakai warna gelap. */
internal fun connAccent(id: String): Color = tileAccent(id).let { if (it == G.ink) G.blue else it }

/** Fixed demo tiles for the layout picker: same icons as the shade, a few switched on like the reference. */
internal object PreviewTiles {
    private val on = setOf("wifi", "bt", "airplane", "battery", "rotlock")

    private fun t(id: String, label: String, icon: ImageVector, stateless: Boolean = false) =
        TileUi(id, label, icon, id in on && !stateless, stateless)

    val states: Map<String, TileUi> = listOf(
        t("wifi", "Wi-Fi", Icons.Rounded.Wifi),
        t("cell", "Cellular Data", IosIcons.Cellular),
        t("bt", "Bluetooth", Icons.Rounded.Bluetooth),
        t("airplane", "Airplane mode", Icons.Rounded.AirplanemodeActive),
        t("hotspot", "Personal Hotspot", Icons.Rounded.LinkOff, stateless = true),
        t("quickshare", "AirDrop", Icons.Rounded.Share, stateless = true),
        t("datasaver", "Data saver", Icons.Rounded.DataSaverOn),
        t("rotlock", "Rotation lock", IosIcons.RotationLock),
        t("darkmode", "Dark mode", IosIcons.Contrast),
        t("dnd", "Focus", IosIcons.Moon),
        t("flashlight", "Flashlight", IosIcons.Flashlight),
        t("battery", "Low Power Mode", IosIcons.Battery),
        t("screenrecord", "Screen Recording", IosIcons.ScreenRecord, stateless = true),
        t("shazam", "Recognize Music", IosIcons.Shazam, stateless = true),
        t("night", "Eye Comfort", Icons.Rounded.Visibility),
        t("extradim", "Extra dim", Icons.Rounded.BrightnessLow),
        t("alarm", "Alarm", Icons.Rounded.Alarm, stateless = true),
        t("calculator", "Calculator", IosIcons.Calculator, stateless = true),
        t("camera", "Camera", Icons.Rounded.PhotoCamera, stateless = true),
        t("screenshot", "Screenshot", Icons.Rounded.Screenshot, stateless = true),
        t("mirror", "Screen Mirroring", IosIcons.ScreenMirror, stateless = true),
    ).associateBy { it.id }
}
