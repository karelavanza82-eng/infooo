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
import com.hoisly.launcher.lockscreen.HoislyLockScreenActivity
import com.hoisly.launcher.lockscreen.LockScreenPreferences
import com.hoisly.launcher.lockscreen.MAX_CLOCK_BRIGHTNESS
import com.hoisly.launcher.lockscreen.MIN_CLOCK_BRIGHTNESS
import kotlin.math.roundToInt

/**
 * Lock Screen settings. The look is fixed (iOS Glass); only the wallpaper and the clock
 * brightness can be changed — here, or by long-pressing the lock screen.
 */
@Composable
fun LockScreenSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    LockScreenPreferences.init(context)
    val prefs by LockScreenPreferences.state.collectAsState()
    val status by LockScreenPreferences.lastLaunch.collectAsState()
    var brightness by remember { mutableFloatStateOf(prefs.clockBrightness) }
    var pinDialog by remember { mutableStateOf(false) }
    var pinFirst by remember { mutableStateOf("") }
    var pinConfirm by remember { mutableStateOf("") }
    var pinStage by remember { mutableStateOf(0) }
    var pinError by remember { mutableStateOf("") }
    LaunchedEffect(prefs.clockBrightness) { brightness = prefs.clockBrightness }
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
        item { SectionHeader("Tampilan") }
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
                NavRow(Icons.Rounded.Image, "Ganti wallpaper", onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) })
                if (prefs.wallpaperUri.isNotBlank()) {
                    NavRow(Icons.Rounded.Wallpaper, "Pakai wallpaper sistem", onClick = { LockScreenPreferences.update(context) { it.copy(wallpaperUri = "") } })
                }
                NavRow(Icons.Rounded.Lock, if (prefs.pinHash.isBlank()) "Buat PIN Hoisly" else "Ubah / matikan PIN Hoisly", onClick = { pinDialog = true; pinFirst = "" ; pinConfirm = "" ; pinStage = 0; pinError = "" })
                NavRow(Icons.Rounded.Lock, "Pratinjau Lock Screen", onClick = { launchLockScreenPreview(context, edit = false) })
                NavRow(Icons.Rounded.Refresh, "Atur ulang tampilan", onClick = { LockScreenPreferences.reset(context) })
            }
            SectionFooter("Status terakhir: $status")
            if (pinDialog) {
                AlertDialog(
                    onDismissRequest = { pinDialog = false },
                    title = { Text(if (prefs.pinHash.isBlank()) "Buat PIN Hoisly" else "PIN Hoisly") },
                    text = {
                        androidx.compose.foundation.layout.Column {
                            if (prefs.pinHash.isNotBlank() && pinStage == 0) Text("PIN internal Hoisly hanya mengunci tampilan aplikasi; bukan pengganti keamanan Android.")
                            OutlinedTextField(value = if (pinStage == 1) pinConfirm else pinFirst, onValueChange = { v -> if (v.length <= 6 && v.all(Char::isDigit)) { if (pinStage == 1) pinConfirm = v else pinFirst = v } }, label = { Text(if (pinStage == 1) "Konfirmasi PIN" else "PIN 4–6 angka") })
                            if (pinError.isNotBlank()) Text(pinError)
                        }
                    },
                    confirmButton = { TextButton(onClick = {
                        if (prefs.pinHash.isNotBlank() && pinStage == 0) {
                            LockScreenPreferences.update(context) { it.copy(pinHash = "") }; pinDialog = false
                        } else if (pinStage == 0) {
                            if (pinFirst.length in 4..6) { pinStage = 1; pinError = "" } else pinError = "PIN harus 4–6 angka"
                        } else if (pinConfirm == pinFirst) {
                            LockScreenPreferences.update(context) { it.copy(pinHash = LockScreenPreferences.hashPin(pinFirst)) }; pinDialog = false
                        } else pinError = "PIN tidak cocok, ulangi."
                    }) { Text(if (prefs.pinHash.isNotBlank() && pinStage == 0) "Matikan PIN" else if (pinStage == 0) "Lanjut" else "Simpan PIN") } },
                    dismissButton = { TextButton(onClick = { pinDialog = false }) { Text("Batal") } },
                )
            }
        }
    }
}

private fun launchLockScreenPreview(context: Context, edit: Boolean) {
    context.startActivity(
        Intent(context, HoislyLockScreenActivity::class.java)
            .putExtra(HoislyLockScreenActivity.EXTRA_EDIT, edit)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    )
}
