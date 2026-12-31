package com.hoisly.launcher.ui.settings

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.hoisly.launcher.R
import com.hoisly.launcher.data.BackupCodec
import com.hoisly.launcher.data.ThemePackage
import com.hoisly.launcher.settings.LauncherSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val LAYOUT_FILE = "layout.json"

/** Backup and Restore: one JSON file, chosen by the user through Android's file picker. */
@Composable
fun BackupSettingsScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }
    var pendingTheme by remember { mutableStateOf<Uri?>(null) }
    // Judul pekerjaan tema yang sedang jalan (null = tidak ada) dan persennya.
    var themeJob by remember { mutableStateOf<String?>(null) }
    var themePercent by remember { mutableStateOf(0) }

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { writeBackup(context, vm.settings, uri) }
            toast(context, if (ok) R.string.backup_done else R.string.backup_failed)
        }
    }
    val createTheme = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) scope.launch {
            themePercent = 0
            themeJob = "Membuat tema"
            val ok = withContext(Dispatchers.IO) { ThemePackage.export(context, uri) { themePercent = it } }
            themeJob = null
            val message = listOfNotNull(if (ok) "Tema tersimpan" else "Gagal membuat tema", ThemePackage.lastIconReport).joinToString(". ")
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }
    val openTheme = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingTheme = uri }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingRestore = uri }

    SettingsPage(stringResource(R.string.backup_title), onBack) {
        item {
            SettingsCard {
                NavRow(Icons.Rounded.Backup, stringResource(R.string.backup_export), onClick = { create.launch("hoisly-backup.json") }, tileColor = SettingsStyle.Tile.Green)
                NavRow(Icons.Rounded.Restore, stringResource(R.string.backup_restore), onClick = { open.launch(arrayOf("application/json", "*/*")) }, tileColor = SettingsStyle.Tile.Blue)
            }
            SectionHeader("Tema")
            SettingsCard {
                NavRow(Icons.Rounded.Backup, "Bagikan Tema", onClick = { createTheme.launch("tema.hiosly") }, tileColor = SettingsStyle.Tile.Blue)
                NavRow(Icons.Rounded.Restore, "Terapkan Tema", onClick = { openTheme.launch(arrayOf("*/*")) }, tileColor = SettingsStyle.Tile.Green)
            }
            SectionFooter("Bagikan Tema membuat file .hiosly berisi tampilanmu, termasuk ikon. Terapkan Tema memasang file .hiosly dari orang lain.")
            SectionFooter(stringResource(R.string.backup_footer))
        }
    }

    pendingTheme?.let { uri ->
        com.hoisly.launcher.ui.glass.GlassAlertDialog(
            onDismissRequest = { pendingTheme = null },
            title = { Text("Terapkan tema?") },
            text = { Text("Tata letak dan tampilanmu sekarang akan diganti. Launcher akan dimulai ulang.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingTheme = null
                    scope.launch {
                        themePercent = 0
                        themeJob = "Menerapkan tema"
                        val ok = withContext(Dispatchers.IO) {
                            ThemePackage.isTheme(context, uri) && ThemePackage.apply(context, uri) { themePercent = it }
                        }
                        if (ok) {
                            delay(700)
                            android.os.Process.killProcess(android.os.Process.myPid())
                        } else {
                            themeJob = null
                            Toast.makeText(context, "File tema tidak bisa diterapkan", Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text("Terapkan") }
            },
            dismissButton = { TextButton(onClick = { pendingTheme = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    themeJob?.let { title -> ThemeProgressDialog(title, themePercent) }

    pendingRestore?.let { uri ->
        com.hoisly.launcher.ui.glass.GlassAlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text(stringResource(R.string.backup_confirm_title)) },
            text = { Text(stringResource(R.string.backup_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            if (!ThemePackage.isTheme(context, uri)) restoreBackup(context, vm.settings, uri)
                            else if (ThemePackage.apply(context, uri)) RestoreResult.Done else RestoreResult.Invalid
                        }
                        toast(context, if (result == RestoreResult.Done) R.string.backup_restored else R.string.backup_invalid)
                        if (result == RestoreResult.Done) {
                            delay(700)
                            // The launcher keeps the layout in memory; a fresh process reads the restored files.
                            android.os.Process.killProcess(android.os.Process.myPid())
                        }
                    }
                }) { Text(stringResource(R.string.backup_restore_action)) }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/** Pop-up persen: tidak bisa ditutup selama tema dikemas atau dipasang. */
@Composable
private fun ThemeProgressDialog(title: String, percent: Int) {
    val shown by animateFloatAsState(percent / 100f, tween(300), label = "theme-progress")
    com.hoisly.launcher.ui.glass.GlassAlertDialog(
        onDismissRequest = {},
        confirmButton = {},
        title = { Text(title) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${(shown * 100).toInt()}%", fontSize = 40.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))) {
                    Box(Modifier.fillMaxWidth(shown.coerceIn(0f, 1f)).height(8.dp).background(Color(0xFF0A84FF)))
                }
                Spacer(Modifier.height(12.dp))
                Text("Jangan tutup aplikasi.")
            }
        },
    )
}

private enum class RestoreResult { Done, Invalid }

private fun toast(context: Context, message: Int) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

private fun writeBackup(context: Context, settings: LauncherSettings, uri: Uri): Boolean = runCatching {
    val layout = File(context.filesDir, LAYOUT_FILE).takeIf { it.exists() }?.readText()
    val text = BackupCodec.encode(settings.exportValues(), layout, System.currentTimeMillis())
    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } != null
}.getOrDefault(false)

private fun restoreBackup(context: Context, settings: LauncherSettings, uri: Uri): RestoreResult = runCatching {
    val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
    val backup = text?.let(BackupCodec::decode) ?: return@runCatching RestoreResult.Invalid
    // The layout goes first through a temporary file, so a failed write never leaves half a layout.
    backup.layout?.let { layout ->
        val target = File(context.filesDir, LAYOUT_FILE)
        val temp = File(context.filesDir, "$LAYOUT_FILE.restore")
        temp.writeText(layout)
        if (!temp.renameTo(target)) { target.writeText(layout); temp.delete() }
    }
    if (settings.importValues(backup.settings)) RestoreResult.Done else RestoreResult.Invalid
}.getOrDefault(RestoreResult.Invalid)
