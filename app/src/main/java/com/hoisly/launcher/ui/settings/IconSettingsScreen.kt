package com.hoisly.launcher.ui.settings

import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import android.content.pm.PackageManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.R
import com.hoisly.launcher.island.IslandAccess
import com.hoisly.launcher.island.CustomBadgeStore
import com.hoisly.launcher.settings.IconArea
import com.hoisly.launcher.settings.SettingsState
import com.hoisly.launcher.ui.icon.ICON_TINT_PALETTE
import com.hoisly.launcher.ui.icon.IconAppearance
import com.hoisly.launcher.ui.icon.IosIconPack
import com.hoisly.launcher.ui.icon.LocalIconLoader

private val Defaults = SettingsState()

@Composable
fun IconSettingsScreen(vm: SettingsViewModel, actions: SettingsActions, onOpenArea: (IconArea) -> Unit, onBack: () -> Unit) {
    val settings by vm.settings.state.collectAsStateWithLifecycle()
    val grants by IslandAccess.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showIconPackPicker by remember { mutableStateOf(false) }
    var showCustomBadgeEditor by remember { mutableStateOf(false) }
    val installedApps by vm.repository.apps.collectAsStateWithLifecycle()
    val customBadgeCounts by CustomBadgeStore.counts.collectAsStateWithLifecycle()
    // Settings search ("icon pack"): land straight on the picker.
    val deepLink = SettingsDeepLink.pending
    LaunchedEffect(deepLink) { if (SettingsDeepLink.consume(SettingsDeepLink.ICON_PACK)) showIconPackPicker = true }
    // Local values while dragging; persisted when the finger is lifted.
    var scale by remember(settings.iconScale) { mutableFloatStateOf(settings.iconScale) }
    var corner by remember(settings.iconCorner) { mutableFloatStateOf(settings.iconCorner) }
    var saturation by remember(settings.iconTintSaturation) { mutableFloatStateOf(settings.iconTintSaturation) }
    var packHue by remember(settings.packHue) { mutableFloatStateOf(settings.packHue) }
    var packSat by remember(settings.packSaturation) { mutableFloatStateOf(settings.packSaturation) }
    var packBright by remember(settings.packBrightness) { mutableFloatStateOf(settings.packBrightness) }
    var packAmount by remember(settings.packTintAmount) { mutableFloatStateOf(settings.packTintAmount) }
    val apps = sampleApps(vm, 3)
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = page != null) { page = null }

    SettingsPage(
        title = when (page) { "size" -> "Ukuran & label"; "pack" -> "Icon pack"; "areas" -> "Ikon per area"; "badges" -> "Badge notifikasi"; "look" -> "Tampilan & warna ikon"; else -> stringResource(R.string.row_icons) },
        onBack = { if (page != null) page = null else onBack() },
        action = {
            ResetAction {
                vm.settings.update {
                    it.copy(
                        iconScale = Defaults.iconScale,
                        iconCorner = Defaults.iconCorner,
                        showLabels = Defaults.showLabels,
                        iconAppearance = Defaults.iconAppearance,
                        iconPackPackage = Defaults.iconPackPackage,
                        iconTintFromWallpaper = Defaults.iconTintFromWallpaper,
                        iconTintColor = Defaults.iconTintColor,
                        iconTintSaturation = Defaults.iconTintSaturation,
                        packHue = Defaults.packHue,
                        packSaturation = Defaults.packSaturation,
                        packBrightness = Defaults.packBrightness,
                        packTintColor = Defaults.packTintColor,
                        packTintAmount = Defaults.packTintAmount,
                        packAuto = Defaults.packAuto,
                        tintCustomIcons = Defaults.tintCustomIcons,
                        iconEdge = Defaults.iconEdge,
                    )
                }
            }
        },
    ) {
        if (page == null) item {
            SettingsCard {
                NavRow(Icons.Rounded.FormatSize, "Ukuran & label", onClick = { page = "size" })
                NavRow(Icons.Rounded.Wallpaper, "Icon pack", onClick = { page = "pack" })
                NavRow(Icons.Rounded.Apps, "Ikon per area", onClick = { page = "areas" })
                NavRow(Icons.Rounded.Notifications, "Badge notifikasi", onClick = { page = "badges" })
                NavRow(Icons.Rounded.Palette, "Tampilan & warna ikon", onClick = { page = "look" })
            }
        }
        if (page == "size") {
        item { SettingsCard { IconPreviewRow(apps, settings, scale, corner) } }
        item { Spacer(Modifier.height(16.dp)) }
        item {
            SettingsCard {
                SliderRow(
                    title = stringResource(R.string.icons_size),
                    value = scale,
                    valueText = percent(scale),
                    onValueChange = { scale = it },
                    onValueChangeFinished = {
                        // Home, dock and folders may carry their own size; the general slider
                        // must win, otherwise it looks like the setting "doesn't change".
                        vm.settings.update {
                            it.copy(
                                iconScale = scale,
                                homeStyle = it.homeStyle.copy(iconScale = null),
                                dockStyle = it.dockStyle.copy(iconScale = null),
                                folderStyle = it.folderStyle.copy(iconScale = null),
                            )
                        }
                    },
                    valueRange = SettingsState.MIN_ICON_SCALE..SettingsState.MAX_ICON_SCALE,
                )
                SliderRow(
                    title = stringResource(R.string.icons_corner),
                    value = corner,
                    valueText = percent(corner / SettingsState.MAX_ICON_CORNER),
                    onValueChange = { corner = it },
                    onValueChangeFinished = { vm.settings.update { it.copy(iconCorner = corner) } },
                    valueRange = 0f..SettingsState.MAX_ICON_CORNER,
                )
                SwitchRow(stringResource(R.string.icons_edge), settings.iconEdge, onCheckedChange = { value ->
                    vm.settings.update { it.copy(iconEdge = value) }
                })
                SwitchRow(stringResource(R.string.icons_labels), settings.showLabels, onCheckedChange = { value ->
                    vm.settings.update { it.copy(showLabels = value) }
                })
            }
        }
        item { SectionFooter(stringResource(R.string.icons_footer)) }
        if (scale > 1.25f) {
            item {
                SectionFooter("Ukuran di atas 125% dibatasi lebar kolom dan tinggi baris grid. Untuk ikon sampai 300%, kurangi jumlah kolom di Pengaturan Grid.")
            }
        }
        }
        if (page == "pack") {
        item {
            SettingsCard {
                NavRow(
                    Icons.Rounded.Wallpaper,
                    "Icon pack",
                    onClick = { showIconPackPicker = true },
                    value = iconPackName(context, settings.iconPackPackage),
                )
            }
        }
        // Colour of icons from an installed icon pack (APK): the pack's own art is fixed, so it is recoloured here.
        if (settings.iconPackPackage != null && IosIconPack.Variant.fromId(settings.iconPackPackage) == null) {
            item { SectionHeader("Warna icon pack") }
            item {
                SettingsCard {
                    SwitchRow("Otomatis", settings.packAuto, onCheckedChange = { value ->
                        vm.settings.update { it.copy(packAuto = value) }
                    })
                }
            }
            item {
                SectionFooter("Warna icon mengikuti wallpaper secara real time, seperti kaca frosted. Tanpa pengaturan warna manual.")
            }
        }
        }
        if (page == "areas") {
        item { SectionHeader(stringResource(R.string.icons_section_areas)) }
        item { SettingsCard { AreaIconRows(settings, onOpenArea) } }
        }
        if (page == "badges") {
        item { SectionHeader(stringResource(R.string.badges_section)) }
        item {
            SettingsCard {
                BadgeRows(
                    settings.badges, grants, actions,
                    color = settings.badgeColor,
                    onColor = { c -> vm.settings.update { it.copy(badgeColor = c) } },
                    onEditCustom = { showCustomBadgeEditor = true },
                ) { style -> vm.settings.update { it.copy(badges = style) } }
            }
        }
        }
        if (page == "look") {
        item { SettingsCard { IconPreviewRow(apps, settings, scale, corner) } }
        item { SectionHeader(stringResource(R.string.icons_section_appearance)) }
        item {
            SettingsCard {
                IconAppearanceRows(settings.iconAppearance) { appearance ->
                    vm.settings.update { it.copy(iconAppearance = appearance) }
                }
                // Only offered when there is something to opt out: custom icons and a restyling appearance.
                if (settings.customIcons.isNotEmpty() && settings.iconAppearance != IconAppearance.Default) {
                    SwitchRow(stringResource(R.string.icons_tint_custom), settings.tintCustomIcons, onCheckedChange = { value ->
                        vm.settings.update { it.copy(tintCustomIcons = value) }
                    })
                }
            }
        }
        if (settings.iconAppearance == IconAppearance.Tinted) {
            item { SectionHeader(stringResource(R.string.icons_section_tint)) }
            item {
                SettingsCard {
                    TintSwatches(
                        fromWallpaper = settings.iconTintFromWallpaper,
                        color = settings.iconTintColor,
                        onWallpaper = { vm.settings.update { it.copy(iconTintFromWallpaper = true) } },
                        onColor = { color -> vm.settings.update { it.copy(iconTintFromWallpaper = false, iconTintColor = color) } },
                    )
                    SliderRow(
                        title = stringResource(R.string.icons_tint_saturation),
                        value = saturation,
                        valueText = percent(saturation),
                        onValueChange = { saturation = it },
                        onValueChangeFinished = { vm.settings.update { it.copy(iconTintSaturation = saturation) } },
                        valueRange = 0f..1f,
                    )
                }
            }
        }
        }
    }
    if (showIconPackPicker) {
        IconPackPicker(
            selected = settings.iconPackPackage,
            apps = sampleApps(vm, 4),
            onSelect = { id -> vm.settings.update { it.copy(iconPackPackage = id) } },
            onDismiss = { showIconPackPicker = false },
        )
    }
    if (showCustomBadgeEditor) {
        AlertDialog(
            onDismissRequest = { showCustomBadgeEditor = false },
            title = { Text("Custom notification badges") },
            text = {
                Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                    Text("Atur angka untuk setiap aplikasi. Kosongkan kolom untuk kembali memakai jumlah notifikasi asli.", color = Color.White.copy(alpha = 0.72f))
                    Spacer(Modifier.height(12.dp))
                    installedApps.distinctBy { it.badgeKey }.sortedBy { it.label.lowercase() }.forEach { app ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(app.label, color = Color.White)
                                Text(app.packageName, color = Color.White.copy(alpha = 0.52f), style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
                            }
                            OutlinedTextField(
                                value = customBadgeCounts[app.badgeKey]?.toString().orEmpty(),
                                onValueChange = { raw ->
                                    val digits = raw.filter(Char::isDigit).take(9)
                                    CustomBadgeStore.set(context, app.badgeKey, digits.toLongOrNull())
                                },
                                modifier = Modifier.width(112.dp),
                                singleLine = true,
                                placeholder = { Text("Auto") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCustomBadgeEditor = false }) { Text("Selesai") } },
        )
    }

}

/** Name of the selected pack for the row: a bundled look, an installed pack's label or the default. */
private fun iconPackName(context: android.content.Context, pack: String?): String {
    if (pack == null) return "Hoisly default"
    IosIconPack.Variant.fromId(pack)?.let { return it.title }
    return runCatching {
        context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pack, 0)).toString()
    }.getOrDefault(pack)
}

/** "From wallpaper" followed by the palette; the selected one has a ring. Swatches show the vivid hue. */
@Composable
private fun TintSwatches(fromWallpaper: Boolean, color: Int, onWallpaper: () -> Unit, onColor: (Int) -> Unit) {
    val wallpaperHue = LocalIconLoader.current.wallpaperTint(saturation = 1f)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val wallpaperLabel = stringResource(R.string.icons_tint_wallpaper)
        Swatch(wallpaperHue?.let(::Color) ?: SettingsStyle.SecondaryText, fromWallpaper, wallpaperLabel, onWallpaper) {
            Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = Color.Black.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
        }
        ICON_TINT_PALETTE.forEach { swatch ->
            Swatch(Color(swatch), !fromWallpaper && color == swatch, null, onClick = { onColor(swatch) })
        }
    }
}

/** "No tint" followed by the palette; the selected colour has a ring. */
@Composable
private fun PackTintSwatches(color: Int, active: Boolean, onNone: () -> Unit, onColor: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Swatch(Color.DarkGray, !active, "Tanpa warna", onNone) {
            Text("✕", color = Color.White)
        }
        ICON_TINT_PALETTE.forEach { swatch ->
            Swatch(Color(swatch), active && color == swatch, null, onClick = { onColor(swatch) })
        }
    }
}

@Composable
private fun Swatch(
    color: Color,
    selected: Boolean,
    description: String?,
    onClick: () -> Unit,
    content: @Composable () -> Unit = {},
) {
    Box(
        Modifier
            .size(SWATCH_SIZE)
            .border(2.dp, if (selected) Color.White else Color.Transparent, CircleShape)
            .padding(4.dp)
            .clip(CircleShape)
            .background(color)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
                if (description != null) contentDescription = description
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

private val SWATCH_SIZE = 32.dp
