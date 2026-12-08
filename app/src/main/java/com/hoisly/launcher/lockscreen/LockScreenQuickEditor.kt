package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** A new, independent lock-screen editor. It deliberately does not call or reuse the legacy studio. */
@Composable
internal fun LockScreenQuickEditor(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val prefs by LockScreenPreferences.state.collectAsState()
    var section by remember { mutableStateOf("home") }
    var width by remember(prefs.clockWidthFraction) { mutableFloatStateOf(prefs.clockWidthFraction) }
    var height by remember(prefs.clockHeightFraction) { mutableFloatStateOf(prefs.clockHeightFraction) }
    var vertical by remember(prefs.clockVertical) { mutableStateOf(prefs.clockVertical) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color(0xFF111216)).padding(horizontal = 18.dp, vertical = 28.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (section == "home") "Customize Lock Screen" else "${section.replaceFirstChar { it.uppercase() }}", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("Done", color = Color(0xFF9CCBFF), modifier = Modifier.clickable { onDismiss() }.padding(8.dp))
            }
            Spacer(Modifier.height(24.dp))
            if (section == "home") {
                Text("Pilih bagian yang ingin diedit", color = Color.LightGray, fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))
                listOf("Camera shortcut", "Flashlight shortcut", "Clock", "Widgets", "Date & day", "Themes").forEach { name ->
                    EditorTile(name, if (name == "Clock") "Atur format, susunan, dan ukuran jam" else "Pengaturan terpisah") { section = name }
                    Spacer(Modifier.height(10.dp))
                }
            } else if (section == "Clock") {
                // Clock is the only editable component in this first pass; all other tiles remain independent.
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxWidth(width).height((height * 420f).dp).border(2.dp, Color.White.copy(.8f), RoundedCornerShape(24.dp)).padding(14.dp), contentAlignment = Alignment.Center) {
                        Text(if (vertical) "10\n10" else "10:10", color = Color.White, fontSize = 54.sp, lineHeight = 58.sp, fontWeight = FontWeight.Light)
                        Box(Modifier.align(Alignment.BottomEnd).size(30.dp).border(4.dp, Color.White, RoundedCornerShape(topStart = 16.dp, bottomEnd = 12.dp)))
                    }
                }
                Text("Lebar jam", color = Color.White)
                Slider(value = width, onValueChange = { width = it }, valueRange = .45f..1f)
                Text("Panjang / tinggi jam", color = Color.White)
                Slider(value = height, onValueChange = { height = it }, valueRange = .18f.. .55f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Susunan vertikal (10 di atas 10)", color = Color.White, modifier = Modifier.weight(1f))
                    Switch(checked = vertical, onCheckedChange = { vertical = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Format 24 jam", color = Color.White, modifier = Modifier.weight(1f))
                    Switch(checked = true, onCheckedChange = { })
                }
                Button(onClick = {
                    LockScreenPreferences.update(context) { it.copy(clockWidthFraction = width, clockHeightFraction = height, is24Hour = true, clockVertical = vertical) }
                    section = "home"
                }, modifier = Modifier.fillMaxWidth()) { Text("Simpan pengaturan jam") }
            } else {
                Text("Bagian ini berdiri sendiri. Editor jam tidak mengubah pengaturan ini.", color = Color.LightGray)
                Spacer(Modifier.height(20.dp))
                Button(onClick = { section = "home" }) { Text("Kembali") }
            }
        }
    }
}

@Composable
private fun EditorTile(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().border(1.dp, Color.White.copy(.35f), RoundedCornerShape(18.dp)).background(Color.White.copy(.06f), RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(18.dp)) {
        Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = Color.LightGray, fontSize = 12.sp)
    }
}
