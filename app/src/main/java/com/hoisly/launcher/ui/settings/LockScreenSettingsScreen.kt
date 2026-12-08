package com.hoisly.launcher.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import com.hoisly.launcher.lockscreen.LockScreenActivity
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import com.hoisly.launcher.lockscreen.HoislyPinSecurity
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.hoisly.launcher.lockscreen.LockScreenPreferences
import com.hoisly.launcher.lockscreen.LockSubjectLayer
import com.hoisly.launcher.lockscreen.LockWallpaperInstaller
import com.hoisly.launcher.lockscreen.ShortcutAppPickerDialog
import com.hoisly.launcher.lockscreen.loadShortcutLabel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

/**
 * Lock Screen settings: choose a preset, preview it over the active wallpaper, and mix independent
 * clock, font, widget, music and notification components.
 */
@Composable
fun LockScreenSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    LockScreenPreferences.init(context)
    val prefs by LockScreenPreferences.state.collectAsState()
    val status by LockScreenPreferences.lastLaunch.collectAsState()
    // Studio (clock, date, shortcuts / widgets, notifications): also reachable from the settings search.
    var showStudio by remember { mutableStateOf(false) }
    var studioOnWidgets by remember { mutableStateOf(false) }
    val deepLink = SettingsDeepLink.pending
    androidx.compose.runtime.LaunchedEffect(deepLink) {
        if (SettingsDeepLink.consume(SettingsDeepLink.LOCK_WIDGETS)) { studioOnWidgets = true; showStudio = true }
        else if (SettingsDeepLink.consume(SettingsDeepLink.LOCK_STUDIO)) { studioOnWidgets = false; showStudio = true }
    }
    if (showStudio) {
        com.hoisly.launcher.lockscreen.LockScreenVisualEditor(
            prefs = prefs,
            onWallpaper = {},
            onDismiss = { showStudio = false },
            onToggleTorch = {},
            onCamera = {},
            startOnWidgets = studioOnWidgets,
        )
    }
    // Depth effect (manual): the user picks a transparent PNG (the wallpaper's subject, cut out) that is drawn in front of the clock.
    val layerScope = rememberCoroutineScope()
    val layerVersion by LockSubjectLayer.version.collectAsState()
    val hasLayer = remember(layerVersion) { LockSubjectLayer.exists(context) }
    var layerMessage by remember { mutableStateOf("") }
    val pickLayer = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) layerScope.launch {
            layerMessage = if (LockSubjectLayer.import(context, uri)) "PNG berhasil dipasang." else "Gagal membaca gambar itu."
        }
    }
    // Wallpaper installed from Hoisly: Home + Lock get the same screen-sized picture.
    remember { LockWallpaperInstaller.init(context) }
    val installBusy by LockWallpaperInstaller.busy.collectAsState()
    val installMessage by LockWallpaperInstaller.message.collectAsState()
    val pickWallpaper = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) LockWallpaperInstaller.installAsync(context, uri)
    }
    var pickingShortcut by remember { mutableStateOf(0) }
    if (pickingShortcut != 0) {
        ShortcutAppPickerDialog(
            title = if (pickingShortcut == 1) "Pintasan kiri (bawaan: Spotify)" else "Pintasan kanan (bawaan: TikTok)",
            onPick = { pkg ->
                LockScreenPreferences.update(context) { if (pickingShortcut == 1) it.copy(shortcutApp1 = pkg) else it.copy(shortcutApp2 = pkg) }
            },
            onDismiss = { pickingShortcut = 0 },
        )
    }
    var pinPage by remember { mutableStateOf(false) }
    var pinAction by remember { mutableStateOf("change") }
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }
    var pinEnabled by remember { mutableStateOf(HoislyPinSecurity.isEnabled(context)) }
    val hasPin = HoislyPinSecurity.isConfigured(context)
    SettingsPage(title = "Lock Screen", onBack = onBack) {
        item {
            SettingsCard {
                SwitchRow(
                    title = "Aktifkan Lock Screen Hoisly",
                    description = "Tampil otomatis saat layar menyala. Setelah reboot, pastikan layanan Aksesibilitas Hoisly dan fitur ini tetap aktif.",
                    checked = prefs.enabled,
                    onCheckedChange = { v -> LockScreenPreferences.update(context) { it.copy(enabled = v) } },
                )
            }
            SectionFooter("Geser ke atas atau ketuk cincin sidik jari untuk membuka.")
        }
        item {
            SettingsCard {
                SwitchRow(
                    title = "Aktifkan AOD",
                    description = "Ketuk layar 2 kali pada Lockscreen Hiosly untuk masuk atau keluar dari AOD. Saat aktif, hanya hari, tanggal, bulan, dan jam yang terlihat.",
                    checked = prefs.aodEnabled,
                    onCheckedChange = { enabled ->
                        LockScreenPreferences.update(context) { it.copy(aodEnabled = enabled) }
                    },
                )
            }
            SectionFooter("AOD menampilkan hari, tanggal, bulan, dan jam Hiosly saja dengan latar hitam total. Fitur ini dapat digunakan pada layar IPS maupun OLED.")
        }
        item {
            SettingsCard {
                NavRow(Icons.Rounded.Lock, "Studio Layar Kunci: jam, widget, pintasan", onClick = { studioOnWidgets = false; showStudio = true })
                NavRow(Icons.Rounded.PlayArrow, "Preview Lock Screen", onClick = {
                    val intent = Intent(context, LockScreenActivity::class.java)
                        .putExtra(LockScreenActivity.EXTRA_PREVIEW, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                })
                val overlayOk = Settings.canDrawOverlays(context)
                NavRow(
                    Icons.Rounded.Settings,
                    "Izin tampil di atas aplikasi lain",
                    value = if (overlayOk) "Aktif" else "Belum aktif",
                    onClick = {
                        val i = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(i) }
                    },
                )
            }
            SectionFooter("Status terakhir: $status\n\nKalau lockscreen tidak muncul saat layar menyala, aktifkan izin \"tampil di atas aplikasi lain\" dan pastikan layanan Aksesibilitas Hoisly menyala.")
        }
        item {
            SettingsCard {
                NavRow(
                    Icons.Rounded.Image,
                    "Pasang wallpaper",
                    value = if (installBusy) "Memproses…" else null,
                    onClick = { if (!installBusy) pickWallpaper.launch("image/*") },
                )
            }
            SectionFooter(
                "Wallpaper dipasang ke Home Screen dan Lock Screen sekaligus dengan ukuran yang sama persis, " +
                    "dan PNG depth lama otomatis dihapus." +
                    if (installMessage.isNotEmpty()) "\n\n$installMessage" else "",
            )
        }
        item {
            SettingsCard {
                SwitchRow(
                    title = "Widget hello",
                    description = "Tulisan hello di kanan bawah. Menggantikan dua pintasan aplikasi.",
                    checked = prefs.showHello,
                    onCheckedChange = { v -> LockScreenPreferences.update(context) { it.copy(showHello = v) } },
                )
                NavRow(
                    Icons.Rounded.Settings,
                    "Pintasan aplikasi kiri",
                    value = if (prefs.shortcutApp1.isBlank()) "Spotify" else (loadShortcutLabel(context, prefs.shortcutApp1) ?: prefs.shortcutApp1),
                    onClick = { pickingShortcut = 1 },
                )
                NavRow(
                    Icons.Rounded.Settings,
                    "Pintasan aplikasi kanan",
                    value = if (prefs.shortcutApp2.isBlank()) "TikTok" else (loadShortcutLabel(context, prefs.shortcutApp2) ?: prefs.shortcutApp2),
                    onClick = { pickingShortcut = 2 },
                )
            }
            SectionFooter("Pintasan aplikasi tampil di kanan bawah selama widget hello mati.")
        }
        item {
            SettingsCard {
                NavRow(
                    Icons.Rounded.Image,
                    if (hasLayer) "Ganti PNG transparan" else "Pilih PNG transparan",
                    value = if (hasLayer) "Terpasang" else "Belum ada",
                    onClick = { pickLayer.launch("image/*") },
                )
                if (hasLayer) {
                    NavRow(Icons.Rounded.Delete, "Hapus PNG transparan", onClick = {
                        LockSubjectLayer.remove(context)
                        layerMessage = "PNG dihapus."
                    })
                }
            }
            SectionFooter(
                "Depth effect (jam di belakang objek): pilih PNG berlatar transparan, yaitu objek dari wallpaper yang sama " +
                    "(orang, mobil, dll.) hasil cutout, dengan proporsi gambar yang sama seperti wallpaper. PNG tampil di depan jam " +
                    "dan langsung menghilang saat layar kunci di-swipe ke atas." +
                    if (layerMessage.isNotEmpty()) "\n\n$layerMessage" else "",
            )
        }
        item {
            SettingsCard {
                androidx.compose.material3.Text(
                    "Keamanan PIN Hoisly",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    fontWeight = FontWeight.SemiBold,
                )
                SwitchRow(
                    title = "Gunakan PIN saat unlock",
                    checked = pinEnabled,
                    onCheckedChange = { enabled ->
                        pinEnabled = enabled
                        HoislyPinSecurity.setEnabled(context, enabled)
                    },
                    description = "OFF melewati PIN Hoisly. PIN tersimpan dan bisa digunakan lagi saat ON.",
                )
                NavRow(Icons.Rounded.Lock, if (HoislyPinSecurity.isConfigured(context)) "Ganti PIN" else "Atur PIN", onClick = {
                    pinAction = "change"
                    oldPin = ""; newPin = ""; confirmPin = ""; pinError = ""
                    pinPage = true
                })
                if (HoislyPinSecurity.isConfigured(context)) {
                    NavRow(Icons.Rounded.Refresh, "Reset / hapus PIN", onClick = {
                        pinAction = "reset"
                        oldPin = ""; newPin = ""; confirmPin = ""; pinError = ""
                        pinPage = true
                    })
                }
            }
            SectionFooter("Ganti PIN memerlukan PIN lama. Reset akan menghapus PIN Hoisly setelah PIN lama diverifikasi. Sakelar ON/OFF hanya mengatur PIN internal Hoisly, bukan keamanan layar kunci Android.")
        }

    }


    if (pinPage) {
        SettingsPage(
            title = if (pinAction == "reset") "Reset PIN Hoisly" else if (hasPin) "Ganti PIN Hoisly" else "Atur PIN Hoisly",
            onBack = { pinPage = false },
        ) {
            item {
                SettingsCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            if (pinAction == "reset") "Verifikasi PIN lama untuk menghapus PIN."
                            else if (hasPin) "Masukkan PIN lama, lalu buat PIN baru 4 digit."
                            else "Buat PIN 4 digit untuk melindungi proses unlock HOISLY.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (hasPin) {
                            OutlinedTextField(
                                value = oldPin,
                                onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) oldPin = it },
                                label = { Text("PIN lama") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (pinAction == "change") {
                            OutlinedTextField(
                                value = newPin,
                                onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                                label = { Text("PIN baru (4 digit)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = confirmPin,
                                onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirmPin = it },
                                label = { Text("Ulangi PIN baru") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (pinError.isNotBlank()) {
                            Text(pinError, color = MaterialTheme.colorScheme.error)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { pinPage = false },
                                modifier = Modifier.weight(1f),
                            ) { Text("Batal") }
                            Button(
                                onClick = {
                                    val validOld = !hasPin || HoislyPinSecurity.verify(context, oldPin)
                                    when {
                                        !validOld -> pinError = "PIN lama salah."
                                        pinAction == "reset" -> {
                                            HoislyPinSecurity.clear(context)
                                            pinEnabled = false
                                            HoislyPinSecurity.setEnabled(context, false)
                                            pinPage = false
                                        }
                                        newPin.length != 4 -> pinError = "PIN baru harus 4 digit."
                                        newPin != confirmPin -> pinError = "Konfirmasi PIN tidak sama."
                                        else -> {
                                            HoislyPinSecurity.setPin(context, newPin)
                                            pinEnabled = true
                                            HoislyPinSecurity.setEnabled(context, true)
                                            pinPage = false
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text(if (pinAction == "reset") "Hapus PIN" else "Simpan PIN") }
                        }
                    }
                }
                SectionFooter("PIN lama diverifikasi sebelum PIN diganti atau dihapus. PIN hanya mengatur keamanan internal HOISLY, bukan PIN sistem Android.")
            }
        }
        return
    }
}

