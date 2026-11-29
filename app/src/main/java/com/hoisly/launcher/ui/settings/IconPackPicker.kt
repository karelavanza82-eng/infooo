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
private fun scanIconPacks(context: Context): Flow<InstalledPack> = flow {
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

private val Aurora = listOf(Color(0xFF6EE7FF), Color(0xFFB388FF), Color(0xFFFF8AD8), Color(0xFF6EE7FF))

private fun auroraBrush(shift: Float): Brush = Brush.linearGradient(
    colors = Aurora,
    start = Offset(shift * 900f - 450f, 0f),
    end = Offset(shift * 900f + 450f, 500f),
    tileMode = TileMode.Mirror,
)

/**
 * Full-screen icon pack picker: the three bundled iOS looks (Light, Dark, Liquid Glass) and the
 * installed packs, as animated cards that each preview real apps in their pack. [selected] is
 * null for Hoisly's default, a bundled [IosIconPack.Variant.id] or an installed pack's package.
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
    val transition = rememberInfiniteTransition(label = "iconPackAurora")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing)),
        label = "shift",
    )
    val bundled = remember { listOf<String?>(null) + IosIconPack.Variant.entries.map { it.id } }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF07080D), Color(0xFF15102B), Color(0xFF07080D)))),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 88.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { PickerHeader(shift) }
                item { SectionLabel("BAWAAN HOISLY") }
                itemsIndexed(bundled, key = { _, id -> id ?: "default" }) { index, id ->
                    val variant = IosIconPack.Variant.fromId(id)
                    PackCard(
                        index = index,
                        pack = id,
                        title = variant?.title ?: "Hoisly Default",
                        subtitle = variant?.subtitle ?: "Ikon iOS 26 mengikuti Appearance di pengaturan",
                        badge = null,
                        apps = apps,
                        selected = selected == id,
                        shift = shift,
                        onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSelect(id) },
                    )
                }
                item { SectionLabel("TERPASANG DI HP") }
                if (packs.isEmpty()) {
                    if (scanning) {
                        itemsIndexed(listOf(0, 1)) { _, _ -> SkeletonCard(shift) }
                    } else {
                        item {
                            Text(
                                "Belum ada icon pack yang cocok. Pasang icon pack yang punya appfilter.xml (format ADW/Nova).",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
                itemsIndexed(packs, key = { _, pack -> pack.pkg }) { index, pack ->
                    val count by produceState<Int?>(null, pack.pkg) { value = loader.packIconCount(pack.pkg) }
                    PackCard(
                        index = index + bundled.size,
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
                        shift = shift,
                        onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSelect(pack.pkg) },
                    )
                }
                if (scanning && packs.isNotEmpty()) {
                    item {
                        Text(
                            "Mencari icon pack lain…",
                            color = Color.White.copy(alpha = 0.45f),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun PickerHeader(shift: Float) {
    Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
        Text(
            "Icon Pack",
            style = TextStyle(brush = auroraBrush(shift), fontSize = 38.sp, fontWeight = FontWeight.Bold),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Pilih tampilan ikon. Pratinjau memakai aplikasi di HP kamu.",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 15.sp,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = Color.White.copy(alpha = 0.5f),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(start = 6.dp, top = 12.dp),
    )
}

@Composable
private fun SkeletonCard(shift: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.05f)),
                    start = Offset(shift * 1200f - 400f, 0f),
                    end = Offset(shift * 1200f, 100f),
                    tileMode = TileMode.Mirror,
                ),
            ),
    )
}

@Composable
private fun PackCard(
    index: Int,
    pack: String?,
    title: String,
    subtitle: String,
    badge: ImageBitmap?,
    apps: List<AppInfo>,
    selected: Boolean,
    shift: Float,
    onClick: () -> Unit,
) {
    // Entrance: cards rise and fade in one after another.
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((index * 70L).coerceAtMost(500L))
        appear.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.97f
            selected -> 1.015f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "cardScale",
    )
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val s = scale * (0.94f + 0.06f * appear.value)
                alpha = appear.value.coerceIn(0f, 1f)
                translationY = (1f - appear.value) * 56f
                scaleX = s
                scaleY = s
            }
            .clip(shape)
            .background(Color.White.copy(alpha = if (selected) 0.12f else 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
            .then(if (selected) Modifier.border(2.dp, auroraBrush(shift), shape) else Modifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(auroraBrush(shift)),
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
                Text(subtitle, color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp, maxLines = 2)
            }
            AnimatedVisibility(
                visible = selected,
                enter = scaleIn(spring(dampingRatio = 0.4f, stiffness = 400f)) + fadeIn(),
            ) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(auroraBrush(shift)),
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

/** One app drawn in [pack] (null: Hoisly's default), popping in when its bitmap is ready. */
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
    val liquid = IosIconPack.Variant.fromId(pack) == IosIconPack.Variant.Liquid
    val corner = LocalSettingsState.current.iconCorner
    val style = LocalGlassStyle.current
    CompositionLocalProvider(LocalGlassStyle provides if (liquid) style.copy(mode = GlassMode.Liquid) else style) {
        Spacer(
            Modifier
                .size(PREVIEW_SIZE)
                .graphicsLayer {
                    val s = 0.55f + 0.45f * pop.value
                    scaleX = s
                    scaleY = s
                    alpha = pop.value.coerceIn(0f, 1f)
                }
                .then(if (liquid) Modifier.glass(IconShape(corner), profile = GlassProfile.Tile) else Modifier)
                .drawBehind {
                    val bitmap = image ?: return@drawBehind
                    drawImage(bitmap, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
                },
        )
    }
}

private val PREVIEW_SIZE = 56.dp
