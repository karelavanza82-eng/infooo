package com.hoisly.launcher.ui.icon

import com.hoisly.launcher.ui.shape.iosCorner
import androidx.compose.foundation.Canvas
import com.hoisly.launcher.ui.glass.glassSurface
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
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
    /** Diisi saat mengatur satu aplikasi: judulnya nama aplikasi, dan ada tombol "Ikuti semua". */
    appTitle: String? = null,
    onReset: (() -> Unit)? = null,
) {
    var darkPanel by remember { mutableStateOf(false) }
    var openEdge by remember { mutableStateOf(false) }
    var openColor by remember { mutableStateOf(false) }
    var shade by remember { mutableFloatStateOf(settings.tintTileShade) }
    var glyph by remember { mutableFloatStateOf(settings.tintGlyphLight.toFloat()) }
    var edgeWhite by remember { mutableFloatStateOf(settings.tintEdgeWhite.toFloat()) }
    var edgeBlack by remember { mutableFloatStateOf(settings.tintEdgeBlack.toFloat()) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val ink = Color.White   // HOISLY-GLASS-EVERYWHERE
    val palette = rememberWallpaperPalette()
    fun selectedColor(): Int = settings.iconTintColor
    fun setTint(color: Int) {
        val saturation = FloatArray(3).also { android.graphics.Color.colorToHSV(color, it) }[1]
        onUpdate { it.copy(iconAppearance = IconAppearance.Tinted, iconTintFromWallpaper = false,
            iconTintColor = color, iconTintSaturation = saturation,
            packTintColor = color, packTintAmount = 1f, packAuto = false, tintCustomIcons = true) }
    }
    com.hoisly.launcher.ui.glass.GlassDialogHost(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false), morph = false) {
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
                    Icon(Icons.Rounded.Edit, "Samakan dengan wallpaper", tint = ink, modifier = Modifier.align(Alignment.CenterStart).padding(start = 42.dp).size(26.dp).clickable {
                        scope.launch {
                            val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(dominantWallpaperColor(context), it) }
                            hsv[2] = hsv[2].coerceAtLeast(0.2f)
                            setTint(android.graphics.Color.HSVToColor(hsv))
                        }
                    })
                }
                Text(appTitle ?: "Customize", maxLines = 1, modifier = Modifier.padding(horizontal = 72.dp), color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                // Kotak kecil = nama tampil, kotak besar = nama disembunyikan (seperti iOS).
                if (onReset != null) Text("Ikuti semua", color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.CenterEnd).clickable(onClick = onReset))
                else Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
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
            if (settings.iconAppearance == IconAppearance.Tinted) Column(
                Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DropHeader("Atur garis tepi", openEdge) { openEdge = !openEdge }
                if (openEdge) {
                    TintSlider("Sorot tepi putih  ${edgeWhite.roundToInt()}%", edgeWhite, 0f..100f, { edgeWhite = it }) { onUpdate { it.copy(tintEdgeWhite = edgeWhite.roundToInt()) } }
                    TintSlider("Sorot tepi hitam  ${edgeBlack.roundToInt()}%", edgeBlack, 0f..100f, { edgeBlack = it }) { onUpdate { it.copy(tintEdgeBlack = edgeBlack.roundToInt()) } }
                }
                DropHeader("Atur warna", openColor) { openColor = !openColor }
                if (openColor) {
                    // Ringkas: satu baris yang digeser ke samping.
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        palette.forEach { color -> ColorTile(color, settings.iconTintColor == color) { setTint(color) } }
                    }
                    TintSlider("Kotak: gelap - cerah  ${(shade * 100).roundToInt()}%", shade, 0f..1f, { shade = it }) { onUpdate { it.copy(tintTileShade = shade) } }
                    TintSlider("Terang logo  ${glyph.roundToInt()}%", glyph, 0f..100f, { glyph = it }) { onUpdate { it.copy(tintGlyphLight = glyph.roundToInt()) } }
                }
            }
        }
    }
}

@Composable
private fun DropHeader(title: String, open: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Canvas(Modifier.size(12.dp, 7.dp)) {
            val tip = if (open) 0f else size.height
            val end = size.height - tip
            drawLine(Color.White, Offset(0f, end), Offset(size.width / 2, tip), 2.dp.toPx())
            drawLine(Color.White, Offset(size.width / 2, tip), Offset(size.width, end), 2.dp.toPx())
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
