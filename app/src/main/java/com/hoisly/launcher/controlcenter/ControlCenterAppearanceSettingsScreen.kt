package com.hoisly.launcher.controlcenter

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
    val scope = rememberCoroutineScope()

    SettingsPage(title = "Control Center & Recent Apps", onBack = onBack) {
        item {
            SectionHeader("Latar belakang")
            SettingsCard {
                Text(
                    "Blur real-time: AKTIF \u2713 (dari Hoisly)",
                    modifier = Modifier.padding(16.dp),
                )
            }
            SectionFooter("Blur digambar langsung oleh Hoisly dari layar di belakang Control Center, jadi tidak perlu mengubah Opsi Pengembang atau Hemat Baterai. Atur kekuatannya di \"Kekuatan blur\" (0\u2013100%).")
        }
        item {
            SectionHeader("Strip Control Center")
            SettingsCard {
                SwitchRow(
                    title = "Aktifkan Control Center",
                    description = "Aktifkan atau nonaktifkan panel Control Center.",
                    checked = value.controlCenterEnabled,
                    onCheckedChange = { v -> save { it.copy(controlCenterEnabled = v) } },
                )
                SwitchRow(
                    title = "Swipe Control Center",
                    description = "Geser ke bawah dari tepi atas layar (sisi kanan) untuk membuka Control Center di SEMUA aplikasi, bukan cuma di home.",
                    checked = value.swipeEnabled,
                    onCheckedChange = { v -> save { it.copy(swipeEnabled = v) } },
                )
                SwitchRow(
                    title = "Volume Hoisly",
                    description = "Tampilan volume bergaya iOS. Tekan tombol volume untuk memunculkannya, lalu geser dengan jari untuk mengatur. Matikan untuk memakai volume bawaan HP.",
                    checked = value.volumeHudEnabled,
                    onCheckedChange = { v -> save { it.copy(volumeHudEnabled = v) } },
                )
                if (value.swipeEnabled) {
                    PrefSlider("Tinggi area swipe", value.swipeHeight, ControlCenterPreferences.MIN_SWIPE_HEIGHT..ControlCenterPreferences.MAX_SWIPE_HEIGHT, { "${it.roundToInt()} dp" }) { v -> save { it.copy(swipeHeight = v) } }
                    PrefSlider("Lebar area swipe", value.swipeWidth, 0.3f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(swipeWidth = v) } }
                    PrefSlider("Jarak area swipe dari bawah", value.recentsZoneBottom, 0f..200f, { "${it.roundToInt()} dp" }) { v -> save { it.copy(recentsZoneBottom = v) } }
                    SwitchRow(
                        title = "Tampilkan area swipe",
                        description = "Beri warna biru tipis pada area swipe supaya posisinya kelihatan.",
                        checked = value.swipeShowZone,
                        onCheckedChange = { v -> save { it.copy(swipeShowZone = v) } },
                    )
                }
            }
        }
        item {
            SectionHeader("Usap Recent Apps")
            SettingsCard {
                SwitchRow(
                    title = "Swipe Recent Apps",
                    description = "Usap dari pojok kiri bawah untuk membuka aplikasi terbaru.",
                    checked = value.recentsEnabled,
                    onCheckedChange = { v -> save { it.copy(recentsEnabled = v) } },
                )
                if (value.recentsEnabled) {
                    SwitchRow(
                        title = "Recent Apps bergaya iOS",
                        description = if (Shell.available()) "Gunakan kartu aplikasi bertumpuk." else "Memerlukan Shizuku. Jika tidak tersedia, Recent bawaan HP akan dibuka.",
                        checked = value.recentsSwitcher,
                        onCheckedChange = { v -> save { it.copy(recentsSwitcher = v) } },
                    )
                    PrefSlider("Tinggi area swipe", value.recentsZoneHeight, 12f..240f, { "${it.roundToInt()} dp" }) { v -> save { it.copy(recentsZoneHeight = v) } }
                    PrefSlider("Lebar area swipe", value.recentsZoneWidth, 48f..400f, { "${it.roundToInt()} dp" }) { v -> save { it.copy(recentsZoneWidth = v) } }
                    SwitchRow(
                        title = "Tampilkan area swipe",
                        description = "Beri warna biru tipis pada area swipe supaya posisinya kelihatan.",
                        checked = value.recentsShowZone,
                        onCheckedChange = { v -> save { it.copy(recentsShowZone = v) } },
                    )
                }
                SwitchRow(
                    title = "Matikan swipe saat layar mendatar",
                    description = "Mencegah area swipe mengganggu saat bermain game.",
                    checked = value.disableStripsInLandscape,
                    onCheckedChange = { v -> save { it.copy(disableStripsInLandscape = v) } },
                )
            }
        }
        item {
            var open by rememberSaveable { mutableStateOf(false) }
            SectionHeader("Liquid Glass")
            SettingsCard {
                Row(
                    Modifier.fillMaxWidth().clickable { open = !open }.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Setelan Liquid Glass")
                    Text(if (open) "\u25B2" else "\u25BC")
                }
                if (open) {
                    PrefSlider("Saturasi warna", value.lgSaturation, 0f..2f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(lgSaturation = v) } }
                    PrefSlider("Efek kedalaman", value.lgDepth, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(lgDepth = v) } }
                    PrefSlider("Gendut kapsul", value.capsuleBulge, 0f..0.08f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(capsuleBulge = v) } }
                    PrefSlider("Timbul", value.lgEmboss, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(lgEmboss = v) } }
                    PrefSlider("Refraksi (lengkungan kaca)", value.lgRefraction, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(lgRefraction = v) } }
                    PrefSlider("Bias warna (pelangi tepi)", value.lgDispersion, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(lgDispersion = v) } }
                    PrefSlider("Kilau tepi", value.lgShine, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(lgShine = v) } }
                    PrefSlider("Kabut putih", value.lgMilk, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(lgMilk = v) } }
                    PrefSlider("Blur kaca", value.liquidBlur, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(liquidBlur = v) } }
                    PrefSlider("Tebal garis tepi", value.lgEdge, 0f..4f, { "${it.roundToInt()} dp" }) { v -> save { it.copy(lgEdge = v) } }
                }
            }
        }
        item {
            SectionHeader("Tampilan Control Center")
            SettingsCard {
                PrefSlider("Kekuatan blur", value.blurIntensity, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(blurIntensity = v) } }
                PrefSlider("Transparansi panel", value.panelOpacity, 0.45f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(panelOpacity = v) } }
                PrefSlider("Gelapkan latar", value.backgroundDim, 0f..ControlCenterPreferences.MAX_DIM, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(backgroundDim = v) } }
            }
            val diagStatus by ShadeBackdrop.status.collectAsState()
            val diagCross by ShadeBackdrop.crossBlurAllowed.collectAsState()
            SectionFooter("Diagnostik blur: Android ${android.os.Build.VERSION.SDK_INT} · blur jendela sistem ${if (diagCross) "AKTIF" else "MATI (diizinkan HP? cek Opsi Pengembang / Hemat Baterai)"} · ${diagStatus}")
            SectionFooter("Perubahan disimpan otomatis dan langsung diterapkan oleh layanan Control Center.")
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
        item {
            SectionHeader("Diagnosa font sistem")
            SectionFooter("Untuk menyiapkan emoji sistem tanpa zFont. Hanya membaca info HP lewat Shizuku, tidak mengubah apa pun. Tombol di bawah menyalin laporan ke clipboard, lalu tempel ke chat.")
            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                "Salin laporan diagnosa font",
                enabled = Shell.available(),
                onClick = {
                    scope.launch {
                        val report = FontDiagnostic.collect()
                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("hoisly-font-diagnostic", report))
                        android.widget.Toast.makeText(context, "Laporan disalin (" + report.length + " karakter). Tempel ke chat.", android.widget.Toast.LENGTH_LONG).show()
                    }
                },
            )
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
