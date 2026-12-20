package com.hoisly.launcher.ui.settings

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import com.hoisly.launcher.data.AppInfo
import com.hoisly.launcher.settings.LocalSettingsState
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.glass
import com.hoisly.launcher.ui.icon.IosIconPack
import com.hoisly.launcher.ui.icon.LocalIconLoader
import com.hoisly.launcher.ui.shape.IconShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.yield
import kotlin.math.roundToInt

/** An installed third-party icon pack found by [scanIconPacks]. */
internal data class InstalledPack(val pkg: String, val label: String, val icon: ImageBitmap?)

/** Intent actions launchers use to discover icon packs: asking the system for these is instant. */
private val PACK_ACTIONS = listOf(
    "org.adw.launcher.THEMES",
    "org.adw.launcher.icons.ACTION_PICK_ICON",
    "com.novalauncher.THEME",
    "com.anddoes.launcher.THEME",
    "com.gau.go.launcherex.theme",
    "com.dlto.atom.launcher.THEME",
    "com.fede.launcher.THEME_ICONPACK",
    "net.oneplus.launcher.icons.ACTION_PICK_ICON",
    "com.lge.launcher2.THEME",
    "home.solo.launcher.free.THEMES",
)

private fun hasAppFilter(context: Context, pkg: String): Boolean = runCatching {
    val packContext = context.createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY)
    packContext.resources.getIdentifier("appfilter", "xml", pkg) != 0 ||
        packContext.assets.list("")?.contains("appfilter.xml") == true
}.getOrDefault(false)

private fun describePack(context: Context, pkg: String): InstalledPack? = runCatching {
    val pm = context.packageManager
    val label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    val icon = runCatching { pm.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
    InstalledPack(pkg, label, icon)
}.getOrNull()

/**
 * Finds installed icon packs without blocking the UI. The fast pass asks the system which apps
 * answer the launcher-theme intents (a few milliseconds); the slow pass looks at the remaining
 * user apps in the background. Everything runs off the main thread and packs appear one by one.
 * (The old picker opened a package context for every installed app on the main thread, which
 * is why tapping "icon pack" froze for seconds.)
 */
internal fun scanIconPacks(context: Context): Flow<InstalledPack> = flow {
    val pm = context.packageManager
    val seen = HashSet<String>()
    seen += context.packageName
    for (action in PACK_ACTIONS) {
        @Suppress("DEPRECATION")
        val found = runCatching { pm.queryIntentActivities(Intent(action), 0) }.getOrDefault(emptyList())
        for (match in found) {
            val pkg = match.activityInfo?.packageName ?: continue
            if (seen.add(pkg) && hasAppFilter(context, pkg)) describePack(context, pkg)?.let { emit(it) }
        }
    }
    @Suppress("DEPRECATION")
    val all = runCatching { pm.getInstalledApplications(0) }.getOrDefault(emptyList())
    for (info in all) {
        if (info.flags and ApplicationInfo.FLAG_SYSTEM != 0) continue
        if (!seen.add(info.packageName)) continue
        if (hasAppFilter(context, info.packageName)) describePack(context, info.packageName)?.let { emit(it) }
        yield()
    }
}.flowOn(Dispatchers.Default)

/**
 * Full-screen icon pack picker: Hoisly's single white glass look and the installed packs, as
 * liquid-glass cards over the user's wallpaper. All text is one colour (white). [selected] is
 * null for the app's own icons, [IosIconPack.Variant.id] for the bundled look or an installed
 * pack's package.
 */
@Composable
internal fun IconPackPicker(
    selected: String?,
    apps: List<AppInfo>,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val loader = LocalIconLoader.current
    val haptic = LocalHapticFeedback.current
    val packs = remember { mutableStateListOf<InstalledPack>() }
    var scanning by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        scanIconPacks(context).collect { packs.add(it) }
        packs.sortBy { it.label.lowercase() }
        scanning = false
    }
    val white = IosIconPack.Variant.White
    val style = LocalGlassStyle.current

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalGlassStyle provides style.copy(mode = GlassMode.Liquid)) {
            // Only a light dim: the wallpaper and the glass cards carry the look.
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f))) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 88.dp, bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { PickerHeader() }
                    item { SectionLabel("HOISLY") }
                    item {
                        PackCard(
                            pack = white.id,
                            title = white.title,
                            subtitle = white.subtitle,
                            badge = null,
                            apps = apps,
                            selected = IosIconPack.Variant.fromId(selected) == white,
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSelect(white.id) },
                        )
                    }
                    item {
                        val frosted = IosIconPack.Variant.Frosted
                        PackCard(
                            pack = frosted.id,
                            title = frosted.title,
                            subtitle = frosted.subtitle,
                            badge = null,
                            apps = apps,
                            selected = IosIconPack.Variant.fromId(selected) == frosted,
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSelect(frosted.id) },
                        )
                    }
                    item { SectionLabel("LUCU & KEREN") }
                    com.hoisly.launcher.ui.icon.CuteIconPack.Theme.values().forEach { theme ->
                        item {
                            PackCard(
                                pack = theme.id,
                                title = theme.title,
                                subtitle = theme.subtitle,
                                badge = null,
                                apps = apps,
                                selected = selected == theme.id,
                                onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSelect(theme.id) },
                            )
                        }
                    }
                    item { SectionLabel("TERPASANG DI HP") }
                    if (packs.isEmpty()) {
                        item {
                            Text(
                                if (scanning) "Mencari icon pack…"
                                else "Belum ada icon pack yang cocok. Pasang icon pack yang punya appfilter.xml (format ADW/Nova).",
                                color = Color.White,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                            )
                        }
                    }
                    itemsIndexed(packs, key = { _, pack -> pack.pkg }) { _, pack ->
                        val count by produceState<Int?>(null, pack.pkg) { value = loader.packIconCount(pack.pkg) }
                        PackCard(
                            pack = pack.pkg,
                            title = pack.label,
                            subtitle = when (count) {
                                null -> "Membaca ikon…"
                                0 -> "Tidak terbaca: appfilter.xml pack ini tidak bisa dibuka"
                                else -> "$count ikon"
                            },
                            badge = pack.icon,
                            apps = apps,
                            selected = selected == pack.pkg,
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSelect(pack.pkg) },
                        )
                    }
                    if (selected != null) {
                        item {
                            Text(
                                "Pakai ikon asli aplikasi",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .glass(RoundedCornerShape(50), profile = GlassProfile.Button)
                                    .clickable { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSelect(null) }
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(16.dp)
                        .size(44.dp)
                        .glass(CircleShape, profile = GlassProfile.Button)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun PickerHeader() {
    Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
        Text("Icon Pack", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "Pilih tampilan ikon. Pratinjau memakai aplikasi di HP kamu.",
            color = Color.White,
            fontSize = 15.sp,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(start = 6.dp, top = 12.dp),
    )
}

@Composable
private fun PackCard(
    pack: String?,
    title: String,
    subtitle: String,
    badge: ImageBitmap?,
    apps: List<AppInfo>,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "cardScale",
    )
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .glass(RoundedCornerShape(28.dp), profile = GlassProfile.Panel)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .glass(RoundedCornerShape(14.dp), profile = GlassProfile.Tile),
                contentAlignment = Alignment.Center,
            ) {
                if (badge != null) {
                    Image(badge, contentDescription = null, modifier = Modifier.size(44.dp))
                } else {
                    Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(subtitle, color = Color.White, fontSize = 12.sp, maxLines = 2)
            }
            if (selected) {
                Box(
                    Modifier
                        .size(30.dp)
                        .glass(CircleShape, profile = GlassProfile.SmallButton),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Dipilih", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            apps.take(4).forEachIndexed { i, app -> PreviewIcon(app, pack, i) }
        }
    }
}

/** One app drawn in [pack], popping in when its bitmap is ready. */
@Composable
private fun PreviewIcon(app: AppInfo, pack: String?, order: Int) {
    val loader = LocalIconLoader.current
    val px = with(LocalDensity.current) { PREVIEW_SIZE.roundToPx() }
    // Reads snapshot state, so the preview retries once the loader knows its style.
    val ready = loader.cacheKey(app, px)
    val image by produceState<ImageBitmap?>(null, ready, pack) { value = loader.loadForPack(app, px, pack) }
    val pop = remember { Animatable(0f) }
    LaunchedEffect(image != null) {
        if (image != null) {
            delay(order * 60L)
            pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 300f))
        }
    }
    val variant = IosIconPack.Variant.fromId(pack)
    val white = variant == IosIconPack.Variant.White
    val frosted = variant == IosIconPack.Variant.Frosted
    val wallpaperTint = loader.wallpaperColor?.let { Color(it).copy(alpha = 0.42f) } ?: Color.White.copy(alpha = 0.22f)
    val corner = LocalSettingsState.current.iconCorner
    Spacer(
        Modifier
            .size(PREVIEW_SIZE)
            .graphicsLayer {
                val s = 0.55f + 0.45f * pop.value
                scaleX = s
                scaleY = s
                alpha = pop.value.coerceIn(0f, 1f)
            }
            // The white pack's tile is see-through liquid glass; other packs draw their own art.
            .then(
                when {
                    white -> Modifier.glass(IconShape(corner), profile = GlassProfile.Tile)
                    frosted -> Modifier.glass(IconShape(corner), tint = wallpaperTint, profile = GlassProfile.Tile)
                    else -> Modifier
                },
            )
            .drawBehind {
                val bitmap = image ?: return@drawBehind
                drawImage(bitmap, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
            },
    )
}

private val PREVIEW_SIZE = 56.dp
