package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.Surface
import androidx.compose.ui.platform.LocalContext
import com.hoisly.launcher.R

private data class ClockFontChoice(val id: String, val label: String, val sample: String, val resource: Int)

private val clockFontChoices = listOf(
    ClockFontChoice("original", "Hoisly Glass", "09:41", R.font.hoisly_lock_clock),
    ClockFontChoice("sf", "SF UI", "09:41", R.font.lock_sf_ui),
    ClockFontChoice("rothe", "Rothefight", "09:41", R.font.lock_rothefight),
    ClockFontChoice("hy", "HY Wenhei", "09:41", R.font.lock_hywenhei),
    ClockFontChoice("disclaimer", "Display", "09:41", R.font.lock_disclaimer),
)

@Composable
internal fun LockScreenVisualEditor(
    prefs: LockScreenPreferences,
    onWallpaper: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val wallpaper by rememberLockWallpaper(prefs.wallpaperUri)
    var brightness by remember { mutableFloatStateOf(prefs.clockBrightness) }
    var offsetY by remember { mutableFloatStateOf(prefs.clockOffsetY) }
    var width by remember { mutableFloatStateOf(prefs.clockWidthFraction) }
    var height by remember { mutableFloatStateOf(prefs.clockHeightFraction) }
    LaunchedEffect(prefs) {
        brightness = prefs.clockBrightness
        offsetY = prefs.clockOffsetY
        width = prefs.clockWidthFraction
        height = prefs.clockHeightFraction
    }
    val sliderColors = SliderDefaults.colors(
        thumbColor = Color.White,
        activeTrackColor = Color(0xFF9DE8C0),
        inactiveTrackColor = Color.White.copy(alpha = .20f),
    )
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)
                .navigationBarsPadding().imePadding()
                .background(Color(0xF20E1110), RoundedCornerShape(30.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Lock Screen Studio", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("Selesai", color = Color(0xFF9DE8C0), fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onDismiss).padding(8.dp))
            }
            Text("PRATINJAU LANGSUNG", color = Color.White.copy(alpha = .58f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Box(
                Modifier.fillMaxWidth().height(230.dp)
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF243B20), Color(0xFF101A12), Color(0xFF314D22))),
                        RoundedCornerShape(24.dp),
                    ),
                contentAlignment = Alignment.TopCenter,
            ) {
                if (wallpaper != null) {
                    Image(wallpaper!!, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = .28f), Color.Transparent, Color.Black.copy(alpha = .24f)),
                    )))
                }
                Column(Modifier.fillMaxWidth().padding(top = 16.dp + offsetY.coerceIn(0f, 90f).dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("08:41   ◉", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(9.dp))
                    Text("Kamis, 3 Des", color = Color.White.copy(alpha = .80f), fontSize = 14.sp)
                    Spacer(Modifier.height(3.dp))
                    if (prefs.clockStyle == "minimal") {
                        Text("09:41", color = Color.White.copy(alpha = .55f + brightness * .45f),
                            fontSize = 48.sp, fontWeight = FontWeight.Light,
                            modifier = Modifier.fillMaxWidth(width.coerceIn(.45f, 1f)), textAlign = TextAlign.Center)
                    } else {
                        GlassClock(
                            text = "09:41",
                            brightness = brightness,
                            modifier = Modifier.fillMaxWidth(width.coerceIn(.45f, 1f)).height((height * 250f).coerceIn(70f, 138f).dp),
                            fontRes = clockFontChoices.firstOrNull { it.id == prefs.clockFont }?.resource ?: R.font.hoisly_lock_clock,
                            tint = lockClockTint(prefs.clockTint),
                        )
                    }
                }
                Text("HOISLY LIQUID GLASS", color = Color.White.copy(alpha = .55f), fontSize = 9.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp), letterSpacing = 2.sp)
            }

            EditorSectionTitle("GAYA JAM")
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                EditorChoice("Liquid Glass", prefs.clockStyle == "glass", Modifier.weight(1f)) {
                    LockScreenPreferences.update(context) { it.copy(clockStyle = "glass") }
                }
                EditorChoice("Ikuti preset", prefs.clockStyle == "preset", Modifier.weight(1f)) {
                    LockScreenPreferences.update(context) { it.copy(clockStyle = "preset") }
                }
                EditorChoice("Digital", prefs.clockStyle == "minimal", Modifier.weight(1f)) {
                    LockScreenPreferences.update(context) { it.copy(clockStyle = "minimal") }
                }
            }

            EditorSectionTitle("PILIH FONT · LIHAT CONTOHNYA")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                clockFontChoices.forEach { choice ->
                    val selected = prefs.clockFont == choice.id
                    Column(
                        Modifier.width(132.dp).background(
                            if (selected) Color(0xFF254C39) else Color.White.copy(alpha = .075f), RoundedCornerShape(18.dp),
                        ).clickable { LockScreenPreferences.update(context) { it.copy(clockFont = choice.id) } }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Text(choice.sample, color = Color.White, fontSize = 25.sp, maxLines = 1,
                            style = TextStyle(fontFamily = FontFamily(Font(choice.resource)), fontWeight = FontWeight.Bold))
                        Text(choice.label, color = if (selected) Color(0xFF9DE8C0) else Color.White.copy(alpha = .70f), fontSize = 12.sp)
                        Text(if (selected) "DIPILIH" else "PILIH FONT", color = Color.White.copy(alpha = .42f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            EditorSectionTitle("WARNA GLASS")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(
                    "white" to Color.White,
                    "ice" to Color(0xFFD9F4FF),
                    "mint" to Color(0xFFB9FFD9),
                    "blue" to Color(0xFF9FCBFF),
                    "violet" to Color(0xFFD7C2FF),
                    "amber" to Color(0xFFFFE2AE),
                ).forEach { (id, color) ->
                    Box(
                        Modifier.size(34.dp)
                            .background(color, CircleShape)
                            .clickable { LockScreenPreferences.update(context) { it.copy(clockTint = id) } }
                            .padding(3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (prefs.clockTint == id) {
                            Box(Modifier.size(9.dp).background(Color(0xFF1B2922), CircleShape))
                        }
                    }
                }
            }

            EditorSectionTitle("UKURAN & BENTUK")
            EditorSlider("Lebar jam", "Sempit", "Lebar", width, .45f..1f, sliderColors, { width = it }, {
                LockScreenPreferences.update(context) { it.copy(clockWidthFraction = width) }
            }, "${(width * 100).toInt()}%")
            EditorSlider("Tinggi jam", "Pendek", "Tinggi", height, .18f..0.55f, sliderColors, { height = it }, {
                LockScreenPreferences.update(context) { it.copy(clockHeightFraction = height) }
            }, "${(height * 100).toInt()}%")
            EditorSlider("Posisi vertikal", "Atas", "Bawah", offsetY, MIN_CLOCK_OFFSET_Y..MAX_CLOCK_OFFSET_Y, sliderColors, { offsetY = it }, {
                LockScreenPreferences.update(context) { it.copy(clockOffsetY = offsetY) }
            }, "${offsetY.toInt()} dp")
            EditorSlider("Transparansi / cahaya glass", "Transparan", "Terang", brightness, 0f..1f, sliderColors, { brightness = it }, {
                LockScreenPreferences.update(context) { it.copy(clockBrightness = brightness) }
            }, "${(brightness * 100).toInt()}%")

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorChoice("Wallpaper", false, Modifier.weight(1f), onWallpaper)
                EditorChoice("Reset ukuran", false, Modifier.weight(1f)) {
                    width = DEFAULT_CLOCK_WIDTH_FRACTION
                    height = DEFAULT_CLOCK_HEIGHT_FRACTION
                    offsetY = DEFAULT_CLOCK_OFFSET_Y
                    brightness = DEFAULT_CLOCK_BRIGHTNESS
                    LockScreenPreferences.update(context) {
                        it.copy(clockWidthFraction = width, clockHeightFraction = height,
                            clockOffsetY = offsetY, clockBrightness = brightness, clockTint = DEFAULT_CLOCK_TINT)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSectionTitle(text: String) {
    Text(text, color = Color.White.copy(alpha = .58f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
}

@Composable
private fun EditorChoice(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = if (selected) Color(0xFF28533E) else Color.White.copy(alpha = .075f),
        shape = RoundedCornerShape(15.dp),
    ) {
        Box(Modifier.padding(horizontal = 9.dp, vertical = 13.dp), contentAlignment = Alignment.Center) {
            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

@Composable
private fun EditorSlider(
    title: String,
    startLabel: String,
    endLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    colors: androidx.compose.material3.SliderColors,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit,
    valueLabel: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(valueLabel, color = Color(0xFF9DE8C0), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(value = value, onValueChange = onChange, onValueChangeFinished = onFinished, valueRange = range, colors = colors)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(startLabel, color = Color.White.copy(alpha = .45f), fontSize = 10.sp)
            Text(endLabel, color = Color.White.copy(alpha = .45f), fontSize = 10.sp)
        }
    }
}
