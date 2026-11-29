package com.hoisly.launcher.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.lockscreen.HoislyLockScreenActivity
import com.hoisly.launcher.lockscreen.LockScreenPreferences
import kotlin.math.roundToInt

/** Pengaturan Lock Screen Hiosly. Keamanan (PIN, pola, sidik jari) tidak diubah. */
@Composable
fun LockScreenSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    LockScreenPreferences.init(context)
    val prefs by LockScreenPreferences.state.collectAsState()
    val status by LockScreenPreferences.lastLaunch.collectAsState()
    val set: ((LockScreenPreferences) -> LockScreenPreferences) -> Unit = { LockScreenPreferences.update(context, it) }
    var scale by remember(prefs.clockScale) { mutableFloatStateOf(prefs.clockScale) }
    var dim by remember(prefs.dim) { mutableFloatStateOf(prefs.dim) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            set { it.copy(wallpaperUri = uri.toString()) }
        }
    }

    SettingsPage(title = "Lock Screen", onBack = onBack) {
        item {
            SettingsCard {
                SwitchRow(
                    title = "Aktifkan Lock Screen Hiosly",
                    description = "Tampil otomatis saat layar menyala. PIN, pola, dan sidik jari tetap ditangani keamanan Android.",
                    checked = prefs.enabled,
                    onCheckedChange = { v -> set { it.copy(enabled = v) } },
                )
            }
            SectionFooter("Status bar sistem saat ini disembunyikan pada layar lockscreen. Ikon notifikasi sistem tidak dapat dipilih satu per satu melalui API Android biasa. Geser ke atas hanya meminta Android membuka kunci.")
        }
        item { SectionHeader("Tampilan") }
        item {
            SettingsCard {
                SwitchRow("Tanggal dan acara", prefs.showDate, { v -> set { it.copy(showDate = v) } })
                SwitchRow("Jam liquid glass", prefs.liquidClock, { v -> set { it.copy(liquidClock = v) } })
                SwitchRow("Widget baterai dan musik", prefs.showWidgets, { v -> set { it.copy(showWidgets = v) } })
                SwitchRow("Tombol senter dan kamera", prefs.showShortcuts, { v -> set { it.copy(showShortcuts = v) } })
            }
        }
        item { SectionHeader("Jam dan wallpaper") }
        item {
            SettingsCard {
                SliderRow(
                    title = "Ukuran jam",
                    value = scale,
                    valueText = "${(scale * 100).roundToInt()}%",
                    onValueChange = { scale = it },
                    onValueChangeFinished = { set { p -> p.copy(clockScale = scale) } },
                    onValueChangeCancelled = { scale = prefs.clockScale },
                    valueRange = 0.7f..2f,
                )
                SliderRow(
                    title = "Redup wallpaper",
                    value = dim,
                    valueText = "${(dim * 100).roundToInt()}%",
                    onValueChange = { dim = it },
                    onValueChangeFinished = { set { p -> p.copy(dim = dim) } },
                    onValueChangeCancelled = { dim = prefs.dim },
                    valueRange = 0f..0.6f,
                )
                NavRow(Icons.Rounded.Image, "Pilih wallpaper dari Galeri", onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    value = if (prefs.wallpaperUri.isBlank()) "Bawaan" else "Kustom")
                NavRow(Icons.Rounded.Refresh, "Pakai wallpaper bawaan", onClick = { set { it.copy(wallpaperUri = "") } })
            }
        }
        item { SectionHeader("Coba") }
        item {
            SettingsCard {
                NavRow(Icons.Rounded.Lock, "Pratinjau Lock Screen", onClick = {
                    context.startActivity(Intent(context, HoislyLockScreenActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                })
                NavRow(Icons.Rounded.Refresh, "Atur ulang pengaturan", onClick = { LockScreenPreferences.reset(context) })
            }
            SectionFooter("Status terakhir: $status")
            Spacer(Modifier.height(4.dp).padding(0.dp))
        }
    }
}
