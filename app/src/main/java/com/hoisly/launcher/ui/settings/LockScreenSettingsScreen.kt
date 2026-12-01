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
import com.hoisly.launcher.lockscreen.MAX_CLOCK_OFFSET_Y
import com.hoisly.launcher.lockscreen.MIN_CLOCK_OFFSET_Y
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
    var clockOffset by remember { mutableFloatStateOf(prefs.clockOffsetY) }
    var wallpaperBlur by remember { mutableFloatStateOf(prefs.wallpaperBlurPercent) }
    // One Shizuku grant for all of Hoisly: if Hide Status Bar already got it, nothing more to approve here.
    var shizukuReady by remember { mutableStateOf(com.hoisly.launcher.statusbar.CleanBarController.hasPermission()) }
    LaunchedEffect(Unit) {
        while (true) {
            shizukuReady = com.hoisly.launcher.statusbar.CleanBarController.hasPermission()
            kotlinx.coroutines.delay(1_000L)
        }
    }
    LaunchedEffect(prefs.clockBrightness) { brightness = prefs.clockBrightness }
    LaunchedEffect(prefs.clockOffsetY) { clockOffset = prefs.clockOffsetY }
    LaunchedEffect(prefs.wallpaperBlurPercent) { wallpaperBlur = prefs.wallpaperBlurPercent }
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
                SwitchRow(
                    title = "Mode ketat (Shizuku)",
                    description = if (shizukuReady) "Aktif: Home, Recents, dan Back dikunci, dan lock screen Hoisly selalu dikembalikan ke depan. Satu-satunya jalan keluar adalah langkah buka kunci Android."
                    else "Butuh izin Shizuku untuk Hoisly (sama dengan Hide Status Bar, cukup sekali). Jika dimatikan, lock screen hanya overlay biasa dan Recents tetap bisa dibuka.",
                    checked = prefs.shizukuLock,
                    onCheckedChange = { v ->
                        LockScreenPreferences.update(context) { it.copy(shizukuLock = v) }
                        if (v && !shizukuReady) com.hoisly.launcher.statusbar.CleanBarController.requestPermission()
                    },
                )
            }
            SectionFooter("Tidak ada PIN tambahan di Hoisly. Keamanan tetap dari kunci Android. Jika terkunci karena error, jalankan: adb shell cmd statusbar send-disable-flag none")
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
                SliderRow(
                    title = "Tinggi jam",
                    value = clockOffset,
                    valueText = if (clockOffset < 1f) "Paling atas" else "Turun ${clockOffset.roundToInt()} dp",
                    onValueChange = { clockOffset = it },
                    onValueChangeFinished = { LockScreenPreferences.update(context) { it.copy(clockOffsetY = clockOffset) } },
                    valueRange = MIN_CLOCK_OFFSET_Y..MAX_CLOCK_OFFSET_Y,
                )
                NavRow(Icons.Rounded.Image, "Ganti wallpaper", onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) })
                SwitchRow(
                    title = "Moving wallpaper",
                    description = "Gerakan wallpaper pelan di lock screen",
                    checked = prefs.wallpaperMoving,
                    onCheckedChange = { v -> LockScreenPreferences.update(context) { it.copy(wallpaperMoving = v) } },
                )
                SliderRow(
                    title = "Blur wallpaper",
                    value = wallpaperBlur,
                    valueText = "${wallpaperBlur.toInt()}%",
                    onValueChange = { wallpaperBlur = it },
                    onValueChangeFinished = { LockScreenPreferences.update(context) { it.copy(wallpaperBlurPercent = wallpaperBlur) } },
                    valueRange = 0f..100f,
                )
                if (prefs.wallpaperUri.isNotBlank()) {
                    NavRow(Icons.Rounded.Wallpaper, "Pakai wallpaper sistem", onClick = { LockScreenPreferences.update(context) { it.copy(wallpaperUri = "") } })
                }
                NavRow(Icons.Rounded.Lock, "Pratinjau Lock Screen", onClick = { launchLockScreenPreview(context, edit = false) })
                NavRow(Icons.Rounded.Refresh, "Atur ulang tampilan", onClick = { LockScreenPreferences.reset(context) })
            }
            SectionFooter("Tinggi jam hanya menurunkan posisi tanggal dan jam. Ukuran dan bentuk jam tetap sama. Naikkan nilainya jika Dynamic Island menutupi jam. Status terakhir: $status")
        }
    }
}

private fun launchLockScreenPreview(context: Context, edit: Boolean) {
    context.startActivity(
        Intent(context, HoislyLockScreenActivity::class.java)
            .putExtra(HoislyLockScreenActivity.EXTRA_EDIT, edit)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS),
    )
}
