package com.hoisly.launcher.ui.settings

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.layout
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.ui.glass.glass
import com.hoisly.launcher.ui.home.HomePreview
import com.hoisly.launcher.ui.icon.LocalIconLoader
import com.hoisly.launcher.ui.shape.ContinuousRoundedShape
import com.hoisly.launcher.ui.shape.shapeBorder
import com.hoisly.launcher.ui.theme.AccentColors
import com.hoisly.launcher.data.HomeSetupStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Preset Hoisly: save the whole look of the Home (layout, widgets, icon pack, glass...) and bring it back in one tap.
 *
 * - The photo of a preset is a real capture of the Home as it looks now (same icons, icon pack, dock and widgets), not a drawing.
 * - The wallpaper is never part of a preset: the photo is saved without it and shown over the CURRENT wallpaper.
 * - Panels follow the launcher's glass (Liquid / Frosted); the buttons take their color from the wallpaper.
 * - Saved presets sit side by side in a horizontal row, however many there are.
 */
@Composable
fun HomeSetupsScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val setups by vm.homeSetups.collectAsStateWithLifecycle()
    val message by vm.homeSetupMessage.collectAsStateWithLifecycle()
    val settings by vm.settings.state.collectAsStateWithLifecycle()
    val apps by vm.repository.apps.collectAsStateWithLifecycle()
    val wallpaper by vm.wallpaper.collectAsStateWithLifecycle()
    val layout by vm.layout.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    // Buttons take the hue of the wallpaper (the default accent only when the wallpaper has no hue).
    val wallpaperColor = LocalIconLoader.current.wallpaperColor
    val accent = remember(wallpaperColor) { AccentColors.resolve(true, wallpaperColor) }

    var name by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<HomeSetupStore.Setup?>(null) }
    val layer = rememberGraphicsLayer()
    val homeState = remember(apps, settings, layout) { vm.homePreview(apps, settings) }
    val window = LocalWindowInfo.current.containerSize
    val screenRatio = window.width.toFloat() / window.height.coerceAtLeast(1).toFloat()

    LaunchedEffect(Unit) { vm.refreshHomeSetups() }
    LaunchedEffect(message) {
        if (message != null) { delay(3200); vm.clearHomeSetupMessage() }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus \"${target.name}\"?") },
            text = { Text("Preset ini dihapus dari Hoisly. Home kamu yang sekarang tidak berubah.") },
            confirmButton = { TextButton(onClick = { vm.deleteHomeSetup(target.id); deleteTarget = null }) { Text("Hapus", color = SettingsStyle.Destructive) } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Batal") } },
        )
    }

    SettingsPage("Preset Hoisly", onBack) {
        // ---- Save the Home as it is right now -------------------------------------------------
        item {
            SettingsCard {
                Column(
                    Modifier.fillMaxWidth().padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("Home kamu sekarang", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Ini yang akan jadi foto preset. Wallpaper tidak ikut tersimpan.",
                        color = SettingsStyle.SecondaryText, fontSize = 14.sp, textAlign = TextAlign.Center,
                    )
                    // Live preview = the real Home. The layer records ONLY the icons/widgets/dock (no wallpaper).
                    Box(
                        Modifier.width(196.dp).aspectRatio(screenRatio).clip(PhoneShape)
                            .shapeBorder(2.dp, Color.White.copy(alpha = 0.28f), PhoneShape),
                    ) {
                        WallpaperLayer(wallpaper, Modifier.fillMaxSize())
                        Box(
                            Modifier.fillMaxSize().drawWithContent {
                                layer.record { this@drawWithContent.drawContent() }
                                drawLayer(layer)
                            },
                        ) {
                            HomePreview(state = homeState, wallpaper = null, showWallpaper = false, prefs = settings, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    NameField(name, accent.primary) { name = it }
                    AccentButton(
                        text = "Simpan preset", accent = accent, enabled = name.isNotBlank() && layout != null,
                        icon = true, modifier = Modifier.fillMaxWidth(),
                    ) {
                        scope.launch {
                            val shot = runCatching {
                                val raw = layer.toImageBitmap().asAndroidBitmap()
                                raw.copy(Bitmap.Config.ARGB_8888, false) ?: raw
                            }.getOrNull()
                            vm.saveHomeSetup(name, shot)
                            name = ""
                        }
                    }
                }
            }
        }

        message?.let { status ->
            item {
                Row(
                    Modifier.padding(top = 14.dp).fillMaxWidth().glass(CircleShape).padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(accent.primary))
                    Text(status, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        // ---- Saved presets: side by side, scrolls sideways ------------------------------------
        item { SectionHeader(if (setups.isEmpty()) "PRESET TERSIMPAN" else "PRESET TERSIMPAN  •  ${setups.size}") }
        if (setups.isEmpty()) {
            item {
                SettingsCard {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = accent.primary, modifier = Modifier.size(30.dp))
                        Text("Belum ada preset", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text("Atur Home sesukamu, beri nama di atas, lalu simpan.", color = SettingsStyle.SecondaryText, fontSize = 14.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        } else {
            item {
                LazyRow(
                    modifier = Modifier.bleedHorizontally(18.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(setups, key = { it.id }) { setup ->
                        PresetCard(setup, wallpaper, screenRatio, accent, onApply = { vm.applyHomeSetup(setup.id) }, onDelete = { deleteTarget = setup })
                    }
                }
            }
            item { SectionFooter("Geser ke samping untuk melihat semua preset. Menerapkan preset mengganti tata letak, ikon, dan tampilan, tetapi wallpaper tetap yang sekarang.") }
        }
    }
}

private val PhoneShape = ContinuousRoundedShape(30.dp)

@Composable
private fun PresetCard(
    setup: HomeSetupStore.Setup,
    wallpaper: ImageBitmap?,
    screenRatio: Float,
    accent: AccentColors,
    onApply: () -> Unit,
    onDelete: () -> Unit,
) {
    SettingsCard(Modifier.width(212.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PresetPhoto(setup, wallpaper, screenRatio)
            Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(setup.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${setup.layout.pages.size} halaman • ${setup.layout.dock.size} dock • ${setup.layout.grid.columns}×${setup.layout.grid.rows}" +
                        if (setup.isFull) "" else " • layout saja",
                    color = SettingsStyle.SecondaryText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentButton("Terapkan", accent, enabled = true, icon = false, modifier = Modifier.weight(1f), onClick = onApply)
                Box(
                    Modifier.size(44.dp).glass(CircleShape).clip(CircleShape).clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Delete, "Hapus preset", tint = SettingsStyle.Destructive, modifier = Modifier.size(20.dp)) }
            }
        }
    }
}

/** The real Home screenshot of the preset over the CURRENT wallpaper; older presets show their old thumbnail. */
@Composable
private fun PresetPhoto(setup: HomeSetupStore.Setup, wallpaper: ImageBitmap?, screenRatio: Float) {
    val shot by produceState<ImageBitmap?>(null, setup.overlayPath, setup.savedAt) {
        value = withContext(Dispatchers.IO) { setup.overlayPath?.let { runCatching { BitmapFactory.decodeFile(it)?.asImageBitmap() }.getOrNull() } }
    }
    val legacy by produceState<ImageBitmap?>(null, setup.previewPath, setup.savedAt) {
        value = withContext(Dispatchers.IO) { setup.previewPath?.let { runCatching { BitmapFactory.decodeFile(it)?.asImageBitmap() }.getOrNull() } }
    }
    val shape = ContinuousRoundedShape(24.dp)
    Box(
        Modifier.fillMaxWidth().aspectRatio(screenRatio).clip(shape).shapeBorder(1.5.dp, Color.White.copy(alpha = 0.25f), shape),
        contentAlignment = Alignment.Center,
    ) {
        val real = shot
        val old = legacy
        when {
            real != null -> {
                WallpaperLayer(wallpaper, Modifier.fillMaxSize())
                Image(real, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            }
            old != null -> {
                Image(old, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Text(
                    "Simpan ulang untuk foto asli", color = Color.White, fontSize = 11.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            else -> Text("Belum ada foto", color = SettingsStyle.SecondaryText, fontSize = 13.sp)
        }
    }
}

@Composable
private fun WallpaperLayer(wallpaper: ImageBitmap?, modifier: Modifier) {
    if (wallpaper != null) {
        Image(wallpaper, null, modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(Brush.verticalGradient(listOf(Color(0xFF26324D), Color(0xFF0D1018)))))
    }
}

@Composable
private fun NameField(value: String, cursor: Color, onChange: (String) -> Unit) {
    BasicTextField(
        value = value,
        onValueChange = { onChange(it.take(40)) },
        singleLine = true,
        textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
        cursorBrush = SolidColor(cursor),
        modifier = Modifier.fillMaxWidth().height(50.dp).glass(CircleShape).padding(horizontal = 20.dp),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().height(50.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text("Nama preset, contoh: iOS dark", color = SettingsStyle.SecondaryText, fontSize = 16.sp)
                inner()
            }
        },
    )
}

/** Pill button filled with the wallpaper's accent (never a fixed color). */
@Composable
private fun AccentButton(
    text: String,
    accent: AccentColors,
    enabled: Boolean,
    icon: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val fill = if (enabled) {
        Brush.horizontalGradient(listOf(accent.primary, lerp(accent.primary, Color.White, 0.22f)))
    } else {
        SolidColor(Color.White.copy(alpha = 0.14f))
    }
    val content = if (enabled) accent.onPrimary else Color.White.copy(alpha = 0.45f)
    Row(
        modifier.height(46.dp).clip(CircleShape).background(fill).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon) { Icon(Icons.Rounded.Save, null, tint = content, modifier = Modifier.size(19.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, color = content, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Lets a row scroll to the screen edges even though the page has side padding. */
private fun Modifier.bleedHorizontally(padding: androidx.compose.ui.unit.Dp): Modifier = layout { measurable, constraints ->
    val extra = padding.roundToPx() * 2
    val width = constraints.maxWidth + extra
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}
