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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.hoisly.launcher.lockscreen.LockScreenActivity
import com.hoisly.launcher.lockscreen.LockScreenPreferences
import com.hoisly.launcher.lockscreen.MAX_CLOCK_BRIGHTNESS
import com.hoisly.launcher.lockscreen.MAX_CLOCK_OFFSET_Y
import com.hoisly.launcher.lockscreen.MIN_CLOCK_OFFSET_Y
import com.hoisly.launcher.lockscreen.MIN_CLOCK_BRIGHTNESS
import kotlin.math.roundToInt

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
    var brightness by remember { mutableFloatStateOf(prefs.clockBrightness) }
    var clockOffset by remember { mutableFloatStateOf(prefs.clockOffsetY) }
    var pinDialog by remember { mutableStateOf(false) }
    var pinAction by remember { mutableStateOf("change") }
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }
    val hasPin = remember(pinDialog) { HoislyPinSecurity.isConfigured(context) }
    LaunchedEffect(prefs.clockBrightness) { brightness = prefs.clockBrightness }
    LaunchedEffect(prefs.clockOffsetY) { clockOffset = prefs.clockOffsetY }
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
                    description = "Tampil otomatis saat layar menyala. PIN, pola, dan sidik jari tetap ditangani keamanan Android.",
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
                NavRow(Icons.Rounded.Lock, if (HoislyPinSecurity.isConfigured(context)) "Ganti PIN" else "Atur PIN", onClick = {
                    pinAction = "change"
                    oldPin = ""; newPin = ""; confirmPin = ""; pinError = ""
                    pinDialog = true
                })
                if (HoislyPinSecurity.isConfigured(context)) {
                    NavRow(Icons.Rounded.Refresh, "Reset / hapus PIN", onClick = {
                        pinAction = "reset"
                        oldPin = ""; newPin = ""; confirmPin = ""; pinError = ""
                        pinDialog = true
                    })
                }
            }
            SectionFooter("Ganti PIN memerlukan PIN lama. Reset akan menghapus PIN Hoisly setelah PIN lama diverifikasi. Ini bukan pengganti keamanan layar kunci Android.")
        }
        item { SectionHeader("Tampilan & mix and match") }
        item {
            SettingsCard {
                SliderRow(
                    title = "Kecerahan jam",
                    value = brightness,
                    valueText = if (brightness < 0.05f) "Transparan" else "${(brightness * 100).roundToInt()}%",
                    onValueChange = { brightness = it },
                    onValueChangeFinished = { LockScreenPreferences.update(context) { it.copy(clockBrightness = brightness) } },
                    valueRange = MIN_CLOCK_BRIGHTNESS..MAX_CLOCK_BRIGHTNESS,
                )
                SliderRow(
                    title = "Tinggi jam",
                    value = clockOffset,
                    valueText = if (clockOffset < 1f) "Paling atas" else "Turun ${clockOffset.roundToInt()} dp",
                    onValueChange = { clockOffset = it },
                    onValueChangeFinished = { LockScreenPreferences.update(context) { it.copy(clockOffsetY = clockOffset) } },
                    valueRange = MIN_CLOCK_OFFSET_Y..MAX_CLOCK_OFFSET_Y,
                )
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
                androidx.compose.material3.Text("Desain jam", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                SegmentedControl(
                    options = listOf("Preset", "Glass", "Minimal"),
                    selectedIndex = listOf("preset", "glass", "minimal").indexOf(prefs.clockStyle).coerceAtLeast(0),
                    onSelect = { index -> LockScreenPreferences.update(context) { it.copy(clockStyle = listOf("preset", "glass", "minimal")[index]) } },
                )
                androidx.compose.material3.Text("Font jam & tanggal", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                SegmentedControl(
                    options = listOf("Original", "SF", "Rothe", "HY"),
                    selectedIndex = listOf("original", "sf", "rothe", "hy").indexOf(prefs.clockFont).coerceAtLeast(0),
                    onSelect = { index -> LockScreenPreferences.update(context) { it.copy(clockFont = listOf("original", "sf", "rothe", "hy")[index]) } },
                )
                NavRow(Icons.Rounded.Refresh, "Atur ulang tampilan", onClick = { LockScreenPreferences.reset(context) })
            }
            SectionFooter("Tinggi jam hanya menurunkan posisi tanggal dan jam. Ukuran dan bentuk jam tetap sama. Naikkan nilainya jika Dynamic Island menutupi jam. Status terakhir: $status")
        }
    }

    if (pinDialog) {
        AlertDialog(
            onDismissRequest = { pinDialog = false },
            title = { Text(if (pinAction == "reset") "Reset PIN Hoisly" else if (hasPin) "Ganti PIN Hoisly" else "Atur PIN Hoisly") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hasPin) {
                        OutlinedTextField(
                            value = oldPin,
                            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) oldPin = it },
                            label = { Text("PIN lama") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                        )
                    }
                    if (pinAction == "change") {
                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                            label = { Text("PIN baru (4–6 digit)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = confirmPin,
                            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) confirmPin = it },
                            label = { Text("Ulangi PIN baru") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                        )
                    } else {
                        Text("PIN lama akan diverifikasi sebelum PIN dihapus.")
                    }
                    if (pinError.isNotBlank()) Text(pinError, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val validOld = !hasPin || HoislyPinSecurity.verify(context, oldPin)
                    when {
                        !validOld -> pinError = "PIN lama salah."
                        pinAction == "reset" -> {
                            HoislyPinSecurity.clear(context)
                            pinDialog = false
                        }
                        newPin.length !in 4..6 -> pinError = "PIN baru harus 4–6 digit."
                        newPin != confirmPin -> pinError = "Konfirmasi PIN tidak sama."
                        else -> {
                            HoislyPinSecurity.setPin(context, newPin)
                            pinDialog = false
                        }
                    }
                }) { Text(if (pinAction == "reset") "Hapus PIN" else "Simpan PIN") }
            },
            dismissButton = { TextButton(onClick = { pinDialog = false }) { Text("Batal") } },
        )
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
