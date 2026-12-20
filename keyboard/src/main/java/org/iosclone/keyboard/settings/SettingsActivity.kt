package org.iosclone.keyboard.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.iosclone.keyboard.emoji.EmojiFontStore
import org.iosclone.keyboard.emoji.EmojiTextView

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The keyboard settings live in Hoisly's own settings (same glass, no accent colour): open them there.
        val forwarded = runCatching {
            startActivity(
                android.content.Intent()
                    .setClassName(this, "com.hoisly.launcher.SettingsActivity")
                    .putExtra("com.hoisly.launcher.extra.ROUTE", "keyboard"),
            )
        }.isSuccess
        if (forwarded) { finish(); return }
        // Standalone fallback (the keyboard installed without the launcher).
        setContent { org.iosclone.keyboard.view.HoislyKbFontScope { MaterialTheme { EmojiSettings() } } }
    }
}

@Composable
private fun EmojiSettings() {
    val ctx = LocalContext.current
    val prefs = remember { KeyboardPreferences(ctx) }
    var source by remember { mutableStateOf(prefs.emojiSource) }
    var hasCustom by remember { mutableStateOf(EmojiFontStore.hasCustom(ctx)) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun choose(value: String) {
        source = value
        prefs.emojiSource = value
        EmojiTextView.reset()
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            message = null
            scope.launch {
                val ok = withContext(Dispatchers.IO) { EmojiFontStore.import(ctx, uri) }
                busy = false
                if (ok) {
                    hasCustom = true
                    choose(EmojiFontStore.SOURCE_CUSTOM)
                    message = "Font emoji dipasang."
                } else {
                    message = "Font tidak bisa dipakai. Harus font emoji berwarna (format CBDT atau COLR) dan di bawah 80 MB."
                }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("Hiosly", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(8.dp))
        Text("Emoji di keyboard", style = MaterialTheme.typography.titleMedium)
        Text(
            "Hanya mengubah tampilan emoji di dalam keyboard. Yang terkirim ke aplikasi tetap emoji biasa.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(8.dp))

        SourceRow(source == EmojiFontStore.SOURCE_BUILTIN, "Bawaan Hiosly", "Font emoji yang ikut di aplikasi.") {
            choose(EmojiFontStore.SOURCE_BUILTIN)
        }
        SourceRow(source == EmojiFontStore.SOURCE_SYSTEM, "Emoji sistem HP", "Ikut emoji yang dipakai HP (termasuk font emoji yang kamu pasang sendiri).") {
            choose(EmojiFontStore.SOURCE_SYSTEM)
        }
        SourceRow(
            source == EmojiFontStore.SOURCE_CUSTOM && hasCustom,
            "Font dari file saya",
            if (hasCustom) "Memakai font emoji yang kamu pilih." else "Pilih file font dulu."
        ) { if (hasCustom) choose(EmojiFontStore.SOURCE_CUSTOM) }

        Spacer(Modifier.height(8.dp))
        Button(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !busy) {
            Text(if (busy) "Memproses…" else "Pilih file font emoji")
        }
        if (hasCustom) {
            OutlinedButton(onClick = {
                EmojiFontStore.delete(ctx)
                hasCustom = false
                if (source == EmojiFontStore.SOURCE_CUSTOM) choose(EmojiFontStore.SOURCE_BUILTIN) else EmojiTextView.reset()
                message = "Font saya dihapus."
            }) { Text("Hapus font saya") }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun SourceRow(selected: Boolean, title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp)) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
    }
}
