package com.hoisly.launcher.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.lockscreen.HoislyLockScreenActivity
import com.hoisly.launcher.lockscreen.LockScreenPreferences

/** Pengaturan Lock Screen Hiosly. Keamanan (PIN, pola, sidik jari) tidak diubah. */
@Composable
fun LockScreenSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    LockScreenPreferences.init(context)
    val prefs by LockScreenPreferences.state.collectAsState()
    val set: ((LockScreenPreferences) -> LockScreenPreferences) -> Unit = { LockScreenPreferences.update(context, it) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            set { it.copy(wallpaperUri = uri.toString()) }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Kembali") }
        Text("Lock Screen Hiosly", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Tampilan lockscreen dengan jam liquid glass. Status bar sistem disembunyikan dan diganti status bar Hiosly. " +
                "PIN, pola, dan sidik jari tetap ditangani Android; geser ke atas hanya meminta Android membuka kunci.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        SwitchRow("Aktifkan Lock Screen Hiosly", prefs.enabled) { v -> set { it.copy(enabled = v) } }
        SwitchRow("Tanggal dan acara", prefs.showDate) { v -> set { it.copy(showDate = v) } }
        SwitchRow("Jam liquid glass", prefs.liquidClock) { v -> set { it.copy(liquidClock = v) } }
        SwitchRow("Widget baterai dan musik", prefs.showWidgets) { v -> set { it.copy(showWidgets = v) } }
        SwitchRow("Tombol senter dan kamera", prefs.showShortcuts) { v -> set { it.copy(showShortcuts = v) } }
        Spacer(Modifier.height(8.dp))
        Text("Ukuran jam", style = MaterialTheme.typography.titleSmall)
        Slider(value = prefs.clockScale, onValueChange = { v -> set { it.copy(clockScale = v) } }, valueRange = 0.7f..1.3f)
        Text("Redup wallpaper", style = MaterialTheme.typography.titleSmall)
        Slider(value = prefs.dim, onValueChange = { v -> set { it.copy(dim = v) } }, valueRange = 0f..0.6f)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { picker.launch(arrayOf("image/*")) }, modifier = Modifier.weight(1f)) { Text("Pilih wallpaper") }
            OutlinedButton(onClick = { set { it.copy(wallpaperUri = "") } }, modifier = Modifier.weight(1f)) { Text("Wallpaper bawaan") }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            context.startActivity(Intent(context, HoislyLockScreenActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Lock, contentDescription = null)
            Text("  Pratinjau Lock Screen")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { LockScreenPreferences.reset(context) }, modifier = Modifier.fillMaxWidth()) { Text("Atur ulang") }
        Spacer(Modifier.height(10.dp))
        Text(
            "Catatan: lockscreen tampil otomatis saat layar menyala jika layanan aksesibilitas Hiosly aktif dan Android mengizinkan. " +
                "Android tidak mengizinkan launcher mengganti Keyguard sistem sepenuhnya.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
