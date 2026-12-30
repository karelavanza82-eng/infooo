package com.hoisly.launcher.ui.icon

import com.hoisly.launcher.ui.aurora.AuroraSlider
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
import androidx.compose.ui.graphics.Brush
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
    var textTab by remember { mutableStateOf(false) }
    var showPalette by remember { mutableStateOf(false) }
    val ink = Color.White   // HOISLY-GLASS-EVERYWHERE
    val hsv = remember(settings.iconTintColor) { FloatArray(3).also { android.graphics.Color.colorToHSV(settings.iconTintColor, it) } }
    var hue by remember(settings.iconTintColor) { mutableFloatStateOf(hsv[0] / 360f) }
    var shade by remember(settings.iconTintColor) { mutableFloatStateOf(hsv[2].coerceIn(0.08f, 1f)) }
    // Tanpa key: geser ke abu-abu tidak menghilangkan hue yang sedang dipilih.
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    fun selectedColor(): Int = android.graphics.Color.HSVToColor(floatArrayOf(hue * 360f, sat, shade.coerceIn(0.08f, 1f)))
    fun setTint(color: Int) {
        val saturation = FloatArray(3).also { android.graphics.Color.colorToHSV(color, it) }[1]
        onUpdate { it.copy(iconAppearance = IconAppearance.Tinted, iconTintFromWallpaper = false,
            iconTintColor = color, iconTintSaturation = saturation,
            packTintColor = color, packTintAmount = 1f, packAuto = false, tintCustomIcons = true) }
    }
    // Menggambar ulang semua ikon itu berat: tunggu geseran berhenti sebentar.
    var pending by remember { mutableStateOf<Int?>(null) }
    androidx.compose.runtime.LaunchedEffect(pending) {
        val color = pending ?: return@LaunchedEffect
        kotlinx.coroutines.delay(140)
        setTint(color)
        pending = null
    }
    com.hoisly.launcher.ui.glass.GlassDialogHost(onDismissRequest = { pending?.let(::setTint); onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                    if (settings.iconAppearance == IconAppearance.Tinted) showPalette = true else setTint(selectedColor())
                }
            }
            if (settings.iconAppearance == IconAppearance.Tinted) {
                HueSlider(hue, Color(selectedColor()), List(25) { Color.hsv(it * 15f, 1f, 1f) }) { nextHue ->
                    hue = nextHue
                    pending = selectedColor()
                }
                // Kepekatan: kiri = abu-abu/putih, kanan = warna penuh.
                HueSlider(sat, Color(selectedColor()), listOf(
                    Color(android.graphics.Color.HSVToColor(floatArrayOf(0f, 0f, shade))),
                    Color(android.graphics.Color.HSVToColor(floatArrayOf(hue * 360f, 1f, shade)))
                )) { nextSat ->
                    sat = nextSat
                    pending = selectedColor()
                }
                HueSlider((shade - 0.08f) / 0.92f, Color(selectedColor()), listOf(
                    Color.Black, Color(android.graphics.Color.HSVToColor(floatArrayOf(hue * 360f, sat, 1f)))
                )) { nextValue ->
                    shade = 0.08f + nextValue * 0.92f
                    pending = selectedColor()
                }
            }
        }
    }
    if (showPalette) {
        com.hoisly.launcher.ui.glass.GlassDialogHost(onDismissRequest = { showPalette = false }) {
            Column(Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(24.dp)).padding(18.dp)
                .verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Pilih warna ikon", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                // Baris abu-abu, lalu 12 warna dalam 5 tingkat: muda sampai tua.
                val grays = listOf(0xFFFFFFFF, 0xFFD1D1D6, 0xFFAEAEB2, 0xFF8E8E93, 0xFF636366, 0xFF3A3A3C).map { it.toInt() }
                val tones = listOf(0.30f to 1f, 0.65f to 1f, 1f to 1f, 1f to 0.65f, 1f to 0.38f)
                val colors = grays + tones.flatMap { (s, v) ->
                    listOf(0f, 25f, 45f, 60f, 100f, 140f, 175f, 200f, 220f, 265f, 295f, 335f)
                        .map { h -> android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)) }
                }
                colors.chunked(6).forEach { line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        line.forEach { color -> Box(Modifier.weight(1f).height(34.dp).clip(iosCorner(12.dp)).background(Color(color)).clickable {
                            val selected = FloatArray(3); android.graphics.Color.colorToHSV(color, selected); hue = selected[0] / 360f; sat = selected[1]; shade = selected[2].coerceAtLeast(0.08f); setTint(color); showPalette = false
                        }) }
                    }
                }
            }
        }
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

@Composable
private fun HueSlider(fraction: Float, thumb: Color, colors: List<Color> = List(13) { Color.hsv(it * 30f, 1f, 1f) }, onChange: (Float) -> Unit) {
    AuroraSlider(fraction, onChange, trackBrush = Brush.horizontalGradient(colors))
}
