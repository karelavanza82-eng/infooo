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
                var hasOwn by remember { androidx.compose.runtime.mutableStateOf(CcCustomBackground.exists(context)) }
                val pick = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
                ) { uri ->
                    if (uri != null) scope.launch {
                        val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { CcCustomBackground.save(context, uri) }
                        if (ok) hasOwn = true
                        else android.widget.Toast.makeText(context, "Gambar gagal disimpan", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
                SwitchRow(
                    title = "Wallpaper sendiri",
                    description = "Nyalakan untuk memilih gambar latar. Matikan untuk kembali ke wallpaper HP.",
                    checked = hasOwn,
                    onCheckedChange = { v ->
                        if (v) pick.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                        else { CcCustomBackground.clear(context); hasOwn = false }
                    },
                )
            }
            SectionFooter("Latar Control Center selalu gambar diam: wallpaper HP atau gambar pilihanmu. Layar tidak ditangkap. Untuk mengganti gambar, matikan lalu nyalakan lagi.")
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
                val volumeContext = androidx.compose.ui.platform.LocalContext.current
                SwitchRow(
                    title = "Volume Hoisly",
                    description = if (HoislyVolumeHud.isUnsupported(volumeContext)) HoislyVolumeHud.UNSUPPORTED_TEXT + " Matikan lalu nyalakan saklar ini untuk mencoba lagi."
                    else "Tampilan volume bergaya iOS. Tekan tombol volume untuk memunculkannya, lalu geser dengan jari untuk mengatur. Matikan untuk memakai volume bawaan HP.",
                    checked = value.volumeHudEnabled,
                    onCheckedChange = { v ->
                        if (v) HoislyVolumeHud.setUnsupported(volumeContext, false)
                        save { it.copy(volumeHudEnabled = v) }
                    },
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
                    SwitchRow(
                        title = "Pakai strip",
                        description = if (value.recentsStrip) "Ketuk strip 2x untuk membuka. Tahan lalu seret untuk memindahkan. Kejelasan 0% = tidak terlihat." else "Mati = usap dari area pojok.",
                        checked = value.recentsStrip,
                        onCheckedChange = { v -> save { it.copy(recentsStrip = v) } },
                    )
                    var open by remember { androidx.compose.runtime.mutableStateOf(false) }
                    PrimaryButton(
                        (if (value.recentsStrip) "Atur posisi & tebal strip " else "Atur area swipe ") + if (open) "▴" else "▾",
                        onClick = { open = !open },
                    )
                    if (open && value.recentsStrip) {
                        PrefSlider("Tebal", value.recentsThickness, 2f..24f, { "${it.roundToInt()} dp" }) { v -> save { it.copy(recentsThickness = v) } }
                        PrefSlider("Panjang", value.recentsLength, ControlCenterPreferences.MIN_HANDLE_LENGTH..ControlCenterPreferences.MAX_HANDLE_LENGTH, { "${it.roundToInt()} dp" }) { v -> save { it.copy(recentsLength = v) } }
                        PrefSlider("Kiri / kanan", value.recentsX, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(recentsX = v) } }
                        PrefSlider("Atas / bawah", value.recentsY, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(recentsY = v) } }
                        PrefSlider("Kejelasan", value.recentsAlpha, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(recentsAlpha = v) } }
                    } else if (open) {
                    PrefSlider("Tinggi area swipe", value.recentsZoneHeight, 12f..240f, { "${it.roundToInt()} dp" }) { v -> save { it.copy(recentsZoneHeight = v) } }
                    PrefSlider("Lebar area swipe", value.recentsZoneWidth, 48f..400f, { "${it.roundToInt()} dp" }) { v -> save { it.copy(recentsZoneWidth = v) } }
                    SwitchRow(
                        title = "Tampilkan area swipe",
                        description = "Beri warna biru tipis pada area swipe supaya posisinya kelihatan.",
                        checked = value.recentsShowZone,
                        onCheckedChange = { v -> save { it.copy(recentsShowZone = v) } },
                    )
                    }
                }
            }
        }
        item {
            SectionHeader("Tampilan Control Center")
            SettingsCard {
                PrefSlider("Kekuatan blur", value.blurIntensity, 0f..1f, { "${(it * 100).roundToInt()}%" }) { v -> save { it.copy(blurIntensity = v) } }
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
