package com.hoisly.launcher.controlcenter

import com.hoisly.launcher.ui.shape.iosCorner
import com.hoisly.launcher.ui.theme.rememberIosFling
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * "Tambah shortcut": opened from the + tile at the end of the Control Center grid. Pick any
 * launchable app and it becomes a round shortcut tile right away.
 *
 * Built to be crash-proof: the list only reads labels (icons load lazily, one row at a time, each
 * in its own try/catch), nothing is read from the shade, and the shade reaches this screen
 * through [ShadeService.launch], which always adds FLAG_ACTIVITY_NEW_TASK.
 */
class AddShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val pickRecorder = intent.getBooleanExtra(EXTRA_RECORDER, false)
        setContent { com.hoisly.launcher.ui.theme.HoislyFontScope { GlassScreen { Content(pickRecorder, onClose = { finish() }) }  }}
    }

    companion object {
        const val EXTRA_RECORDER = "pick_recorder"
        fun recorderIntent(context: Context): Intent =
            Intent(context, AddShortcutActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(EXTRA_RECORDER, true)
        fun intent(context: Context): Intent =
            Intent(context, AddShortcutActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

private data class AppRow(val pkg: String, val label: String)

private fun launchableApps(ctx: Context): List<AppRow> {
    val pm = ctx.packageManager
    val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    @Suppress("DEPRECATION")
    val found = try { pm.queryIntentActivities(main, 0) } catch (_: Throwable) { emptyList() }
    val out = ArrayList<AppRow>(found.size)
    val seen = HashSet<String>()
    for (info in found) {
        try {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == ctx.packageName || !seen.add(pkg)) continue
            val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
            out += AppRow(pkg, label)
        } catch (_: Throwable) {
        }
    }
    return out.sortedBy { it.label.lowercase() }
}

@Composable
private fun Content(pickRecorder: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val layout by TileLayoutStore.layout(ctx).collectAsState()
    val apps by produceState<List<AppRow>?>(null) { value = withContext(Dispatchers.IO) { launchableApps(ctx) } }
    var query by remember { mutableStateOf("") }
    val full = !pickRecorder && layout.grid.size >= TileLayoutStore.MAX_GRID
    val chosen = remember { mutableStateOf(RecorderChoice.get(ctx)) }
    var expanded by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (pickRecorder) "Aplikasi Screen Recording" else "Tambah shortcut", color = Color.Black, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (pickRecorder) "Ikon tile selalu ikon bawaan Hiosly" else "${layout.grid.size} / ${TileLayoutStore.MAX_GRID} tile terpakai",
                    color = Color.Black, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp),
                )
            }
            Box(
                Modifier.size(44.dp).glass(CircleShape, G.fill, com.hoisly.launcher.ui.glass.GlassProfile.Button).clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, "Tutup", tint = Color.Black, modifier = Modifier.size(22.dp)) }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().glassPill().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = Color.Black, modifier = Modifier.size(20.dp))
            Spacer(Modifier.size(10.dp))
            BasicTextField(
                query, { query = it }, singleLine = true,
                textStyle = TextStyle(fontFamily = com.hoisly.launcher.ui.theme.HoislyFonts.SfUi, color = Color.Black, fontSize = 16.sp),
                cursorBrush = SolidColor(Color.Black),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("Cari aplikasi", color = Color.Black, fontSize = 16.sp)
                    inner()
                },
            )
        }
        if (full) {
            Text(
                "Penuh. Ketuk aplikasi yang sudah ada untuk menghapusnya dulu.",
                color = Color.Black, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp, start = 4.dp),
            )
        }
        if (pickRecorder) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().glassCard(24.dp)
                    .clickable { RecorderChoice.set(ctx, null); chosen.value = null; onClose() }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Bawaan Hoisly", color = Color.Black, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (chosen.value == null) Icon(Icons.Rounded.Check, null, tint = Color.Black, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        val list = apps
        if (list == null) {
            Text("Memuat…", color = Color.Black, fontSize = 15.sp, modifier = Modifier.padding(16.dp))
        } else {
            val shown = list.filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp), flingBehavior = rememberIosFling()
            ) {
                items(shown, key = { it.pkg }) { app ->
                    val id = AppTile.PREFIX + app.pkg
                    val added = if (pickRecorder) chosen.value == app.pkg else id in layout.grid
                    AppRowItem(
                        app, added, enabled = pickRecorder || added || !full,
                        open = expanded == app.pkg,
                        onToggleShortcuts = { expanded = if (expanded == app.pkg) null else app.pkg },
                    ) {
                        if (pickRecorder) { RecorderChoice.set(ctx, app.pkg); chosen.value = app.pkg; onClose(); return@AppRowItem }
                        val current = TileLayoutStore.layout(ctx).value
                        if (id in current.grid) {
                            TileLayoutStore.save(ctx, current.copy(grid = current.grid - id))
                        } else if (current.grid.size < TileLayoutStore.MAX_GRID) {
                            TileLayoutStore.save(ctx, current.copy(grid = current.grid + id))
                        }
                    }
                    if (expanded == app.pkg) {
                        ShortcutPicker(app.pkg, layout, full, pickRecorder, onClose)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRowItem(
    app: AppRow, added: Boolean, enabled: Boolean,
    open: Boolean? = null, onToggleShortcuts: () -> Unit = {},
    onClick: () -> Unit,
) {
    val ctx = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, app.pkg) {
        value = withContext(Dispatchers.IO) {
            try {
                ctx.packageManager.getApplicationIcon(app.pkg).toBitmap(96, 96).asImageBitmap()
            } catch (_: Throwable) {
                null
            }
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .glassCard(24.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(iosCorner(12.dp)), contentAlignment = Alignment.Center) {
            icon?.let { Image(it, null, modifier = Modifier.size(44.dp)) }
        }
        Text(
            app.label, color = Color.Black, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
        )
        if (open != null) {
            Row(
                Modifier.padding(end = 10.dp).clip(iosCorner(18.dp)).clickable(onClick = onToggleShortcuts)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Pintasan", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Icon(if (open) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null, tint = Color.Black, modifier = Modifier.size(18.dp))
            }
        }
        Box(
            Modifier.size(36.dp).glass(CircleShape, if (added) G.white else G.fill, com.hoisly.launcher.ui.glass.GlassProfile.SmallButton),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (added) Icons.Rounded.Check else Icons.Rounded.Add, null,
                tint = if (added) Color.Black else Color.Black, modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Daftar pintasan milik satu aplikasi (mis. "Mulai rekam"); ketuk satu untuk jadi tile bulat. */
@Composable
private fun ShortcutPicker(pkg: String, layout: TileLayout, full: Boolean, pickRecorder: Boolean = false, onClose: () -> Unit = {}) {
    val ctx = LocalContext.current
    val shortcuts by produceState<List<android.content.pm.ShortcutInfo>?>(null, pkg) {
        value = withContext(Dispatchers.IO) { AppShortcutTile.listFor(ctx, pkg) }
    }
    val list = shortcuts
    Column(Modifier.fillMaxWidth().padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when {
            list == null -> Text("Memuat pintasan…", color = Color.Black, fontSize = 14.sp, modifier = Modifier.padding(8.dp))
            list.isEmpty() -> Text(
                if (AppShortcutTile.canRead(ctx)) "Aplikasi ini tidak punya pintasan."
                else "Pintasan aplikasi hanya bisa dibaca kalau Hoisly jadi launcher utama. Ketuk aplikasinya langsung untuk membukanya.",
                color = Color.Black, fontSize = 14.sp, modifier = Modifier.padding(8.dp),
            )
            else -> list.forEach { sc ->
                val id = AppShortcutTile.idOf(pkg, sc.id)
                val added = if (pickRecorder) RecorderChoice.shortcut(ctx) == sc.id && RecorderChoice.get(ctx) == pkg else id in layout.grid
                val label = (sc.shortLabel ?: sc.longLabel)?.toString() ?: sc.id
                val icon by produceState<ImageBitmap?>(null, sc.id) {
                    value = withContext(Dispatchers.IO) {
                        try {
                            val la = ctx.getSystemService(android.content.pm.LauncherApps::class.java)
                            la.getShortcutIconDrawable(sc, ctx.resources.displayMetrics.densityDpi)?.toBitmap(96, 96)?.asImageBitmap()
                        } catch (_: Throwable) { null }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().glassCard(20.dp)
                        .clickable(enabled = pickRecorder || added || !full) {
                            if (pickRecorder) { RecorderChoice.set(ctx, pkg, sc.id); onClose(); return@clickable }
                            val current = TileLayoutStore.layout(ctx).value
                            if (id in current.grid) TileLayoutStore.save(ctx, current.copy(grid = current.grid - id))
                            else if (current.grid.size < TileLayoutStore.MAX_GRID) TileLayoutStore.save(ctx, current.copy(grid = current.grid + id))
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(36.dp).clip(iosCorner(10.dp)), contentAlignment = Alignment.Center) {
                        icon?.let { Image(it, null, modifier = Modifier.size(36.dp)) }
                    }
                    Text(
                        label, color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    )
                    Icon(if (added) Icons.Rounded.Check else Icons.Rounded.Add, null, tint = Color.Black, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
