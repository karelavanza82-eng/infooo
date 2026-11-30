package com.hoisly.launcher.controlcenter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Appearance and gesture preferences live in Hoisly Settings, not in the portrait shade. */
@Composable
fun ControlCenterAppearanceSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    ControlCenterPreferences.init(context)
    val value by ControlCenterPreferences.state.collectAsState()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Control Center Hiosly")
        Text("Animasi panel")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { ControlCenterPreferences.update(context) { it.copy(animationStyle = 0) } }) {
                Text(if (value.animationStyle == 0) "✓ iOS" else "iOS")
            }
            Button(onClick = { ControlCenterPreferences.update(context) { it.copy(animationStyle = 1) } }) {
                Text(if (value.animationStyle == 1) "✓ HyperOS" else "HyperOS")
            }
        }
        Text("Latar belakang")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Mode blur")
                Text("Gunakan kaca buram dan blur di belakang panel")
            }
            Switch(
                checked = value.backgroundMode == 1,
                onCheckedChange = { enabled -> ControlCenterPreferences.update(context) { it.copy(backgroundMode = if (enabled) 1 else 0) } },
            )
        }
        Text("Intensitas blur · ${(value.blurIntensity * 100).toInt()}%")
        Slider(
            value = value.blurIntensity,
            onValueChange = { v -> ControlCenterPreferences.update(context) { it.copy(blurIntensity = v) } },
            valueRange = 0f..1f,
            enabled = value.backgroundMode == 1,
        )
        Text("Gelap latar · ${(value.backgroundDim * 100).toInt()}%")
        Slider(
            value = value.backgroundDim,
            onValueChange = { v -> ControlCenterPreferences.update(context) { it.copy(backgroundDim = v) } },
            valueRange = 0f..ControlCenterPreferences.MAX_DIM,
            enabled = value.backgroundMode == 1,
        )
        Text("Posisi pemicu swipe · ${value.triggerTop.toInt()} dp dari tepi atas")
        Slider(
            value = value.triggerTop,
            onValueChange = { v -> ControlCenterPreferences.update(context) { it.copy(triggerTop = v) } },
            valueRange = 0f..300f,
        )
        Text("Ukuran panel · ${(value.scale * 100).toInt()}%")
        Slider(value = value.scale, onValueChange = { v -> ControlCenterPreferences.update(context) { it.copy(scale = v) } }, valueRange = 0.75f..1.2f)
        Text("Posisi horizontal · ${value.offsetX.toInt()} dp")
        Slider(value = value.offsetX, onValueChange = { v -> ControlCenterPreferences.update(context) { it.copy(offsetX = v) } }, valueRange = -48f..48f)
        Text("Posisi vertikal · ${value.offsetY.toInt()} dp")
        Slider(value = value.offsetY, onValueChange = { v -> ControlCenterPreferences.update(context) { it.copy(offsetY = v) } }, valueRange = -48f..48f)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { ControlCenterPreferences.reset(context) }) { Text("Reset") }
            Button(onClick = onBack) { Text("Selesai") }
        }
    }
}
