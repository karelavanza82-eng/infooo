package com.hoisly.launcher.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akira.island.core.IslandBus
import com.akira.island.update.DownloadState
import com.akira.island.update.UpdateChecker
import com.akira.island.update.UpdateState
import kotlinx.coroutines.launch

/**
 * Row "Cek pembaruan" for the main settings card, placed under the version row.
 * Uses the same [UpdateChecker] (GitHub releases of this repo) as the Dynamic Island settings,
 * so it updates the whole Hiosly APK.
 */
@Composable
fun CheckUpdateTile(modifier: Modifier = Modifier, index: Int = 0) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by UpdateChecker.state.collectAsState()
    val download by UpdateChecker.download.collectAsState()
    val lang = LocalConfiguration.current.locales[0].language
    val indo = lang == "in" || lang == "id"
    fun t(id: String, en: String) = if (indo) id else en

    var showDialog by remember { mutableStateOf(false) }
    var userChecked by remember { mutableStateOf(false) }

    // After a manual check that found a newer release, open the dialog right away.
    LaunchedEffect(state) {
        if (userChecked && state is UpdateState.Available) showDialog = true
    }

    val value: String? = when (val s = state) {
        UpdateState.Idle -> null
        UpdateState.Checking -> t("Memeriksa…", "Checking…")
        UpdateState.UpToDate -> t("Sudah terbaru", "Up to date")
        is UpdateState.Available -> t("v${s.release.version} tersedia", "v${s.release.version} available")
        is UpdateState.Error -> t("Gagal", "Failed")
    }

    val cardShape = RoundedCornerShape(22.dp)
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth()
                .glass(cardShape, tint = Color.Black.copy(alpha = 0.19f), profile = GlassProfile.Tile)
                .clip(cardShape)
                .border(0.8.dp, Color.White.copy(alpha = 0.12f), cardShape)
                .clickable {
                    val current = state
                    if (current is UpdateState.Available) {
                        showDialog = true
                    } else if (current !is UpdateState.Checking) {
                        userChecked = true
                        scope.launch { UpdateChecker.check(context.applicationContext, force = true) }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF80B8FF).copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = Color(0xFFB9D5F5), modifier = Modifier.size(25.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(t("Cek pembaruan", "Check updates"), color = Color.White, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                Text(value ?: t("Ketuk untuk cek", "Tap to check"), color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = 0.58f), modifier = Modifier.size(22.dp))
        }

    val release = (state as? UpdateState.Available)?.release
    if (showDialog && release != null) {
        val d = download
        val ready = UpdateChecker.readyFile(release, d)
        val running = d as? DownloadState.Running
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = Color(0xFF1C1C1E).copy(alpha = 0.94f),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(32.dp),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.75f),
            title = { Text(t("Versi ${release.version} tersedia", "Version ${release.version} is available"), fontSize = 24.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    val size = if (release.sizeBytes > 0) " · %.1f MB".format(release.sizeBytes / 1_048_576.0) else ""
                    Text(
                        t("Terpasang: ${UpdateChecker.currentVersion(context)}$size", "Installed: ${UpdateChecker.currentVersion(context)}$size"),
                        fontSize = 17.sp,
                    )
                    if (running != null) {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(progress = { running.progress }, modifier = Modifier.fillMaxWidth().height(8.dp))
                        Text(
                            t("Mengunduh… ${(running.progress * 100).toInt()}%", "Downloading… ${(running.progress * 100).toInt()}%"),
                            fontSize = 15.5.sp,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    if (d is DownloadState.Failed) {
                        Text(
                            t("Gagal mengunduh. Periksa internet lalu coba lagi.", "Download failed. Check your internet and try again."),
                            color = Color(0xFFFF8A80),
                            fontSize = 15.5.sp,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                    if (ready != null) {
                        Text(
                            t(
                                "Jika layar pemasangan tidak muncul, izinkan Hiosly memasang aplikasi lalu ketuk Pasang lagi.",
                                "If the installer doesn't open, allow Hiosly to install apps and tap Install again.",
                            ),
                            fontSize = 15.5.sp,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                }
            },
            confirmButton = {
                when {
                    running != null -> TextButton(onClick = {}, enabled = false) { Text(t("Mengunduh…", "Downloading…"), fontSize = 17.sp) }
                    ready != null -> TextButton(onClick = { UpdateChecker.install(context, ready, release) }) { Text(t("Pasang", "Install"), fontSize = 17.sp) }
                    else -> TextButton(onClick = {
                        IslandBus.scope.launch { UpdateChecker.downloadAndInstall(context.applicationContext, release) }
                    }) { Text(t("Perbarui", "Update"), fontSize = 17.sp) }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text(t("Nanti", "Later"), fontSize = 17.sp) }
            },
        )
    }
    }
}
