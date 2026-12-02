package com.hoisly.launcher.controlcenter

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
    val save: ((ControlCenterPreferences) -> ControlCenterPreferences) -> Unit =
        { change -> ControlCenterPreferences.update(context, change) }

    SettingsPage(title = "Control Center", onBack = onBack) {
        item {
            SectionHeader("Strip pembuka")
            SettingsCard {
                PrefSlider("Transparansi strip", value.handleAlpha, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v ->
                    save { it.copy(handleAlpha = v) }
                }
                PrefSlider(
                    "Panjang strip", value.handleLength,
                    ControlCenterPreferences.MIN_HANDLE_LENGTH..ControlCenterPreferences.MAX_HANDLE_LENGTH,
                    { "${it.roundToInt()} dp" },
                ) { v -> save { it.copy(handleLength = v) } }
            }
            SectionFooter(
                "Garis tipis di bawah ikon status bar, sisi kanan. Ketuk untuk membuka Control Center, di portrait maupun landscape. " +
                    "0% = tidak terlihat tapi tetap bisa diketuk. Area ketuk selalu sedikit lebih lebar dari garisnya.",
            )
        }
        item {
            SectionHeader("Strip aplikasi terbaru")
            SettingsCard {
                SwitchRow(
                    title = "Aktifkan strip recent app",
                    description = "Ketuk dua kali strip untuk membuka aplikasi terbaru.",
                    checked = value.recentsEnabled,
                    onCheckedChange = { v -> save { it.copy(recentsEnabled = v) } },
                )
                if (value.recentsEnabled) {
                    val shizukuReady = Shell.available()
                    SwitchRow(
                        title = "Tampilan bertumpuk ala iOS",
                        description = if (shizukuReady) "Kartu aplikasi bertumpuk: geser ke samping, geser kartu ke atas untuk menutup."
                        else "Butuh Shizuku. Selama Shizuku belum aktif, yang terbuka tetap recent app bawaan HP.",
                        checked = value.recentsSwitcher,
                        onCheckedChange = { v -> save { it.copy(recentsSwitcher = v) } },
                    )
                    if (value.recentsSwitcher && !shizukuReady) {
                        PrimaryButton(
                            if (Shell.installedAndRunning()) "Izinkan Shizuku untuk Hoisly" else "Shizuku belum berjalan, buka Shizuku dulu",
                            onClick = { Shell.requestPermission() },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    PrefSlider("Transparansi strip", value.recentsAlpha, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v ->
                        save { it.copy(recentsAlpha = v) }
                    }
                    PrefSlider(
                        "Panjang strip", value.recentsLength,
                        ControlCenterPreferences.MIN_HANDLE_LENGTH..ControlCenterPreferences.MAX_HANDLE_LENGTH,
                        { "${it.roundToInt()} dp" },
                    ) { v -> save { it.copy(recentsLength = v) } }
                    SegmentedControl(
                        options = listOf("Kiri", "Tengah"),
                        selectedIndex = value.recentsPosition,
                        onSelect = { i -> save { it.copy(recentsPosition = i) } },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            SectionFooter(
                "Garis tipis di bawah status bar, sisi kiri (atau tengah). Cukup ketuk 2x untuk langsung ke aplikasi terbaru. " +
                    "Satu ketukan tidak melakukan apa-apa, jadi tidak mengganggu aplikasi di bawahnya. Tidak tampil di lock screen.",
            )
        }
        item {
            SectionHeader("Strip di landscape")
            SettingsCard {
                SwitchRow(
                    title = "Matikan kedua strip saat landscape",
                    description = "Strip Control Center dan strip recent hilang total saat layar miring, jadi tidak ada yang bisa kepencet waktu main game.",
                    checked = value.stripsOffInLandscape,
                    onCheckedChange = { v -> save { it.copy(stripsOffInLandscape = v) } },
                )
            }
            SectionFooter(
                "Portrait tidak berubah. Selama aktif, Control Center dan Recents tidak bisa dibuka lewat strip di landscape; " +
                    "putar HP ke portrait atau matikan opsi ini kalau perlu.",
            )
        }
        item {
            SectionHeader("Ukuran dan posisi panel")
            SettingsCard {
                PrefSlider("Ukuran panel", value.scale, 0.75f..1.2f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(scale = v) } }
                PrefSlider("Geser horizontal", value.offsetX, -48f..48f, { "${it.roundToInt()} dp" }) { v -> save { it.copy(offsetX = v) } }
                PrefSlider("Geser vertikal", value.offsetY, -48f..48f, { "${it.roundToInt()} dp" }) { v -> save { it.copy(offsetY = v) } }
            }
        }
        item {
            Spacer(Modifier.height(24.dp))
            PrimaryButton("Reset ke bawaan", onClick = { ControlCenterPreferences.reset(context) })
            Spacer(Modifier.height(10.dp))
            PrimaryButton("Selesai", onClick = onBack)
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
