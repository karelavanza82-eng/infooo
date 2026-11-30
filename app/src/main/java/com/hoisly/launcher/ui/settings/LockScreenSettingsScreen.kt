package com.hoisly.launcher.ui.settings

import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.hoisly.launcher.lockscreen.HoislyLockScreenActivity
import com.hoisly.launcher.lockscreen.LockScreenPreferences

/**
 * Lock Screen settings. Everything visual (date, clock font and colour, glass clock, shortcuts,
 * wallpaper) is edited on the lock screen itself: long-press it, or use "Edit lock screen" here.
 */
@Composable
fun LockScreenSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    LockScreenPreferences.init(context)
    val prefs by LockScreenPreferences.state.collectAsState()
    val status by LockScreenPreferences.lastLaunch.collectAsState()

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
            SectionFooter("Geser ke atas atau ketuk cincin untuk membuka. Tahan lama di lock screen untuk mengedit tanggal, jam, dan tombol bawah.")
        }
        item { SectionHeader("Tampilan") }
        item {
            SettingsCard {
                NavRow(Icons.Rounded.Edit, "Edit Lock Screen", onClick = { open(context, edit = true) })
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
