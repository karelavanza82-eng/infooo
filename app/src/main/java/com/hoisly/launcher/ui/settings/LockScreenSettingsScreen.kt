package com.hoisly.launcher.ui.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
    LaunchedEffect(prefs.clockBrightness) { brightness = prefs.clockBrightness }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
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
                NavRow(Icons.Rounded.Image, "Ganti wallpaper", onClick = { picker.launch(arrayOf("image/*")) })
                if (prefs.wallpaperUri.isNotBlank()) {
                    NavRow(Icons.Rounded.Wallpaper, "Pakai wallpaper sistem", onClick = { LockScreenPreferences.update(context) { it.copy(wallpaperUri = "") } })
                }
                NavRow(Icons.Rounded.Lock, "Pratinjau Lock Screen", onClick = { open(context, edit = false) })
                NavRow(Icons.Rounded.Refresh, "Atur ulang tampilan", onClick = { LockScreenPreferences.reset(context) })
            }
            SectionFooter("Status terakhir: $status")
        }
    }
}

private fun open(context: Context, edit: Boolean) {
    context.startActivity(
        Intent(context, HoislyLockScreenActivity::class.java)
            .putExtra(HoislyLockScreenActivity.EXTRA_EDIT, edit)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    )
}
