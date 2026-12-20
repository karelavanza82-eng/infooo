package com.hoisly.launcher.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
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
fun LockScreenSettingsScreen(onBack: () -> Unit, onOpenSmith: () -> Unit = {}, onOpenStudio: () -> Unit = {}) {
    val context = LocalContext.current
    LockScreenPreferences.init(context)
    val prefs by LockScreenPreferences.state.collectAsState()
    val status by LockScreenPreferences.lastLaunch.collectAsState()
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
    // The Lock Screen's own wallpaper: separate from Home / System.
    remember { com.hoisly.launcher.lockscreen.LockScreenOwnWallpaper.init(context) }
    val ownVersion by com.hoisly.launcher.lockscreen.LockScreenOwnWallpaper.version.collectAsState()
    var ownBusy by remember { mutableStateOf(false) }
    var ownMessage by remember { mutableStateOf("") }
    val ownScope = androidx.compose.runtime.rememberCoroutineScope()
    val pickOwnWallpaper = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) ownScope.launch {
            ownBusy = true
            val ok = com.hoisly.launcher.lockscreen.LockScreenOwnWallpaper.save(context, uri)
            ownMessage = if (ok != null) "Wallpaper lockscreen terpasang." else "Gagal membaca gambar itu."
            ownBusy = false
        }
    }
    // The PIN is created / changed on the lock screen itself; when the user comes back, read the result again.
    var pinTick by remember { mutableStateOf(0) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) pinTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var pinEnabled by remember(pinTick) { mutableStateOf(HoislyPinSecurity.isEnabled(context)) }
    val hasPin = remember(pinTick) { HoislyPinSecurity.isConfigured(context) }
    SettingsPage(title = "Lock Screen", onBack = onBack) {
        // v139: menu diringkas jadi 4 kelompok: Utama, Tampilan, Wallpaper, Keamanan.
        item {
            SectionHeader("Utama")
            SettingsCard {
                SwitchRow(
                    title = "Lock Screen Hoisly",
                    description = "Tampil saat layar menyala. Geser ke atas untuk membuka.",
                    checked = prefs.enabled,
                    onCheckedChange = { v -> LockScreenPreferences.update(context) { it.copy(enabled = v) } },
                )
                SwitchRow(
                    title = "AOD",
                    description = "Ketuk 2 kali untuk masuk/keluar. Hanya hari, tanggal, dan jam, latar hitam.",
                    checked = prefs.aodEnabled,
                    onCheckedChange = { enabled ->
                        LockScreenPreferences.update(context) { it.copy(aodEnabled = enabled) }
                    },
                )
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
            SectionFooter("Status terakhir: $status\n\nKalau tidak muncul saat layar menyala, aktifkan izin di atas dan layanan Aksesibilitas Hoisly.")
        }
        item {
            SectionHeader("Tampilan")
            SettingsCard {
                NavRow(Icons.Rounded.Image, "Studio Lockscreen (preview langsung)", onClick = onOpenStudio)
                NavRow(Icons.Rounded.Widgets, "Smith: widget, tanggal & riasan jam", onClick = onOpenSmith)
            }
            SectionFooter("Bikin widget, tanggal, dan riasan jam (kalung, kuping kucing, stiker) dari nol.")
        }
        item {
            SectionHeader("Wallpaper")
            SettingsCard {
                NavRow(
                    Icons.Rounded.Image,
                    "Wallpaper khusus Lock Screen",
                    value = if (ownBusy) "Memproses…" else if (ownVersion > 0L) "Terpasang" else "Ikut sistem",
                    onClick = { if (!ownBusy) pickOwnWallpaper.launch("image/*") },
                )
                if (ownVersion > 0L) NavRow(
                    Icons.Rounded.Image,
                    "Hapus wallpaper khusus",
                    onClick = { com.hoisly.launcher.lockscreen.LockScreenOwnWallpaper.remove(context); ownMessage = "Lockscreen kembali ikut wallpaper sistem." },
                )
                NavRow(
                    Icons.Rounded.Image,
                    "Pasang wallpaper ke Home + Lock Screen",
                    value = if (installBusy) "Memproses…" else null,
                    onClick = { if (!installBusy) pickWallpaper.launch("image/*") },
                )
            }
            SectionFooter(
                "Wallpaper khusus hanya untuk Lock Screen. \"Pasang wallpaper\" memasang gambar yang sama ke Home dan Lock Screen." +
                    (if (ownMessage.isNotEmpty()) "\n\n$ownMessage" else "") +
                    (if (installMessage.isNotEmpty()) "\n\n$installMessage" else ""),
            )
        }
        item {
            SectionHeader("Keamanan")
            SettingsCard {
                SwitchRow(
                    title = "PIN Hoisly saat unlock",
                    checked = pinEnabled,
                    onCheckedChange = { enabled ->
                        pinEnabled = enabled
                        HoislyPinSecurity.setEnabled(context, enabled)
                    },
                    description = "OFF melewati PIN. PIN tetap tersimpan.",
                )
                NavRow(Icons.Rounded.Lock, if (hasPin) "Ganti PIN" else "Atur PIN", onClick = {
                    context.startActivity(
                        Intent(context, LockScreenActivity::class.java)
                            .putExtra(LockScreenActivity.EXTRA_PIN_SETUP, if (hasPin) "Change" else "Create")
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                })
                if (hasPin) {
                    NavRow(Icons.Rounded.Refresh, "Reset / hapus PIN", onClick = {
                        context.startActivity(
                            Intent(context, LockScreenActivity::class.java)
                                .putExtra(LockScreenActivity.EXTRA_PIN_SETUP, "Reset")
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    })
                }
            }
            SectionFooter("Ganti dan reset PIN meminta PIN lama. Ini hanya PIN internal Hoisly, bukan keamanan layar kunci Android.")
        }
    }
}
