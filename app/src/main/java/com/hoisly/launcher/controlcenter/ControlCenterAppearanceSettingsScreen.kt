package com.hoisly.launcher.controlcenter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Compact, high-contrast settings for Control Center appearance and swipe behaviour. */
@Composable
fun ControlCenterAppearanceSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    ControlCenterPreferences.init(context)
    val value by ControlCenterPreferences.state.collectAsState()
    val foreground = Color(0xFFF7F4FF)
    val secondary = Color(0xFFBEB5D1)
    val card = Color(0xFF17131F)

    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Control Center Hiosly", color = foreground, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Atur tampilan dan cara membuka panel", color = secondary, fontSize = 13.sp)

        Card(colors = CardDefaults.cardColors(containerColor = card), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Gaya animasi", color = foreground, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { ControlCenterPreferences.update(context) { it.copy(animationStyle = 0) } }) {
                        Text(if (value.animationStyle == 0) "✓ iOS" else "iOS")
                    }
                    Button(onClick = { ControlCenterPreferences.update(context) { it.copy(animationStyle = 1) } }) {
                        Text(if (value.animationStyle == 1) "✓ HyperOS" else "HyperOS")
                    }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = card), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Latar belakang", color = foreground, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (value.backgroundMode == 1) "Blur aktif" else "Transparan", color = foreground)
                        Text("Aktifkan kaca buram di belakang panel", color = secondary, fontSize = 12.sp)
                    }
                    Switch(
                        checked = value.backgroundMode == 1,
                        onCheckedChange = { enabled -> ControlCenterPreferences.update(context) { it.copy(backgroundMode = if (enabled) 1 else 0) } },
                    )
                }
                SettingSlider("Intensitas blur", "${(value.blurIntensity * 100).toInt()}%", value.blurIntensity, 0f..1f, value.backgroundMode == 1) { v ->
                    ControlCenterPreferences.update(context) { it.copy(blurIntensity = v) }
                }
                SettingSlider("Kegelapan latar", "${(value.backgroundDim * 100).toInt()}%", value.backgroundDim, 0f..ControlCenterPreferences.MAX_DIM, value.backgroundMode == 1) { v ->
                    ControlCenterPreferences.update(context) { it.copy(backgroundDim = v) }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = card), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Gesture swipe", color = foreground, fontWeight = FontWeight.SemiBold)
                Text("Jarak awal dari tepi atas. Geser ke bawah mulai dari area ini.", color = secondary, fontSize = 12.sp)
                SettingSlider("Jarak pemicu", "${value.triggerTop.toInt()} dp", value.triggerTop, 0f..300f) { v ->
                    ControlCenterPreferences.update(context) { it.copy(triggerTop = v) }
                }
                Text("Catatan: semakin kecil nilainya, semakin dekat area swipe ke tepi atas. Area sistem Android/HiOS tetap dapat mengambil gesture dari tepi paling atas.", color = secondary, fontSize = 11.sp)
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = card), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ukuran dan posisi panel", color = foreground, fontWeight = FontWeight.SemiBold)
                SettingSlider("Ukuran panel", "${(value.scale * 100).toInt()}%", value.scale, 0.75f..1.2f) { v ->
                    ControlCenterPreferences.update(context) { it.copy(scale = v) }
                }
                SettingSlider("Geser horizontal", "${value.offsetX.toInt()} dp", value.offsetX, -48f..48f) { v ->
                    ControlCenterPreferences.update(context) { it.copy(offsetX = v) }
                }
                SettingSlider("Geser vertikal", "${value.offsetY.toInt()} dp", value.offsetY, -48f..48f) { v ->
                    ControlCenterPreferences.update(context) { it.copy(offsetY = v) }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { ControlCenterPreferences.reset(context) }, modifier = Modifier.weight(1f)) { Text("Reset") }
            Button(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Selesai") }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SettingSlider(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color(0xFFF7F4FF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(valueLabel, color = Color(0xFFC9B9F4), fontSize = 12.sp)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range, enabled = enabled)
    }
}
