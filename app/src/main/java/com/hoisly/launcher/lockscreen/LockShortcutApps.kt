package com.hoisly.launcher.lockscreen

import com.hoisly.launcher.ui.shape.iosCorner
import com.hoisly.launcher.ui.theme.rememberIosFling
import android.content.Context
import com.hoisly.launcher.ui.glass.glassSurface
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One launchable app for the lock-screen shortcut picker. */
data class LockShortcutApp(val packageName: String, val label: String, val icon: ImageBitmap)

/** The launcher icon of [packageName] as a bitmap, or null when the app is not installed. */
fun loadShortcutIcon(context: Context, packageName: String, sizePx: Int = 128): ImageBitmap? = runCatching {
    context.packageManager.getApplicationIcon(packageName).toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).asImageBitmap()
}.getOrNull()

fun loadShortcutLabel(context: Context, packageName: String): String? = runCatching {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
}.getOrNull()

private fun launchableApps(context: Context): List<LockShortcutApp> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0)
        .asSequence()
        .map { it.activityInfo.packageName }
        .distinct()
        .filter { it != context.packageName }
        .mapNotNull { pkg ->
            val label = loadShortcutLabel(context, pkg) ?: return@mapNotNull null
            val icon = loadShortcutIcon(context, pkg, 96) ?: return@mapNotNull null
            LockShortcutApp(pkg, label, icon)
        }
        .sortedBy { it.label.lowercase() }
        .toList()
}

/** The icon of a custom shortcut, drawn at [height] like the default logos. Tapping asks to unlock, then opens the app. */
@Composable
fun LockCustomAppButton(packageName: String, height: Dp, onClick: () -> Unit) {
    val context = LocalContext.current
    val icon = remember(packageName) { loadShortcutIcon(context, packageName) }
    Box(Modifier.size(52.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        if (icon != null) {
            Image(icon, null, Modifier.size(height).clip(RoundedCornerShape(height * 0.24f)))
        }
    }
}

/** Dialog listing the installed apps; [onPick] gets the package, or "" for "back to the default app". */
@Composable
fun ShortcutAppPickerDialog(title: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val apps by produceState<List<LockShortcutApp>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { launchableApps(context) }
    }
    com.hoisly.launcher.ui.glass.GlassDialogHost(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(26.dp)).padding(vertical = 14.dp),
        ) {
            Text(title, color = Color.White, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
            Text(
                "Kembali ke aplikasi bawaan", color = Color(0xFF0A84FF), fontSize = 15.sp,
                modifier = Modifier.fillMaxWidth().clickable { onPick(""); onDismiss() }.padding(horizontal = 18.dp, vertical = 12.dp),
            )
            val list = apps
            if (list == null) {
                Text("Memuat aplikasi…", color = Color.White.copy(alpha = .7f), fontSize = 14.sp, modifier = Modifier.padding(18.dp))
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp), flingBehavior = rememberIosFling()) {
                    items(list, key = { it.packageName }) { app ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(app.packageName); onDismiss() }
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(app.icon, null, Modifier.size(36.dp).clip(iosCorner(9.dp)))
                            Spacer(Modifier.width(12.dp))
                            Text(app.label, color = Color.White, fontSize = 15.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
