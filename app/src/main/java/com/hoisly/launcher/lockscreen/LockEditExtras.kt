package com.hoisly.launcher.lockscreen

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import android.content.Intent
import android.provider.AlarmClock
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R

/** Senter / kamera yang dihapus lewat editor lock screen (disimpan), plus posisinya di layar. */
internal object LockShortcutEdit {
    var torchHidden by mutableStateOf(false)
        private set
    var cameraHidden by mutableStateOf(false)
        private set
    var torchIcon by mutableStateOf("")
        private set
    var cameraIcon by mutableStateOf("")
        private set
    /** -1 = chooser closed, 0 = left button, 1 = right button. */
    var picking by mutableStateOf(-1)
    var torchRect by mutableStateOf(Rect.Zero)
    var cameraRect by mutableStateOf(Rect.Zero)
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("lock_shortcut_edit", Context.MODE_PRIVATE)

    fun load(c: Context) {
        torchHidden = sp(c).getBoolean("torch", false)
        cameraHidden = sp(c).getBoolean("camera", false)
        torchIcon = sp(c).getString("torchIcon", "") ?: ""
        cameraIcon = sp(c).getString("cameraIcon", "") ?: ""
    }

    fun setIcon(c: Context, side: Int, id: String) {
        if (side == 0) torchIcon = id else cameraIcon = id
        sp(c).edit().putString(if (side == 0) "torchIcon" else "cameraIcon", id).apply()
    }

    fun set(c: Context, torch: Boolean, camera: Boolean) {
        torchHidden = torch
        cameraHidden = camera
        sp(c).edit().putBoolean("torch", torch).putBoolean("camera", camera).apply()
    }
}

/** Pilihan ikon shortcut; "" = bawaan (senter / kamera). */
internal val ShortcutIcons = listOf(
    "watch" to R.drawable.lock_sc_watch, "airpods" to R.drawable.lock_sc_airpods,
    "headphone_max" to R.drawable.lock_sc_headphone_max, "headphones" to R.drawable.lock_sc_headphones,
    "speaker" to R.drawable.lock_sc_speaker, "car" to R.drawable.lock_sc_car,
    "pencil" to R.drawable.lock_sc_pencil, "airpods_pro" to R.drawable.lock_sc_airpods_pro,
)

internal fun shortcutIntent(id: String): Intent = when (id) {
    "watch" -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
    "speaker" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
    "car" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MAPS)
    "pencil" -> Intent("android.intent.action.CREATE_NOTE")
    else -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
}

@Composable
internal fun ShortcutChooser() {
    val side = LockShortcutEdit.picking
    if (side < 0) return
    val context = LocalContext.current
    fun choose(id: String) {
        LockShortcutEdit.setIcon(context, side, id)
        LockShortcutEdit.picking = -1
    }
    val original = if (side == 0) R.drawable.lock_ic_flashlight else R.drawable.lock_ic_camera
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
            .pointerInput(Unit) { detectTapGestures { LockShortcutEdit.picking = -1 } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.padding(12.dp).fillMaxWidth().wallpaperGlass(RoundedCornerShape(32.dp))
                .pointerInput(Unit) { detectTapGestures { } }.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            (listOf("" to original) + ShortcutIcons).chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { (id, res) ->
                        Box(
                            Modifier.size(64.dp).wallpaperGlass(CircleShape, tint = Color.White.copy(alpha = 0.10f)).clip(CircleShape).clickable { choose(id) },
                            contentAlignment = Alignment.Center,
                        ) { Image(painterResource(res), null, Modifier.requiredSize(if (id.isEmpty()) 84.dp else 30.dp)) }
                    }
                }
            }
        }
    }
}
