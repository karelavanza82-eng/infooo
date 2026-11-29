package com.hoisly.launcher.lockscreen

import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.controlcenter.MediaItem
import com.hoisly.launcher.controlcenter.MediaRepo
import com.hoisly.launcher.controlcenter.NotifItem
import com.hoisly.launcher.controlcenter.NotifListener

private val GlassCard = Color(0xAA171B25)

@Composable
internal fun LockSwipePage(
    page: Int,
    media: List<MediaItem>,
    notifications: List<NotifItem>,
    prefs: LockScreenPreferences,
    onUpdate: ((LockScreenPreferences) -> LockScreenPreferences) -> Unit,
    onPickWallpaper: () -> Unit,
    onLiveWallpaper: () -> Unit,
    onReset: () -> Unit,
    context: Context,
) {
    when (page) {
        1 -> MusicPage(media, prefs.musicGlass, prefs.theme)
        2 -> NotificationsPage(notifications.take(prefs.notificationLimit), context, prefs.notificationGlass, prefs.theme)
        3 -> LockEditorPage(prefs, onUpdate, onPickWallpaper, onLiveWallpaper, onReset)
    }
}

@Composable
private fun PageFrame(title: String, subtitle: String, theme: String = "LIQUID_GLASS", content: @Composable ColumnScope.() -> Unit) {
    val pageTint = when (theme) { "DARK" -> Color(0xEE050505); "MINIMAL" -> Color(0xAA202020); else -> Color(0x99070A10) }
    Column(
        Modifier.fillMaxSize().background(pageTint).padding(horizontal = 22.dp, vertical = 38.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Color.White.copy(.68f), fontSize = 12.sp)
        Spacer(Modifier.height(22.dp))
        content()
    }
}

@Composable
private fun MusicPage(items: List<MediaItem>, glass: Boolean, theme: String) {
    val item = items.firstOrNull()
    PageFrame("Musik", "Kontrol pemutar dari Android MediaSession", theme) {
        if (item == null) {
            Spacer(Modifier.weight(1f))
            Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(.6f), modifier = Modifier.size(64.dp))
            Text("Belum ada musik yang diputar", color = Color.White, modifier = Modifier.padding(top = 12.dp))
            Spacer(Modifier.weight(1f))
        } else {
            Spacer(Modifier.weight(.5f))
            Box(Modifier.size(230.dp).background(if (glass) GlassCard else Color(0xFF252525), RoundedCornerShape(28.dp)), contentAlignment = Alignment.Center) {
                if (item.art != null) Image(item.art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(76.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text(item.title, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.artist, color = Color.White.copy(.72f), fontSize = 14.sp, maxLines = 1)
            var tick by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
            LaunchedEffect(item.key, item.position) { while (true) { tick = android.os.SystemClock.elapsedRealtime(); kotlinx.coroutines.delay(500) } }
            val progress = if (item.duration > 0) item.positionAt(tick).toFloat() / item.duration else 0f
            LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 22.dp), color = Color.White, trackColor = Color.White.copy(.22f))
            Text("${timeLabel(item.positionAt(tick))} / ${timeLabel(item.duration)}", color = Color.White.copy(.68f), fontSize = 11.sp, modifier = Modifier.align(Alignment.End).padding(top = 5.dp))
            Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { MediaRepo.command(item.token, MediaRepo.Cmd.PREV) }) { Icon(Icons.Rounded.SkipPrevious, "Sebelumnya", tint = Color.White, modifier = Modifier.size(34.dp)) }
                IconButton(onClick = { MediaRepo.command(item.token, if (item.playing) MediaRepo.Cmd.PAUSE else MediaRepo.Cmd.PLAY) }) { Icon(if (item.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Putar atau jeda", tint = Color.White, modifier = Modifier.size(48.dp)) }
                IconButton(onClick = { MediaRepo.command(item.token, MediaRepo.Cmd.NEXT) }) { Icon(Icons.Rounded.SkipNext, "Berikutnya", tint = Color.White, modifier = Modifier.size(34.dp)) }
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

private fun timeLabel(ms: Long): String = "%d:%02d".format(ms.coerceAtLeast(0) / 60000, (ms.coerceAtLeast(0) / 1000) % 60)

@Composable
private fun NotificationsPage(items: List<NotifItem>, context: Context, glass: Boolean, theme: String) {
    PageFrame("Notifikasi", "Maksimal enam kartu • notifikasi Android tetap utuh", theme) {
        if (items.isEmpty()) {
            Spacer(Modifier.weight(1f))
            Text("Tidak ada notifikasi", color = Color.White.copy(.7f))
            Spacer(Modifier.weight(1f))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                items(items, key = { it.key }) { n ->
                    Card(colors = CardDefaults.cardColors(containerColor = if (glass) GlassCard else Color(0xFF252525)), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(n.header, color = Color.White.copy(.62f), fontSize = 11.sp)
                            Text(n.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(n.text, color = Color.White.copy(.84f), fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { NotifListener.instance?.dismiss(n) }) { Text("Hapus", color = Color.White.copy(.7f)) }
                                TextButton(onClick = { runCatching { n.contentIntent?.send() } }) { Text("Buka", color = Color.White) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LockEditorPage(
    prefs: LockScreenPreferences,
    onUpdate: ((LockScreenPreferences) -> LockScreenPreferences) -> Unit,
    onPickWallpaper: () -> Unit,
    onLiveWallpaper: () -> Unit,
    onReset: () -> Unit,
) {
    PageFrame("Editor Lockscreen", "Perubahan tersimpan otomatis • pratinjau langsung", prefs.theme) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 26.dp)) {
            item {
                EditorCard("Jam & tanggal") {
                    EditorSwitch("Jam Liquid Glass", prefs.liquidClock) { v -> onUpdate { it.copy(liquidClock = v, clockStyle = if (v) "LIQUID" else "MINIMAL") } }
                    EditorSwitch("Tampilkan tanggal", prefs.showDate) { v -> onUpdate { it.copy(showDate = v) } }
                    Text("Ukuran jam · ${(prefs.clockScale * 100).toInt()}%", color = Color.White, fontSize = 12.sp)
                    Slider(prefs.clockScale, { v -> onUpdate { it.copy(clockScale = v) } }, valueRange = .7f..1.3f)
                    EditorSwitch("Format 24 jam", prefs.clock24Hour) { v -> onUpdate { it.copy(clock24Hour = v) } }
                    Text("Warna jam", color = Color.White, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0xFFFFFFFF, 0xFFB9E8FF, 0xFFFFD6A5, 0xFFFFB7D5).forEach { color ->
                            FilterChip(selected = prefs.clockColor == color, onClick = { onUpdate { it.copy(clockColor = color) } }, label = { Text("●", color = Color(color)) })
                        }
                    }
                }
            }
            item {
                EditorCard("Wallpaper") {
                    TextButton(onClick = onPickWallpaper) { Text("Pilih dari Galeri / Photo Picker") }
                    TextButton(onClick = onLiveWallpaper) { Text("Buka pilihan Live Wallpaper Android") }
                    Text("Redup · ${(prefs.dim * 100).toInt()}%", color = Color.White, fontSize = 12.sp)
                    Slider(prefs.dim, { v -> onUpdate { it.copy(dim = v) } }, valueRange = 0f..0.6f)
                    Text("Blur wallpaper · ${prefs.wallpaperBlur.toInt()} dp", color = Color.White, fontSize = 12.sp)
                    Slider(prefs.wallpaperBlur, { v -> onUpdate { it.copy(wallpaperBlur = v) } }, valueRange = 0f..24f)
                }
            }
            item {
                EditorCard("Notifikasi") {
                    EditorSwitch("Kartu Liquid Glass", prefs.notificationGlass) { v -> onUpdate { it.copy(notificationGlass = v) } }
                    Text("Jumlah kartu: ${prefs.notificationLimit} / 6", color = Color.White, fontSize = 12.sp)
                    Slider(prefs.notificationLimit.toFloat(), { v -> onUpdate { it.copy(notificationLimit = v.toInt().coerceIn(1, 6)) } }, valueRange = 1f..6f, steps = 4)
                }
            }
            item {
                EditorCard("Musik & tema") {
                    EditorSwitch("Player bergaya kaca", prefs.musicGlass) { v -> onUpdate { it.copy(musicGlass = v) } }
                    Text("Tema", color = Color.White, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("LIQUID_GLASS" to "Glass", "DARK" to "Dark", "MINIMAL" to "Minimal").forEach { (key, label) ->
                            FilterChip(selected = prefs.theme == key, onClick = { onUpdate { it.copy(theme = key) } }, label = { Text(label) })
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onReset, modifier = Modifier.weight(1f)) { Text("Reset") }
                    Button(onClick = { onUpdate { it.copy() } }, modifier = Modifier.weight(1f)) { Text("Apply") }
                }
                Text("Catatan: pengaturan ini diterapkan langsung. Blur real-time, video wallpaper, dan pemindahan posisi elemen membutuhkan dukungan rendering tambahan/perangkat.", color = Color.White.copy(.58f), fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun EditorCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = GlassCard), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(bottom = 8.dp))
            content()
        }
    }
}

@Composable
private fun EditorSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.White, fontSize = 13.sp)
        Switch(checked, onChange)
    }
}
