package com.hoisly.launcher.controlcenter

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

    SettingsPage(title = "Strip & Recent Apps", onBack = onBack) {
        item {
            SectionHeader("Latar belakang")
            val blurOn by ShadeBackdrop.crossBlurAllowed.collectAsState()
            SettingsCard {
                Text(
                    if (blurOn) "Blur real-time: AKTIF \u2713 (blur jendela sistem)" else "Blur real-time: MATI \u2717 (HP melarang blur jendela)",
                    modifier = Modifier.padding(16.dp),
                )
            }
            SectionFooter(
                if (blurOn) "Layar di belakang Control Center diblur langsung oleh sistem, tanpa screenshot. Atur kekuatannya di \"Kekuatan blur\" (0\u2013100%)."
                else "Android sedang tidak mengizinkan blur jendela (hemat baterai, mode performa, atau opsi pengembang). Di beranda, wallpaper diblur sebagai pengganti. Di dalam aplikasi hanya ada lapisan gelap. Aktifkan lewat Shizuku atau adb: settings put global disable_window_blurs 0",
            )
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
                    title = "Strip Control Center",
                    description = "Garis kecil di bawah status bar untuk membuka Control Center.",
                    checked = value.handleEnabled,
                    onCheckedChange = { v -> save { it.copy(handleEnabled = v) } },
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
                    SwitchRow(
                        title = "Tampilkan area swipe",
                        description = "Beri warna biru tipis pada area swipe supaya posisinya kelihatan.",
                        checked = value.swipeShowZone,
                        onCheckedChange = { v -> save { it.copy(swipeShowZone = v) } },
                    )
                }
                if (value.handleEnabled) {
                    PrefSlider("Panjang strip Control Center", value.handleLength, ControlCenterPreferences.MIN_HANDLE_LENGTH..ControlCenterPreferences.MAX_HANDLE_LENGTH, { "${it.roundToInt()} dp" }) { v -> save { it.copy(handleLength = v) } }
                    PrefSlider("Transparansi strip Control Center", value.handleAlpha, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(handleAlpha = v) } }
                    SwitchRow(
                        title = "Posisi bebas",
                        description = "Taruh strip di mana saja. Tahan strip setengah detik sampai bergetar, lalu geser ke tempat yang kamu mau. Atau pakai slider di bawah (Posisi tegak 100% = mepet bezel bawah).",
                        checked = value.handleFree,
                        onCheckedChange = { v -> save { it.copy(handleFree = v) } },
                    )
                    if (value.handleFree) {
                        PrefSlider("Posisi mendatar strip Control Center", value.handleX, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(handleX = v) } }
                        PrefSlider("Posisi tegak strip Control Center", value.handleY, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(handleY = v) } }
                    }
                }
            }
        }
        item {
            SectionHeader("Strip Recent Apps")
            SettingsCard {
                SwitchRow(
                    title = "Aktifkan strip Recent Apps",
                    description = "Ketuk dua kali strip untuk membuka aplikasi terbaru.",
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
                    PrefSlider("Panjang strip Recent Apps", value.recentsLength, ControlCenterPreferences.MIN_HANDLE_LENGTH..ControlCenterPreferences.MAX_HANDLE_LENGTH, { "${it.roundToInt()} dp" }) { v -> save { it.copy(recentsLength = v) } }
                    PrefSlider("Transparansi strip Recent Apps", value.recentsAlpha, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(recentsAlpha = v) } }
                    if (!value.recentsFree) {
                        SegmentedControl(
                            options = listOf("Kiri", "Tengah"),
                            selectedIndex = value.recentsPosition,
                            onSelect = { i -> save { it.copy(recentsPosition = i) } },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    SwitchRow(
                        title = "Posisi bebas",
                        description = "Taruh strip Recent Apps di mana saja. Tahan strip setengah detik lalu geser, atau pakai slider (Posisi tegak 100% = mepet bezel bawah).",
                        checked = value.recentsFree,
                        onCheckedChange = { v -> save { it.copy(recentsFree = v) } },
                    )
                    if (value.recentsFree) {
                        PrefSlider("Posisi mendatar strip Recent Apps", value.recentsX, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(recentsX = v) } }
                        PrefSlider("Posisi tegak strip Recent Apps", value.recentsY, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(recentsY = v) } }
                    }
                }
            }
        }
        item {
            SectionHeader("Perilaku strip")
            SettingsCard {
                SwitchRow(
                    title = "Sembunyikan strip saat layar mendatar",
                    description = "Mencegah strip mengganggu kontrol saat bermain game atau memakai layar landscape.",
                    checked = value.disableStripsInLandscape,
                    onCheckedChange = { v -> save { it.copy(disableStripsInLandscape = v) } },
                )
            }
        }
        item {
            SectionHeader("Tampilan Control Center")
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
            val diagStatus by ShadeBackdrop.status.collectAsState()
            val diagCross by ShadeBackdrop.crossBlurAllowed.collectAsState()
            SectionFooter("Diagnostik blur: Android ${android.os.Build.VERSION.SDK_INT} · blur jendela sistem ${if (diagCross) "AKTIF" else "MATI (diizinkan HP? cek Opsi Pengembang / Hemat Baterai)"} · ${diagStatus}")
            SectionFooter("Perubahan strip disimpan otomatis dan langsung diterapkan oleh layanan Control Center.")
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
