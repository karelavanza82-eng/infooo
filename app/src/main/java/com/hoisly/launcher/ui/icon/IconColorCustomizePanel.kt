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
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Apps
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
    val ink = if (darkPanel) Color.White else Color(0xFF303034)
    val hsv = remember(settings.iconTintColor) { FloatArray(3).also { android.graphics.Color.colorToHSV(settings.iconTintColor, it) } }
    var hue by remember(settings.iconTintColor) { mutableFloatStateOf(hsv[0] / 360f) }
    var shade by remember(settings.iconTintColor, settings.iconTintSaturation) {
        mutableFloatStateOf((settings.iconTintSaturation.coerceIn(0f, 1f)))
    }
    fun selectedColor(): Int = android.graphics.Color.HSVToColor(floatArrayOf(hue * 360f, shade.coerceIn(0f, 1f), 1f))
    fun setTint(color: Int, saturation: Float = settings.iconTintSaturation) {
        onUpdate { it.copy(iconAppearance = IconAppearance.Tinted, iconTintFromWallpaper = false,
            iconTintColor = color, iconTintSaturation = saturation.coerceIn(0f, 1f),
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
                Icon(Icons.Rounded.Colorize, "Pilih warna", tint = ink, modifier = Modifier.size(26.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AppearanceTile("Terang", Color(0xFF328DE8), Color.White, ink,
                    settings.iconAppearance == IconAppearance.Default) {
                    onUpdate { it.copy(iconAppearance = IconAppearance.Default, packAuto = false, packTintAmount = 0f) }
                }
                AppearanceTile("Gelap", Color(0xFF111113), Color.White, ink,
                    settings.iconAppearance == IconAppearance.Dark) {
                    onUpdate { it.copy(iconAppearance = IconAppearance.Dark, packAuto = false, packTintAmount = 0f) }
                }
                AppearanceTile("Bawaan", Color(0xFF8E8E93), Color.White, ink,
                    settings.iconAppearance == IconAppearance.Default && !settings.packAuto) {
                    onUpdate { it.copy(iconAppearance = IconAppearance.Default, packAuto = false, packTintAmount = 0f) }
                }
                AppearanceTile("Berwarna", Color(0xFF111113), Color(selectedColor()), ink,
                    settings.iconAppearance == IconAppearance.Tinted) { setTint(selectedColor()) }
            }
            key(textTab) {
                if (!textTab) {
                    HueSlider(hue, Color(selectedColor())) { value ->
                        hue = value
                        setTint(android.graphics.Color.HSVToColor(floatArrayOf(value * 360f, shade, 1f)))
                    }
                } else {
                    HueSlider(shade, Color(selectedColor()), listOf(Color.White, Color(selectedColor()), Color.Black)) { value ->
                        shade = value
                        setTint(android.graphics.Color.HSVToColor(floatArrayOf(hue * 360f, value, 1f)), value)
                    }
                }
                HueSlider(settings.iconTintSaturation, Color(selectedColor()), listOf(Color.Gray, Color(selectedColor()), Color.White)) { value ->
                    shade = value
                    setTint(selectedColor(), value)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Apps, null, tint = ink, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Warna diterapkan ke ikon Home, Dock, Folder, dan icon pack APK", color = ink.copy(alpha = .78f), fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun AppearanceTile(label: String, bg: Color, glyph: Color, ink: Color, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(68.dp).clickable(onClick = onClick)) {
        Box(Modifier.size(62.dp).clip(RoundedCornerShape(15.dp)).background(bg), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Apps, null, tint = glyph, modifier = Modifier.size(39.dp))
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
