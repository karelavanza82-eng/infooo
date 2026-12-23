package com.hoisly.launcher.ui.widgets

import com.hoisly.launcher.ui.theme.rememberIosFling
import android.appwidget.AppWidgetProviderInfo
import com.hoisly.launcher.ui.glass.glassSurface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.hoisly.launcher.ui.shape.ContinuousRoundedShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Gallery row of an app that offers widgets. */
@Composable
internal fun AppWidgetsRow(group: WidgetProviderGroup, onClick: () -> Unit) =
    GalleryRow({ AppIconTile(group, 52.dp) }, if (group.iScreen) "${group.label} · iScreen" else group.label, onClick)

/** The widgets of one app, swiped like the sizes of a built-in widget. */
@Composable
internal fun AppWidgetsDetail(group: WidgetProviderGroup, onAdd: (AppWidgetProviderInfo) -> Unit, onBack: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val widgets = remember { AppWidgets.get(context) }
    val pager = rememberPagerState { group.providers.size }
    val info = group.providers[pager.currentPage]
    val span = remember(info) { widgets.defaultSpan(info) }
    var editing by remember { mutableStateOf(false) }
    if (editing) GroupEditDialog(group, onDismiss = { editing = false })
    Box {
    GalleryDetail(
        icon = { AppIconTile(group, 40.dp) },
        name = if (group.developer != null) "${group.label} · ${group.developer}" else group.label,
        title = remember(info) { info.loadLabel(context.packageManager) },
        // Android 12 widgets may describe themselves; otherwise show the size, e.g. "4 × 2".
        description = remember(info) { info.loadDescription(context)?.toString() } ?: "${span.columns} × ${span.rows}",
        pager = pager,
        onAdd = { onAdd(info) },
        onBack = onBack,
        onClose = onClose,
    ) { page -> ProviderPreview(group.providers[page]) }
    Text(
        "Ubah", color = Color(0xFF0A84FF), fontSize = 15.sp,
        modifier = Modifier.align(Alignment.TopEnd).padding(top = 56.dp, end = 18.dp).clickable { editing = true },
    )
    }
}

/** Edit name, developer info and logo of an app group; for iScreen it also shows the collected history. */
@Composable
private fun GroupEditDialog(group: WidgetProviderGroup, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(IScreenWidgetLibrary.customName(context, group.packageName) ?: group.label) }
    var dev by remember { mutableStateOf(IScreenWidgetLibrary.customDeveloper(context, group.packageName) ?: "") }
    var marked by remember { mutableStateOf(IScreenWidgetLibrary.isMarked(context, group.packageName)) }
    var logoMsg by remember { mutableStateOf("") }
    val history = remember { if (group.iScreen) IScreenWidgetLibrary.history(context) else emptyList() }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) logoMsg = if (IScreenWidgetLibrary.setLogo(context, group.packageName, uri)) "Logo diganti (tampil setelah galeri dibuka lagi)." else "Gagal membaca gambar itu."
    }
    com.hoisly.launcher.ui.glass.GlassDialogHost(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(26.dp)).padding(18.dp)) {
            Text("Ubah ${group.label}", color = Color.White, fontSize = 17.sp)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(name, { name = it }, label = { Text("Nama") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(dev, { dev = it }, label = { Text("Info developer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Text("Pilih logo dari galeri", color = Color(0xFF0A84FF), fontSize = 15.sp, modifier = Modifier.clickable { pick.launch("image/*") }.padding(vertical = 6.dp))
            if (logoMsg.isNotEmpty()) Text(logoMsg, color = Color.White.copy(alpha = .7f), fontSize = 13.sp)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Text("Anggap sebagai iScreen", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Switch(marked, { marked = it })
            }
            if (group.iScreen) {
                Text(
                    "Riwayat widget iScreen: ${history.size} tersimpan",
                    color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(top = 10.dp),
                )
                LazyColumn(Modifier.heightIn(max = 160.dp), flingBehavior = rememberIosFling()) {
                    items(history, key = { it.provider }) { e -> Text("• ${e.label}", color = Color.White.copy(alpha = .75f), fontSize = 13.sp) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Reset", color = Color(0xFFFF453A), fontSize = 16.sp, modifier = Modifier.clickable { IScreenWidgetLibrary.resetAll(context, group.packageName); onDismiss() })
                Text("Simpan", color = Color(0xFF0A84FF), fontSize = 16.sp, modifier = Modifier.clickable {
                    IScreenWidgetLibrary.setTexts(context, group.packageName, if (name == group.label && IScreenWidgetLibrary.customName(context, group.packageName) == null) "" else name, dev)
                    IScreenWidgetLibrary.setMarkedAsIScreen(context, group.packageName, marked)
                    onDismiss()
                })
            }
        }
    }
}

/** The widget's preview image (or its icon) at a size matching its cells. */
@Composable
private fun ProviderPreview(info: AppWidgetProviderInfo) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val widgets = remember { AppWidgets.get(context) }
    val span = remember(info) { widgets.defaultSpan(info) }
    val preview: ImageBitmap? by produceState<ImageBitmap?>(null, info) {
        value = withContext(Dispatchers.IO) {
            val density = resources.displayMetrics.densityDpi
            val drawable = info.loadPreviewImage(context, density) ?: info.loadIcon(context, density)
            drawable?.let { runCatching { it.toBitmap().asImageBitmap() }.getOrNull() }
        }
    }
    val image = preview ?: return
    Image(
        image,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .size(PreviewCell * span.columns, PreviewCell * span.rows)
            .clip(ContinuousRoundedShape(22.dp)),
    )
}

/** Width of one cell in the gallery preview. */
private val PreviewCell = 84.dp

@Composable
private fun AppIconTile(group: WidgetProviderGroup, size: Dp) {
    val bitmap = remember(group.packageName, group.customIcon) { group.customIcon ?: group.icon?.let { runCatching { it.toBitmap(128, 128).asImageBitmap() }.getOrNull() } }
    if (bitmap != null) Image(bitmap, null, Modifier.size(size).clip(ContinuousRoundedShape(size * 0.225f)))
}
