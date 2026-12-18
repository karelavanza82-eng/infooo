package com.hoisly.launcher.ui.icon

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
) {
    var darkPanel by remember { mutableStateOf(false) }
    var textTab by remember { mutableStateOf(false) }
    var showPalette by remember { mutableStateOf(false) }
    val ink = if (darkPanel) Color.White else Color(0xFF303034)
    val hsv = remember(settings.iconTintColor) { FloatArray(3).also { android.graphics.Color.colorToHSV(settings.iconTintColor, it) } }
    var hue by remember(settings.iconTintColor) { mutableFloatStateOf(hsv[0] / 360f) }
    var shade by remember(settings.iconTintColor) { mutableFloatStateOf(hsv[2].coerceIn(0.08f, 1f)) }
    fun selectedColor(): Int = android.graphics.Color.HSVToColor(floatArrayOf(hue * 360f, 1f, shade.coerceIn(0.08f, 1f)))
    fun setTint(color: Int) {
        onUpdate { it.copy(iconAppearance = if (it.iconAppearance == IconAppearance.Tinted) IconAppearance.Default else it.iconAppearance,
            iconTintFromWallpaper = false, iconTintColor = color, iconTintSaturation = 1f,
            packTintColor = color, packTintAmount = 1f, packAuto = false, tintCustomIcons = true) }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f); window?.setGravity(android.view.Gravity.BOTTOM) }
        Column(
            Modifier.fillMaxWidth().padding(6.dp).clip(RoundedCornerShape(36.dp))
                .background(if (darkPanel) Color(0xE61C1C1E) else Color(0xE6E5E1E6))
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(17.dp),
        ) {
            Text("Kustomisasi Ikon", color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Brightness6, "Panel terang atau gelap", tint = ink,
                    modifier = Modifier.size(26.dp).clickable { darkPanel = !darkPanel })
                Row {
                    listOf("Background", "Teks").forEachIndexed { index, label ->
                        val active = textTab == (index == 1)
                        Text(label, color = if (active) Color(0xFF1C1C1E) else ink, fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (active) Color.White else Color.Transparent)
                                .clickable { textTab = index == 1 }.padding(horizontal = 18.dp, vertical = 8.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Icon(Icons.Rounded.Palette, "Pilih warna", tint = ink, modifier = Modifier.size(26.dp).clickable { showPalette = !showPalette })
                    // Pencil: detect the colour from the wallpaper, live (packAuto).
                    Icon(Icons.Rounded.Edit, "Deteksi warna otomatis", tint = if (settings.packAuto && settings.packTintAmount > 0f) Color(0xFF328DE8) else ink,
                        modifier = Modifier.size(26.dp).clickable {
                            onUpdate { it.copy(packAuto = true, packTintAmount = 1f, tintCustomIcons = true) }
                        })
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AppearanceTile("Terang", Icons.Rounded.LightMode, Color(0xFF328DE8), Color.White, ink,
                    settings.iconAppearance == IconAppearance.Default) {
                    onUpdate { it.copy(iconAppearance = IconAppearance.Default, packAuto = false, packTintAmount = 0f) }
                }
                AppearanceTile("Gelap", Icons.Rounded.DarkMode, Color(0xFF111113), Color.White, ink,
                    settings.iconAppearance == IconAppearance.Dark) {
                    onUpdate { it.copy(iconAppearance = IconAppearance.Dark, packAuto = false, packTintAmount = 0f) }
                }
                AppearanceTile("Bawaan", Icons.Rounded.RestartAlt, Color(0xFF8E8E93), Color.White, ink,
                    settings.iconAppearance == IconAppearance.Default && !settings.packAuto) {
                    onUpdate { it.copy(iconAppearance = IconAppearance.Default, packAuto = false, packTintAmount = 0f) }
                }
                AppearanceTile("Berwarna", Icons.Rounded.Palette, Color(0xFF111113), Color(selectedColor()), ink,
                    settings.packTintAmount > 0f && !settings.packAuto) { setTint(selectedColor()) }
            }
            HueSlider(hue, Color(selectedColor()), List(25) { Color.hsv(it * 15f, 1f, 1f) }) { nextHue ->
                hue = nextHue
                setTint(selectedColor())
            }
            HueSlider((shade - 0.08f) / 0.92f, Color(selectedColor()), listOf(
                Color.Black, Color(android.graphics.Color.HSVToColor(floatArrayOf(hue * 360f, 1f, 0.55f))), Color.White
            )) { nextValue ->
                shade = 0.08f + nextValue * 0.92f
                setTint(selectedColor())
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Apps, null, tint = ink, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Warna diterapkan ke ikon Home, Dock, Folder, dan icon pack APK", color = ink.copy(alpha = .78f), fontSize = 11.sp)
            }
        }
    }
    if (showPalette) {
        Dialog(onDismissRequest = { showPalette = false }) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(if (darkPanel) Color(0xFF202024) else Color(0xFFF4F2F6)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Pilih warna ikon", color = ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                val colors = listOf(0xFF5A0F12, 0xFF00807C, 0xFF1E4FD8, 0xFF7A2BD1, 0xFFC2185B, 0xFFE0701B, 0xFF2E8B3A, 0xFF8A8A92, 0xFF071B49, 0xFF102B63, 0xFF111827, 0xFF202020, 0xFF4A1020, 0xFF5A2415, 0xFF24451F, 0xFF07534E, 0xFF163B62, 0xFF3B1768).map { it.toInt() }
                colors.chunked(4).forEach { line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        line.forEach { color -> Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(12.dp)).background(Color(color)).clickable {
                            val selected = FloatArray(3); android.graphics.Color.colorToHSV(color, selected); hue = selected[0] / 360f; shade = selected[2].coerceAtLeast(0.08f); setTint(color); showPalette = false
                        }) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceTile(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, bg: Color, glyph: Color, ink: Color, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(68.dp).clickable(onClick = onClick)) {
        Box(Modifier.size(62.dp).clip(RoundedCornerShape(15.dp)).background(bg), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = glyph, modifier = Modifier.size(36.dp))
            if (selected) Canvas(Modifier.fillMaxSize()) { drawRoundRect(Color.White, cornerRadius = CornerRadius(15.dp.toPx()), style = Stroke(2.dp.toPx())) }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = ink, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun HueSlider(fraction: Float, thumb: Color, colors: List<Color> = List(13) { Color.hsv(it * 30f, 1f, 1f) }, onChange: (Float) -> Unit) {
    val update by rememberUpdatedState(onChange)
    Canvas(Modifier.fillMaxWidth().height(38.dp).pointerInput(Unit) {
        awaitEachGesture {
            fun move(x: Float) { val r = size.height / 2f; update(((x-r)/(size.width-r*2)).coerceIn(0f, 1f)) }
            val down = awaitFirstDown(); down.consume(); move(down.position.x)
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                change.consume(); move(change.position.x)
            }
        }
    }) {
        val r = size.height / 2f
        drawRoundRect(Brush.horizontalGradient(colors), cornerRadius = CornerRadius(r))
        val center = Offset(r + (size.width-r*2)*fraction.coerceIn(0f,1f), r)
        drawCircle(thumb, r-3.dp.toPx(), center)
        drawCircle(Color.White, r-3.dp.toPx(), center, style = Stroke(4.dp.toPx()))
    }
}
