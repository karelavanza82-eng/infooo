package com.hoisly.launcher.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.iosclone.keyboard.emoji.EmojiFontStore
import org.iosclone.keyboard.emoji.EmojiTextView
import org.iosclone.keyboard.settings.KeyboardPreferences

/**
 * Keyboard settings in Hoisly's own settings style: the same page, cards and glass as every other settings screen, so
 * it follows the chosen material (Liquid glass: see-through lenses; Frosted: blurred) and has no accent colour.
 */
@Composable
fun KeyboardSettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { KeyboardPreferences(ctx.applicationContext) }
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

    SettingsPage("Keyboard", onBack) {
        item { KeyboardThemeCard(true); SectionGap() }
        item { SectionHeader("Emoji di keyboard") }
        item {
            SettingsCard {
                Column {
                    EmojiSourceRow(source == EmojiFontStore.SOURCE_BUILTIN, "Bawaan Hiosly", "Font emoji yang ikut di aplikasi.") {
                        choose(EmojiFontStore.SOURCE_BUILTIN)
                    }
                    EmojiSourceRow(source == EmojiFontStore.SOURCE_SYSTEM, "Emoji sistem HP", "Ikut emoji yang dipakai HP (termasuk font emoji yang kamu pasang sendiri).") {
                        choose(EmojiFontStore.SOURCE_SYSTEM)
                    }
                    EmojiSourceRow(
                        source == EmojiFontStore.SOURCE_CUSTOM && hasCustom,
                        "Font dari file saya",
                        if (hasCustom) "Memakai font emoji yang kamu pilih." else "Pilih file font dulu.",
                    ) { if (hasCustom) choose(EmojiFontStore.SOURCE_CUSTOM) }
                }
            }
        }
        item { SectionFooter("Hanya mengubah tampilan emoji di dalam keyboard. Yang terkirim ke aplikasi tetap emoji biasa.") }
        item {
            Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassPillButton(if (busy) "Memproses…" else "Pilih file font emoji", enabled = !busy, strong = true) { picker.launch(arrayOf("*/*")) }
                if (hasCustom) GlassPillButton("Hapus font saya") {
                    EmojiFontStore.delete(ctx)
                    hasCustom = false
                    if (source == EmojiFontStore.SOURCE_CUSTOM) choose(EmojiFontStore.SOURCE_BUILTIN) else EmojiTextView.reset()
                    message = "Font saya dihapus."
                }
                message?.let { Text(it, color = Color.White.copy(alpha = 0.82f), fontSize = 14.sp, modifier = Modifier.padding(horizontal = 6.dp)) }
            }
        }
    }
}

@Composable
private fun EmojiSourceRow(selected: Boolean, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Selection mark in glass: a see-through ring, filled with a brighter glass when chosen. No colour.
        Box(
            Modifier.size(24.dp).glass(CircleShape, tint = Color.White.copy(alpha = if (selected) 0.55f else 0.08f), profile = GlassProfile.Tile),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(9.dp).glass(CircleShape, tint = Color.White.copy(alpha = 0.95f), profile = GlassProfile.Tile))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp)
        }
    }
}

/** Capsule button in the current glass material (see-through in Liquid, blurred in Frosted). */
@Composable
internal fun GlassPillButton(text: String, enabled: Boolean = true, strong: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(50.dp)
            .glass(CircleShape, tint = Color.White.copy(alpha = if (strong) 0.28f else 0.12f), profile = GlassProfile.Button)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White.copy(alpha = if (enabled) 1f else 0.5f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}
