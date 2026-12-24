package com.hoisly.launcher.controlcenter

import com.hoisly.launcher.ui.shape.iosCorner
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.data.HomePresets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Name box for presets. The shade is a non focusable accessibility overlay (no keyboard there), so "+" and "Ganti nama"
 * of the Focus preset list open this small panel, exactly like [ReplyActivity] does for inline replies.
 * It does the save / rename itself and shows the real result as a toast.
 */
class PresetNameActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val renameId = intent.getStringExtra(EXTRA_RENAME_ID)
        val initial = intent.getStringExtra(EXTRA_INITIAL).orEmpty()
        setContent { com.hoisly.launcher.ui.theme.HoislyFontScope { GlassScreen { Panel(renameId, initial) }  }}
    }

    private fun submit(renameId: String?, name: String) {
        val app = applicationContext
        val clean = name.trim()
        if (clean.isEmpty()) {
            Toast.makeText(app, "Masukkan nama preset.", Toast.LENGTH_SHORT).show()
            return
        }
        finish()
        scope.launch {
            val result = if (renameId == null) HomePresets.saveCurrent(app, clean) else HomePresets.rename(app, renameId, clean)
            val text = when (result) {
                is HomePresets.Result.Ok -> result.message
                is HomePresets.Result.Fail -> result.message
            }
            Toast.makeText(app, text, Toast.LENGTH_LONG).show()
        }
    }

    @androidx.compose.runtime.Composable
    private fun Panel(renameId: String?, initial: String) {
        var field by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.10f))
                .clickable(remember { MutableInteractionSource() }, indication = null) { finish() },
        ) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().imePadding().navigationBarsPadding().padding(12.dp)
                    .glassCard(28.dp)
                    .clickable(remember { MutableInteractionSource() }, indication = null) {}
                    .padding(16.dp),
            ) {
                Text(
                    if (renameId == null) "Simpan tampilan sekarang sebagai preset" else "Ganti nama preset",
                    color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                )
                if (renameId == null) {
                    Text(
                        "Isi: layout ikon, widget, foto widget, icon pack, pengaturan, dan wallpaper.",
                        color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp),
                    )
                }
                BasicTextField(
                    field, { field = it },
                    textStyle = TextStyle(fontFamily = com.hoisly.launcher.ui.theme.HoislyFonts.SfUi, color = Color.White, fontSize = 17.sp),
                    cursorBrush = SolidColor(Color.White),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit(renameId, field.text) }),
                    modifier = Modifier.padding(top = 12.dp).fillMaxWidth().focusRequester(focus)
                        .glassPill()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                )
                Box(
                    Modifier.padding(top = 12.dp).fillMaxWidth().height(46.dp)
                        .clip(iosCorner(23.dp)).background(Color.White)
                        .clickable { submit(renameId, field.text) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (renameId == null) "Simpan" else "Ganti nama", color = Color(0xFF1C1C1E), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    companion object {
        private const val EXTRA_RENAME_ID = "rename_id"
        private const val EXTRA_INITIAL = "initial"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

        /** Intents are returned (not started) so the shade can start them through its own collapse-and-launch. */
        fun intentNew(ctx: Context, suggestion: String): Intent =
            Intent(ctx, PresetNameActivity::class.java).putExtra(EXTRA_INITIAL, suggestion).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        fun intentRename(ctx: Context, id: String, current: String): Intent =
            Intent(ctx, PresetNameActivity::class.java).putExtra(EXTRA_RENAME_ID, id).putExtra(EXTRA_INITIAL, current).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
