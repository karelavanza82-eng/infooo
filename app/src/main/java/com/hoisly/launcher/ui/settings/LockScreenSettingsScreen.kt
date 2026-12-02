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
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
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
import com.hoisly.launcher.lockscreen.LockPreset
import com.hoisly.launcher.lockscreen.rememberLockWallpaper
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
    val lockWallpaper by rememberLockWallpaper(prefs.wallpaperUri)
    var brightness by remember { mutableFloatStateOf(prefs.clockBrightness) }
    var clockOffset by remember { mutableFloatStateOf(prefs.clockOffsetY) }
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
        item { SectionHeader("Preset dengan pratinjau") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LockPreset.values().forEach { preset ->
                    val selected = prefs.preset == preset.id
                    Surface(
                        onClick = { LockScreenPreferences.update(context) { it.copy(preset = preset.id) } },
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(if (selected) 1.5.dp else 0.5.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            // A compact visual preview rather than a text-only preset list.
                            Box(Modifier.fillMaxWidth().height(82.dp).background(Color(0xFF151820), RoundedCornerShape(12.dp))) {
                                lockWallpaper?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .30f)))
                                when (preset) {
                                    LockPreset.IOS_GLASS -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                                        androidx.compose.material3.Text("12:48", color = Color.White, fontSize = 31.sp, fontWeight = FontWeight.Light)
                                        androidx.compose.material3.Text("Senin, 2 Des", color = Color.White.copy(alpha = .85f), fontSize = 10.sp)
                                        Surface(Modifier.padding(top = 5.dp).fillMaxWidth(.48f).height(10.dp), color = Color.White.copy(alpha = .22f), shape = RoundedCornerShape(5.dp)) {}
                                    }
                                    LockPreset.COLOROS_V1 -> Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            androidx.compose.material3.Text("12", color = Color(0xFFC9D2FF), fontSize = 27.sp, fontWeight = FontWeight.Light)
                                            androidx.compose.material3.Text("48", color = Color(0xFFD2473B), fontSize = 27.sp, fontWeight = FontWeight.Light)
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            androidx.compose.material3.Text("自由", color = Color(0xFFC9D2FF), fontSize = 19.sp)
                                            androidx.compose.material3.Text("生活", color = Color(0xFFFF6A55), fontSize = 19.sp)
                                        }
                                    }
                                    LockPreset.COLOROS_V2 -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                                        androidx.compose.material3.Text("12:48", color = Color(0xFFFFD98A), fontSize = 31.sp, fontWeight = FontWeight.Light)
                                        androidx.compose.material3.Text("LIVE YOUR MOMENT", color = Color.White.copy(alpha = .8f), fontSize = 8.sp)
                                    }
                                    LockPreset.COLOROS_V3 -> Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        androidx.compose.material3.Text("12", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light)
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            repeat(3) { Surface(Modifier.width(43.dp).height(15.dp), color = Color.White.copy(alpha = .22f), shape = RoundedCornerShape(5.dp)) {} }
                                        }
                                    }
                                }
                            }
                            androidx.compose.material3.Text(preset.label, modifier = Modifier.padding(top = 8.dp), fontWeight = FontWeight.SemiBold)
                            androidx.compose.material3.Text(preset.hint, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (selected) androidx.compose.material3.Text("Sedang digunakan", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
                        }
                    }
                }
            }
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
}

private fun launchLockScreenPreview(context: Context, edit: Boolean) {
    context.startActivity(
        Intent(context, LockScreenActivity::class.java)
            .putExtra(LockScreenActivity.EXTRA_EDIT, edit)
            .putExtra(LockScreenActivity.EXTRA_PREVIEW, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS),
    )
}
