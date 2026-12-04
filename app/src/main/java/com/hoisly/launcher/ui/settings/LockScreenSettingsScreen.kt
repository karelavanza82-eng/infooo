package com.hoisly.launcher.ui.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.hoisly.launcher.lockscreen.LockScreenActivity
import com.hoisly.launcher.lockscreen.LockScreenPreferences
import com.hoisly.launcher.lockscreen.LockScreenVisualEditor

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
    var showVisualEditor by remember { mutableStateOf(false) }
    var pinPage by remember { mutableStateOf(false) }
    var pinAction by remember { mutableStateOf("change") }
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }
    var pinEnabled by remember { mutableStateOf(HoislyPinSecurity.isEnabled(context)) }
    val hasPin = HoislyPinSecurity.isConfigured(context)
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            LockScreenPreferences.update(context) { it.copy(wallpaperUri = uri.toString()) }
        }
    }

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
            SectionFooter("Geser ke atas atau ketuk cincin sidik jari untuk membuka. Tahan lama di lock screen untuk ganti wallpaper dan kecerahan jam.")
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
        item { SectionHeader("Tampilan & mix and match") }
        item {
            SettingsCard {
                NavRow(Icons.Rounded.Image, "Buka editor visual lockscreen", onClick = { showVisualEditor = true })
                NavRow(Icons.Rounded.Image, "Ganti wallpaper", onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) })
                if (prefs.wallpaperUri.isNotBlank()) {
                    NavRow(Icons.Rounded.Wallpaper, "Pakai wallpaper sistem", onClick = { LockScreenPreferences.update(context) { it.copy(wallpaperUri = "") } })
                }
                NavRow(Icons.Rounded.Lock, "Pratinjau Lock Screen", onClick = { launchLockScreenPreview(context, edit = false) })
                SwitchRow("Tampilkan tanggal", prefs.showDate, { v -> LockScreenPreferences.update(context) { it.copy(showDate = v) } }, "Pisahkan tanggal dari tema preset.")
                SwitchRow("Widget baterai / cuaca", prefs.showWidgets, { v -> LockScreenPreferences.update(context) { it.copy(showWidgets = v) } }, "Komponen widget dapat diaktifkan terpisah.")
                SwitchRow("Widget musik", prefs.showMusic, { v -> LockScreenPreferences.update(context) { it.copy(showMusic = v) } }, "Tampilkan kartu musik saat ada pemutar.")
                SwitchRow("Notifikasi", prefs.showNotifications, { v -> LockScreenPreferences.update(context) { it.copy(showNotifications = v) } }, "Tampilkan tumpukan notifikasi.")
                SegmentedControl(
                    options = listOf("Glass", "Compact"),
                    selectedIndex = if (prefs.notificationStyle == "compact") 1 else 0,
                    onSelect = { index -> LockScreenPreferences.update(context) { it.copy(notificationStyle = if (index == 1) "compact" else "glass") } },
                )
                NavRow(Icons.Rounded.Refresh, "Atur ulang tampilan", onClick = { LockScreenPreferences.reset(context) })
            }
            SectionFooter("Atur font, warna, lebar, tinggi, dan posisi jam melalui editor visual. Status terakhir: $status")
        }
    }

    if (showVisualEditor) {
        LockScreenVisualEditor(
            prefs = prefs,
            onWallpaper = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
            onDismiss = { showVisualEditor = false },
        )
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

private fun launchLockScreenPreview(context: Context, edit: Boolean) {
    context.startActivity(
        Intent(context, LockScreenActivity::class.java)
            .putExtra(LockScreenActivity.EXTRA_EDIT, edit)
            .putExtra(LockScreenActivity.EXTRA_PREVIEW, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS),
    )
}
