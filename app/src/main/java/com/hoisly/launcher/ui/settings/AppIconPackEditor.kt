package com.hoisly.launcher.ui.settings

import com.hoisly.launcher.ui.theme.rememberIosFling
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.widget.Toast
import com.hoisly.launcher.data.AppInfo
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.glass
import com.hoisly.launcher.ui.icon.LocalIconLoader
import kotlinx.coroutines.launch

/**
 * "Edit icon pack" of the long-press menu, for one app.
 *
 * Step 1 lists the icon packs installed on the phone. Step 2 opens the chosen pack and shows all of
 * its icons (the one the pack made for this app first), searchable. Tapping an icon makes it the icon
 * of this app only. Back goes from step 2 to step 1, then closes.
 *
 * @param onReset removes the app's custom icon again; null when it has none.
 */
@Composable
fun AppIconPackEditor(app: AppInfo, onReset: (() -> Unit)?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val loader = LocalIconLoader.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val packs = remember { mutableStateListOf<InstalledPack>() }
    var scanning by remember { mutableStateOf(true) }
    var chosen by remember { mutableStateOf<InstalledPack?>(null) }
    LaunchedEffect(Unit) {
        scanIconPacks(context).collect { packs.add(it) }
        packs.sortBy { it.label.lowercase() }
        scanning = false
    }
    val style = LocalGlassStyle.current
    // Back (and the round button) goes from the icon grid to the pack list first, then closes.
    val back: () -> Unit = { if (chosen != null) { chosen = null } else { onDismiss() } }

    Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalGlassStyle provides style.copy(mode = GlassMode.Liquid)) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.34f))) {
                val pack = chosen
                if (pack == null) {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 88.dp, bottom = 48.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp), flingBehavior = rememberIosFling()
                    ) {
                        item {
                            Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                                Text("Edit icon pack", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Pilih icon pack yang terpasang di HP, lalu pilih ikon untuk ${app.label}.",
                                    color = Color.White, fontSize = 15.sp,
                                )
                            }
                        }
                        if (packs.isEmpty()) {
                            item {
                                Text(
                                    if (scanning) "Mencari icon pack…" else "Belum ada icon pack yang terpasang di HP ini.",
                                    color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(4.dp),
                                )
                            }
                        }
                        items(packs.size, key = { packs[it].pkg }) { i ->
                            val item = packs[i]
                            val count by produceState<Int?>(null, item.pkg) { value = loader.packIconCount(item.pkg) }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .glass(RoundedCornerShape(28.dp), profile = GlassProfile.Panel)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        chosen = item
                                    }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                item.icon?.let { Image(it, null, Modifier.size(48.dp)) } ?: Spacer(Modifier.size(48.dp))
                                Spacer(Modifier.size(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.label, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(
                                        when (count) {
                                            null -> "Membaca ikon…"
                                            0 -> "Tidak terbaca"
                                            else -> "$count ikon"
                                        },
                                        color = Color.White, fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                        if (onReset != null) {
                            item {
                                Text(
                                    "Kembalikan ikon asli",
                                    color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .padding(top = 8.dp)
                                        .glass(RoundedCornerShape(50), profile = GlassProfile.Button)
                                        .clickable { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onReset(); onDismiss() }
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                } else {
                    var query by remember(pack.pkg) { mutableStateOf("") }
                    val names by produceState<List<String>?>(null, pack.pkg) { value = loader.packDrawableNames(pack.pkg) }
                    val suggested by produceState<String?>(null, pack.pkg) { value = loader.packSuggestionFor(pack.pkg, app) }
                    val shown = remember(names, query, suggested) {
                        val all = names.orEmpty()
                        val filtered = if (query.isBlank()) all else all.filter { it.contains(query.trim(), ignoreCase = true) }
                        val first = suggested?.takeIf { it in filtered }
                        if (first == null) filtered else listOf(first) + filtered.filter { it != first }
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(76.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 88.dp, bottom = 48.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp), flingBehavior = rememberIosFling()
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                                Text(pack.label, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Spacer(Modifier.height(4.dp))
                                Text("Ketuk ikon untuk dipakai di ${app.label}", color = Color.White, fontSize = 14.sp)
                                Spacer(Modifier.height(12.dp))
                                Box(
                                    Modifier.fillMaxWidth().glass(RoundedCornerShape(50), profile = GlassProfile.Button)
                                        .padding(horizontal = 18.dp, vertical = 12.dp),
                                ) {
                                    if (query.isEmpty()) Text("Cari ikon…", color = Color.White.copy(alpha = 0.6f), fontSize = 15.sp)
                                    BasicTextField(
                                        value = query, onValueChange = { query = it }, singleLine = true,
                                        textStyle = TextStyle(fontFamily = com.hoisly.launcher.ui.theme.HoislyFonts.SfUi, color = Color.White, fontSize = 15.sp),
                                        cursorBrush = SolidColor(Color.White),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                        if (names == null) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text("Membaca ikon…", color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(4.dp))
                            }
                        }
                        items(shown, key = { it }) { name ->
                            PackIconCell(pack.pkg, name, isSuggested = name == suggested) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                scope.launch {
                                    if (loader.applyPackDrawable(app, pack.pkg, name)) onDismiss()
                                    else Toast.makeText(context, "Ikon ini tidak bisa dibaca", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
                Box(
                    Modifier.align(Alignment.TopStart).statusBarsPadding().padding(16.dp).size(44.dp)
                        .glass(CircleShape, profile = GlassProfile.Button).clickable(onClick = back),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (chosen != null) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Close,
                        contentDescription = "Kembali", tint = Color.White, modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PackIconCell(pack: String, name: String, isSuggested: Boolean, onClick: () -> Unit) {
    val loader = LocalIconLoader.current
    val px = with(LocalDensity.current) { 64.dp.roundToPx() }
    val image by produceState<ImageBitmap?>(null, pack, name) { value = loader.loadPackDrawable(pack, name, px) }
    Column(Modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            image?.let { Image(it, name, Modifier.size(64.dp)) }
        }
        Text(
            if (isSuggested) "★ $name" else name,
            color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
        )
    }
}
