package com.hoisly.launcher.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.graphics.BitmapFactory

/** Home setup manager is a native Settings sub-page; it never launches the Home activity. */
@Composable
fun HomeSetupsScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val setups by vm.homeSetups.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    val message by vm.homeSetupMessage.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshHomeSetups() }
    SettingsPage("Preset Hoisly", onBack) {
        item {
            SettingsCard {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Simpan preset lengkap", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Simpan semuanya sekaligus: halaman, folder, widget, foto widget, dock, grid, icon pack, ikon kustom, dan pengaturan tampilan. Sekali tap, semua kembali seperti saat disimpan.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, modifier = Modifier.fillMaxWidth(), label = { Text("Nama preset") }, singleLine = true)
                    Button(onClick = { vm.saveHomeSetup(name); name = "" }, enabled = name.isNotBlank() && vm.layout.value != null, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Save, null); Spacer(Modifier.width(8.dp)); Text("Simpan preset ini")
                    }
                }
            }
        }
        message?.let { status -> item { Text(status, modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.primary) } }
        item { Text("PRESET TERSIMPAN", modifier = Modifier.padding(top = 18.dp, bottom = 8.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (setups.isEmpty()) item { Text("Belum ada preset tersimpan.", modifier = Modifier.padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(setups, key = { it.id }) { setup ->
            SettingsCard {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val bitmap = remember(setup.previewPath) { setup.previewPath?.let { runCatching { BitmapFactory.decodeFile(it)?.asImageBitmap() }.getOrNull() } }
                    if (bitmap != null) Image(bitmap, null, Modifier.fillMaxWidth().height(420.dp).clip(RoundedCornerShape(22.dp)), contentScale = ContentScale.Crop)
                    else Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) { Text("Preview belum tersedia untuk setup lama", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Text(setup.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("${setup.layout.pages.size} halaman • ${setup.layout.dock.size} ikon dock • Grid ${setup.layout.grid.columns}×${setup.layout.grid.rows}\n${if (setup.isFull) "Preset lengkap" else "Setup lama (layout saja)"}\nDisimpan ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(setup.savedAt))}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = { vm.applyHomeSetup(setup.id) }, modifier = Modifier.weight(1f)) { Text(if (setup.isFull) "Terapkan preset" else "Terapkan (layout saja)") }
                        IconButton(onClick = { vm.deleteHomeSetup(setup.id) }) { Icon(Icons.Rounded.Delete, "Hapus setup") }
                    }
                }
            }
        }
    }
}
