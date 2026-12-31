package com.hoisly.launcher.ui.icon

import com.hoisly.launcher.ui.shape.iosCorner
import androidx.compose.foundation.Canvas
import com.hoisly.launcher.ui.glass.glassSurface
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.hoisly.launcher.settings.SettingsState
import kotlinx.coroutines.launch
import com.hoisly.launcher.ui.settings.IosSlider
import kotlin.math.roundToInt

/** Home-screen-only iOS-style app icon colour sheet. */
@Composable
internal fun IconColorCustomizePanel(
    settings: SettingsState,
    onUpdate: ((SettingsState) -> SettingsState) -> Unit,
    onDismiss: () -> Unit,
    /** Aplikasi contoh di tombol (WhatsApp). */
    sample: com.hoisly.launcher.data.AppInfo? = null,
) {
    var darkPanel by remember { mutableStateOf(false) }
    var editTint by remember { mutableStateOf(false) }
    var shade by remember { mutableFloatStateOf(settings.tintTileShade) }
    var glyph by remember { mutableFloatStateOf(settings.tintGlyphLight.toFloat()) }
    var edgeWhite by remember { mutableFloatStateOf(settings.tintEdgeWhite.toFloat()) }
    var edgeBlack by remember { mutableFloatStateOf(settings.tintEdgeBlack.toFloat()) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val ink = Color.White   // HOISLY-GLASS-EVERYWHERE
    // Warna tersimpan yang terlalu terang (dari slider lama) diganti burgundy, supaya ikon tidak rusak.
    fun selectedColor(): Int {
        val value = FloatArray(3).also { android.graphics.Color.colorToHSV(settings.iconTintColor, it) }[2]
        return if (value > MAX_DARK_VALUE) DARK_ICON_COLORS.first() else settings.iconTintColor
    }
    fun setTint(color: Int) {
        val saturation = FloatArray(3).also { android.graphics.Color.colorToHSV(color, it) }[1]
        onUpdate { it.copy(iconAppearance = IconAppearance.Tinted, iconTintFromWallpaper = false,
            iconTintColor = color, iconTintSaturation = saturation,
            packTintColor = color, packTintAmount = 1f, packAuto = false, tintCustomIcons = true) }
    }
    com.hoisly.launcher.ui.glass.GlassDialogHost(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f); window?.setGravity(android.view.Gravity.BOTTOM) }
        Column(
            Modifier.fillMaxWidth().padding(6.dp)
                .glassSurface(RoundedCornerShape(36.dp))
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(17.dp),
        ) {
            fun labels(show: Boolean) = onUpdate {
                it.copy(showLabels = show, homeStyle = it.homeStyle.copy(showLabels = null), folderStyle = it.folderStyle.copy(showLabels = null))
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.LightMode, "Terang atau gelap", tint = ink, modifier = Modifier.align(Alignment.CenterStart).size(26.dp).clickable {
                    onUpdate { it.copy(iconAppearance = if (it.iconAppearance == IconAppearance.Dark) IconAppearance.Default else IconAppearance.Dark, packAuto = false, packTintAmount = 0f) }
                })
                if (settings.iconAppearance == IconAppearance.Tinted) {
                    Icon(Icons.Rounded.Edit, "Atur warna Tinted", tint = ink, modifier = Modifier.align(Alignment.CenterStart).padding(start = 42.dp).size(26.dp).clickable {
                        editTint = !editTint
                        if (editTint) scope.launch {
                            val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(dominantWallpaperColor(context), it) }
                            hsv[2] = hsv[2].coerceIn(0.2f, MAX_DARK_VALUE - 0.01f)
                            setTint(android.graphics.Color.HSVToColor(hsv))
                        }
                    })
                }
                Text("Customize", color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                // Kotak kecil = nama tampil, kotak besar = nama disembunyikan (seperti iOS).
                Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(true to 14.dp, false to 24.dp).forEach { (show, side) ->
                        val on = settings.showLabels == show
                        Box(Modifier.size(side).clip(iosCorner(side / 3)).background(if (on) Color.White else Color.Transparent)
                            .border(2.dp, Color.White, iosCorner(side / 3)).clickable { labels(show) })
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AppearanceTile("Default", sample, null, ink, settings.iconAppearance == IconAppearance.Default) {
                    onUpdate { it.copy(iconAppearance = IconAppearance.Default, packAuto = false, packTintAmount = 0f) }
                }
                AppearanceTile("Dark", sample, DARK_TILE_COLOR, ink, settings.iconAppearance == IconAppearance.Dark) {
                    onUpdate { it.copy(iconAppearance = IconAppearance.Dark, packAuto = false, packTintAmount = 0f) }
                }
                AppearanceTile("Clear", sample, CLEAR_TILE_COLOR, ink, settings.iconAppearance == IconAppearance.Clear) {
                    onUpdate { it.copy(iconAppearance = IconAppearance.Clear, packAuto = false, packTintAmount = 0f) }
                }
                AppearanceTile("Tinted", sample, selectedColor(), ink, settings.iconAppearance == IconAppearance.Tinted) {
                    setTint(selectedColor())
                }
            }
            if (settings.iconAppearance == IconAppearance.Tinted && editTint) {
                TintSlider("Kotak: gelap - cerah  ${(shade * 100).roundToInt()}%", shade, 0f..1f, { shade = it }) { onUpdate { it.copy(tintTileShade = shade) } }
                TintSlider("Terang logo  ${glyph.roundToInt()}%", glyph, 0f..100f, { glyph = it }) { onUpdate { it.copy(tintGlyphLight = glyph.roundToInt()) } }
                TintSlider("Sorot tepi putih  ${edgeWhite.roundToInt()}%", edgeWhite, 0f..100f, { edgeWhite = it }) { onUpdate { it.copy(tintEdgeWhite = edgeWhite.roundToInt()) } }
                TintSlider("Sorot tepi hitam  ${edgeBlack.roundToInt()}%", edgeBlack, 0f..100f, { edgeBlack = it }) { onUpdate { it.copy(tintEdgeBlack = edgeBlack.roundToInt()) } }
            }
            if (settings.iconAppearance == IconAppearance.Tinted && !editTint) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 250.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    DARK_ICON_COLORS.chunked(COLORS_PER_ROW).forEach { line ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            line.forEach { color -> ColorTile(color, settings.iconTintColor == color) { setTint(color) } }
                            // Baris terakhir tetap sejajar dengan kolom di atasnya.
                            repeat(COLORS_PER_ROW - line.size) { Spacer(Modifier.size(42.dp)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TintSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, onDone: () -> Unit) {
    Column {
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        IosSlider(value = value, valueRange = range, onValueChange = onChange, onValueChangeFinished = onDone, onValueChangeCancelled = onDone,
            color = Color.White.copy(alpha = 0.9f), trackColor = Color.White.copy(alpha = 0.25f))
    }
}

private const val COLORS_PER_ROW = 5
private const val MAX_DARK_VALUE = 0.66f

/** 125 warna gelap tapi tidak pekat: tiap baris satu warna dasar dalam 5 tingkat, baris terakhir abu-abu. */
private val DARK_ICON_COLORS: List<Int> = listOf(
    0x5C1123, 0x801933, 0xA12A47, 0x753545, 0x995969,
    0x5C1111, 0x801919, 0xA12A2A, 0x753535, 0x995959,
    0x5C2311, 0x803319, 0xA1472A, 0x754535, 0x996959,
    0x5C3611, 0x804C19, 0xA1652A, 0x755535, 0x997959,
    0x5C4911, 0x806619, 0xA1832A, 0x756535, 0x998959,
    0x5C5C11, 0x808019, 0xA1A12A, 0x757535, 0x999959,
    0x495C11, 0x668019, 0x83A12A, 0x657535, 0x899959,
    0x365C11, 0x4C8019, 0x65A12A, 0x557535, 0x799959,
    0x235C11, 0x338019, 0x47A12A, 0x457535, 0x699959,
    0x115C11, 0x198019, 0x2AA12A, 0x357535, 0x599959,
    0x115C23, 0x198033, 0x2AA147, 0x357545, 0x599969,
    0x115C36, 0x19804C, 0x2AA165, 0x357555, 0x599979,
    0x115C49, 0x198066, 0x2AA183, 0x357565, 0x599989,
    0x115C5C, 0x198080, 0x2AA1A1, 0x357575, 0x599999,
    0x11495C, 0x196680, 0x2A83A1, 0x356575, 0x598999,
    0x11365C, 0x194C80, 0x2A65A1, 0x355575, 0x597999,
    0x11235C, 0x193380, 0x2A47A1, 0x354575, 0x596999,
    0x11115C, 0x191980, 0x2A2AA1, 0x353575, 0x595999,
    0x23115C, 0x331980, 0x472AA1, 0x453575, 0x695999,
    0x36115C, 0x4C1980, 0x652AA1, 0x553575, 0x795999,
    0x49115C, 0x661980, 0x832AA1, 0x653575, 0x895999,
    0x5C115C, 0x801980, 0xA12AA1, 0x753575, 0x995999,
    0x5C1149, 0x801966, 0xA12A83, 0x753565, 0x995989,
    0x5C1136, 0x80194C, 0xA12A65, 0x753555, 0x995979,
    0x323438, 0x45474C, 0x575A61, 0x6C7078, 0x81858F,
).map { it or 0xFF000000.toInt() }

/** Versi kecil dari tombol contoh cuaca, diisi satu warna. */
@Composable
private fun ColorTile(color: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(iosCorner(11.dp)).background(Color(color))
            .then(if (selected) Modifier.border(2.5.dp, Color.White, iosCorner(11.dp)) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Cloud, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun AppearanceTile(label: String, sample: com.hoisly.launcher.data.AppInfo?, color: Int?, ink: Color, selected: Boolean, onClick: () -> Unit) {
    val loader = LocalIconLoader.current
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { 62.dp.roundToPx() }
    val image by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, sample?.key, color) {
        value = sample?.let { loader.preview(it, px, color) }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(68.dp).clickable(onClick = onClick)) {
        Box(Modifier.size(62.dp).clip(iosCorner(15.dp)).background(Color(color ?: 0xFF5C6B73.toInt())), contentAlignment = Alignment.Center) {
            image?.let { androidx.compose.foundation.Image(it, label, Modifier.fillMaxSize()) }
            if (selected) Canvas(Modifier.fillMaxSize()) { drawRoundRect(Color.White, cornerRadius = CornerRadius(15.dp.toPx()), style = Stroke(2.dp.toPx())) }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (selected) Color.White.copy(alpha = .22f) else Color.Transparent).padding(horizontal = 10.dp, vertical = 3.dp))
    }
}
