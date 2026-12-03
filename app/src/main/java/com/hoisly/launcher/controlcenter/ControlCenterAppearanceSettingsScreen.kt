package com.hoisly.launcher.controlcenter

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.ui.settings.PrimaryButton
import com.hoisly.launcher.ui.settings.SectionFooter
import com.hoisly.launcher.ui.settings.SectionHeader
import com.hoisly.launcher.ui.settings.SettingsCard
import com.hoisly.launcher.ui.settings.SegmentedControl
import com.hoisly.launcher.ui.settings.SettingsPage
import com.hoisly.launcher.ui.settings.SwitchRow
import com.hoisly.launcher.ui.settings.SliderRow
import kotlin.math.roundToInt

/**
 * Control Center settings: opacity of the tap strip, and panel size/position.
 * Everything else (animation style, blur/transparent background, swipe gesture) was removed.
 *
 * Sliders keep the dragged value locally and save once, when the finger is lifted, so dragging
 * never rewrites preferences or re-lays out the overlay windows on every pixel.
 */
@Composable
fun ControlCenterAppearanceSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    ControlCenterPreferences.init(context)
    val value by ControlCenterPreferences.state.collectAsState()
    var advanced by remember { mutableStateOf(false) }
    val save: ((ControlCenterPreferences) -> ControlCenterPreferences) -> Unit =
        { change -> ControlCenterPreferences.update(context, change) }

    SettingsPage(title = "Control Center", onBack = onBack) {
        item {
            SectionHeader("Pengaturan utama")
            SettingsCard {
                SwitchRow(
                    title = "Aktifkan Control Center",
                    description = "Matikan untuk menonaktifkan seluruh panel Control Center.",
                    checked = value.controlCenterEnabled,
                    onCheckedChange = { v -> save { it.copy(controlCenterEnabled = v) } },
                )
                SwitchRow(
                    title = "Tombol pintas tepi layar",
                    description = "Garis kecil untuk membuka Control Center.",
                    checked = value.handleEnabled,
                    onCheckedChange = { v -> save { it.copy(handleEnabled = v) } },
                )
            }
        }
        item {
            SectionHeader("Tampilan")
            SettingsCard {
                Text("Gaya latar", modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                SegmentedControl(
                    options = listOf("Jernih", "Glass", "Solid"),
                    selectedIndex = value.backgroundMode.coerceIn(0, 2),
                    onSelect = { i -> save { it.copy(backgroundMode = i) } },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                PrefSlider("Kekuatan blur", value.blurIntensity, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(blurIntensity = v) } }
                PrefSlider("Transparansi panel", value.panelOpacity, 0.45f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(panelOpacity = v) } }
                PrefSlider("Gelapkan latar", value.backgroundDim, 0f..ControlCenterPreferences.MAX_DIM, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(backgroundDim = v) } }
                SegmentedControl(
                    options = listOf("Otomatis", "Biru", "Hijau", "Oranye"),
                    selectedIndex = value.indicatorColor,
                    onSelect = { i -> save { it.copy(indicatorColor = i) } },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            SectionFooter("Geser pengaturan untuk melihat perubahan. Blur 0% berarti latar tidak diburamkan.")
        }
        item {
            PrimaryButton(
                if (advanced) "Tutup pengaturan lanjutan" else "Pengaturan lanjutan",
                onClick = { advanced = !advanced },
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        if (advanced) {
            item {
                SectionHeader("Strip dan mode bermain")
                SettingsCard {
                    SwitchRow(
                        title = "Sembunyikan strip saat layar mendatar",
                        description = "Mencegah strip muncul dan menangkap sentuhan saat bermain game.",
                        checked = value.disableStripsInLandscape,
                        onCheckedChange = { v -> save { it.copy(disableStripsInLandscape = v) } },
                    )
                    SwitchRow(
                        title = "Strip aplikasi terbaru",
                        description = "Ketuk dua kali garis kiri untuk membuka aplikasi terbaru.",
                        checked = value.recentsEnabled,
                        onCheckedChange = { v -> save { it.copy(recentsEnabled = v) } },
                    )
                    if (value.recentsEnabled) {
                        val shizukuReady = Shell.available()
                        SwitchRow(
                            title = "Tampilan Recent ala iOS",
                            description = if (shizukuReady) "Gunakan kartu aplikasi bertumpuk." else "Memerlukan Shizuku; tanpa itu Recent bawaan HP tetap digunakan.",
                            checked = value.recentsSwitcher,
                            onCheckedChange = { v -> save { it.copy(recentsSwitcher = v) } },
                        )
                        PrefSlider("Panjang strip Recent", value.recentsLength, ControlCenterPreferences.MIN_HANDLE_LENGTH..ControlCenterPreferences.MAX_HANDLE_LENGTH, { "${it.roundToInt()} dp" }) { v -> save { it.copy(recentsLength = v) } }
                        SegmentedControl(options = listOf("Kiri", "Tengah"), selectedIndex = value.recentsPosition, onSelect = { i -> save { it.copy(recentsPosition = i) } }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                    PrefSlider("Panjang tombol pintas", value.handleLength, ControlCenterPreferences.MIN_HANDLE_LENGTH..ControlCenterPreferences.MAX_HANDLE_LENGTH, { "${it.roundToInt()} dp" }) { v -> save { it.copy(handleLength = v) } }
                    PrefSlider("Transparansi tombol pintas", value.handleAlpha, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(handleAlpha = v) } }
                }
            }
            item {
                SectionHeader("Ukuran dan posisi panel")
                SettingsCard {
                    PrefSlider("Ukuran panel", value.scale, 0.75f..1.2f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(scale = v) } }
                    PrefSlider("Geser kiri / kanan", value.offsetX, -48f..48f, { "${it.roundToInt()} dp" }) { v -> save { it.copy(offsetX = v) } }
                    PrefSlider("Geser atas / bawah", value.offsetY, -48f..48f, { "${it.roundToInt()} dp" }) { v -> save { it.copy(offsetY = v) } }
                    PrefSlider("Bulat sudut panel", value.panelCornerRadius, 16f..48f, { "${it.roundToInt()} dp" }) { v -> save { it.copy(panelCornerRadius = v) } }
                }
            }
        }
        item {
            Spacer(Modifier.height(16.dp))
            PrimaryButton("Kembalikan pengaturan awal", onClick = { ControlCenterPreferences.reset(context) })
            Spacer(Modifier.height(8.dp))
            PrimaryButton("Selesai", onClick = onBack)
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** [SliderRow] that follows the dragged finger locally and saves once, when the drag ends. */
@Composable
private fun PrefSlider(
    title: String,
    saved: Float,
    range: ClosedFloatingPointRange<Float>,
    label: (Float) -> String,
    onSave: (Float) -> Unit,
) {
    var dragged by remember(saved) { mutableFloatStateOf(saved) }
    SliderRow(
        title = title,
        value = dragged,
        valueText = label(dragged),
        onValueChange = { dragged = it.coerceIn(range) },
        onValueChangeFinished = { onSave(dragged) },
        valueRange = range,
        onValueChangeCancelled = { dragged = saved },
    )
}
