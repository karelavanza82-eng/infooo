package com.hoisly.launcher.ui.settings

import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.R
import com.hoisly.launcher.settings.PageTransition
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import com.hoisly.launcher.ui.onboarding.AppLogo
import com.hoisly.launcher.ui.onboarding.finishSetupItems
import com.hoisly.launcher.ui.onboarding.setupState
import com.hoisly.launcher.ui.performance.loopingFloat
import com.hoisly.launcher.ui.theme.Tokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun pick(indo: Boolean, id: String, en: String) = if (indo) id else en

/**
 * Settings home as an animated "bento" board instead of one long list: a living hero card,
 * big gradient tiles in a grid, a horizontal carousel for appearance, and compact info tiles.
 * Every tile springs in with a stagger and squashes when pressed.
 */
@Composable
fun MainSettingsScreen(vm: SettingsViewModel, actions: SettingsActions, navigate: (SettingsRoute) -> Unit) {
    val settings by vm.settings.state.collectAsStateWithLifecycle()
    val layout by vm.layout.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val context = LocalContext.current
    val indo = locale.language == "in" || locale.language == "id"
    val unfinished = finishSetupItems(actions.setupState()).size
    val T = SettingsStyle.Tile
    var query by remember { mutableStateOf("") }
    val entries = settingsSearchEntries(indo, context, navigate, T)
    val results = filterSettingsEntries(entries, query)

    SettingsPage(title = stringResource(R.string.settings_title), onBack = null) {
        // Search: type a word and jump straight to the setting, no more scrolling through every menu.
        item { SettingsSearchField(query, indo, onChange = { query = it }) }
        if (query.isNotBlank()) {
            if (results.isEmpty()) {
                item {
                    Text(
                        pick(indo, "Tidak ada pengaturan yang cocok dengan \"${query.trim()}\"", "No settings match \"${query.trim()}\""),
                        color = Color.White.copy(alpha = .7f), fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 18.dp),
                    )
                }
            } else {
                results.forEachIndexed { index, e ->
                    item(key = "search_$index") { SettingsMenuRow(e.icon, e.title, e.subtitle, e.tint, e.onClick) }
                }
            }
            return@SettingsPage
        }
        item { Spacer(Modifier.height(12.dp)) }
        item { HeroCard(actions.isDefaultHome, onClick = actions::requestDefaultHome) }
        // Donation card right under the hero, where everybody sees it.
        item { Spacer(Modifier.height(12.dp)) }
        item { CoffeeCard(indo) }
        if (unfinished > 0) {
            item { Spacer(Modifier.height(12.dp)) }
            item { FinishSetupBanner(unfinished) { navigate(SettingsRoute.FinishSetup) } }
        }

        item { SimpleSettingsHeader(pick(indo, "Utama", "Main")) }
        item { SettingsMenuRow(Icons.Rounded.ViewCarousel, "Dynamic Island", pick(indo, "Aktivitas langsung dan kapsul", "Live activities and capsule"), T.Purple) {
            context.startActivity(Intent().setClassName(context, "com.akira.island.ui.MainActivity"))
        } }
        item { SettingsMenuRow(Icons.Rounded.Tune, pick(indo, "Pusat Kontrol", "Control Center"), pick(indo, "Panel kontrol, media, dan notifikasi", "Controls, media and notifications"), T.Cyan) {
            context.startActivity(Intent().setClassName(context, "com.hoisly.launcher.controlcenter.ControlCenterSetupActivity"))
        } }
        item { SettingsMenuRow(Icons.Rounded.GridView, pick(indo, "Tata letak Pusat Kontrol", "Control Center layout"), pick(indo, "Atur susunan tombol", "Arrange control tiles"), T.Cyan) {
            context.startActivity(Intent().setClassName(context, "com.hoisly.launcher.controlcenter.CcLayoutPickerActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } }
        item { SettingsMenuRow(Icons.Rounded.Tune, pick(indo, "Strip & Recent Apps", "Strips & Recent Apps"), pick(indo, "Atur strip Control Center dan aplikasi terbaru", "Configure Control Center and Recent Apps strips"), T.Teal) { navigate(SettingsRoute.ControlCenter) } }
        item { SettingsMenuRow(Icons.Rounded.Lock, "Lock Screen", pick(indo, "Wallpaper, jam, widget, dan PIN", "Wallpaper, clock, widgets and PIN"), T.Indigo) { navigate(SettingsRoute.LockScreen) } }
        item { SettingsMenuRow(Icons.Rounded.Notifications, "Notification Center", pick(indo, "Panel notifikasi tarik ke bawah, terpisah dari Lock Screen", "Pull-down notification panel, separate from Lock Screen"), T.Indigo) { navigate(SettingsRoute.NotificationCenter) } }
        item { SettingsMenuRow(Icons.Rounded.Keyboard, pick(indo, "Keyboard", "Keyboard"), pick(indo, "Pengaturan Hoisly Keyboard", "Hoisly Keyboard settings"), T.Blue) { navigate(SettingsRoute.Keyboard) } }
        item { KeyboardThemeCard(indo); Spacer(Modifier.height(9.dp)) }
        item { SettingsMenuRow(Icons.Rounded.Backup, stringResource(R.string.backup_title), pick(indo, "Simpan dan pulihkan pengaturan", "Save and restore settings"), T.Green) { navigate(SettingsRoute.Backup) } }
        item { SettingsMenuRow(Icons.Rounded.Save, "Preset Hoisly", pick(indo, "Simpan dan terapkan tampilan lengkap sekali tap", "Save and apply a full look in one tap"), T.Orange) { navigate(SettingsRoute.HomeSetups) } }

        item { SimpleSettingsHeader(pick(indo, "Layar Utama", "Home Screen")) }
        item { SettingsMenuRow(Icons.Rounded.Dock, stringResource(R.string.row_home_screen), pick(indo, "Dock, halaman, dan tampilan layar utama", "Dock, pages and home screen appearance"), T.Purple) { navigate(SettingsRoute.HomeScreen) } }
        item { SettingsMenuRow(Icons.Rounded.GridView, stringResource(R.string.row_grid), (layout?.grid ?: vm.savedGrid()).toString(), T.Indigo) { navigate(SettingsRoute.Grid) } }
        item { SettingsMenuRow(Icons.Rounded.Apps, stringResource(R.string.row_icons), pick(indo, "Ikon aplikasi dan ukuran", "App icons and sizing"), T.Orange) { navigate(SettingsRoute.Icons) } }
        item { SettingsMenuRow(Icons.Rounded.Folder, stringResource(R.string.area_folders), pick(indo, "Tampilan dan perilaku folder", "Folder appearance and behavior"), T.Indigo) { navigate(SettingsRoute.Folders) } }
        item { SettingsMenuRow(Icons.Rounded.ViewModule, stringResource(R.string.library_title), pick(indo, "Atur App Library", "Configure App Library"), T.Blue) { navigate(SettingsRoute.AppLibrary) } }
        item { SettingsMenuRow(Icons.Rounded.WbSunny, stringResource(R.string.widget_weather), pick(indo, "Sumber dan tampilan cuaca", "Weather source and appearance"), T.Cyan) { navigate(SettingsRoute.Weather) } }

        item { SimpleSettingsHeader(pick(indo, "Tampilan & Efek", "Appearance & Effects")) }
        item { SettingsMenuRow(Icons.Rounded.BlurOn, stringResource(R.string.row_glass), pick(indo, "Liquid Glass, Frosted Glass, dan blur", "Liquid Glass, Frosted Glass and blur"), T.Teal) { navigate(SettingsRoute.Glass) } }
        item { SettingsMenuRow(Icons.Rounded.Palette, stringResource(R.string.row_dynamic_color), pick(indo, "Warna antarmuka", "Interface colors"), T.Pink) { vm.settings.setDynamicColor(!settings.dynamicColor) } }
        item { SettingsMenuRow(Icons.Rounded.SignalCellularAlt, stringResource(R.string.statusbar_title), pick(indo, "Ikon dan tampilan status bar", "Status bar icons and appearance"), T.Blue) { navigate(SettingsRoute.StatusBar) } }
        item { SettingsMenuRow(Icons.Rounded.Animation, stringResource(R.string.row_animations), pick(indo, "Animasi buka aplikasi dan layar", "App and screen animations"), T.Yellow) { navigate(SettingsRoute.Animations) } }
        item { SettingsMenuRow(Icons.Rounded.ViewCarousel, stringResource(R.string.row_transition), stringResource(settings.pageTransition.labelRes), T.Red) { navigate(SettingsRoute.Transition) } }

        item { SimpleSettingsHeader(pick(indo, "Perilaku & Personalisasi", "Behavior & Personalization")) }
        item { SettingsMenuRow(Icons.Rounded.Settings, stringResource(R.string.row_general), pick(indo, "Preferensi umum Hoisly", "General Hoisly preferences"), T.Gray) { navigate(SettingsRoute.General) } }
        item { SettingsMenuRow(Icons.Rounded.Apps, stringResource(R.string.gestures_home), pick(indo, "Gestur dan tindakan layar utama", "Home gestures and actions"), T.Green) { navigate(SettingsRoute.HomeBehavior) } }
        item { SettingsMenuRow(Icons.AutoMirrored.Rounded.ViewList, stringResource(R.string.row_context_menu), pick(indo, "Atur menu saat ikon ditekan lama", "Configure long-press menus"), T.Gray) { navigate(SettingsRoute.ContextMenu) } }
        item { SettingsMenuRow(Icons.Rounded.VisibilityOff, stringResource(R.string.row_hidden_apps), settings.hiddenApps.size.takeIf { it > 0 }?.let { "$it ${pick(indo, "aplikasi tersembunyi", "hidden apps")}" } ?: pick(indo, "Kelola aplikasi tersembunyi", "Manage hidden apps"), T.Gray) { navigate(SettingsRoute.HiddenApps) } }
        item { SettingsMenuRow(Icons.Rounded.Category, stringResource(R.string.row_change_icon), pick(indo, "Ubah ikon aplikasi", "Change app icons"), T.Blue) { navigate(SettingsRoute.AppIcons) } }
        item { SettingsMenuRow(Icons.Rounded.DriveFileRenameOutline, stringResource(R.string.row_change_name), pick(indo, "Ubah nama aplikasi", "Change app names"), T.Green) { navigate(SettingsRoute.AppNames) } }
        item { SettingsMenuRow(Icons.Rounded.Translate, stringResource(R.string.row_language), locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }, T.Teal) { navigate(SettingsRoute.Language) } }

        item { SimpleSettingsHeader(pick(indo, "Info & Pembaruan", "Info & Updates")) }
        item { Box(Modifier.padding(bottom = 10.dp)) { CheckUpdateTile(Modifier.fillMaxWidth(), index = 26) } }
        item { SettingsMenuRow(Icons.Rounded.Info, stringResource(R.string.row_about), pick(indo, "Pengembang, versi, dan kredit", "Developer, version and credits"), T.Purple) { navigate(SettingsRoute.About) } }
        item { SettingsMenuRow(Icons.Rounded.Gavel, stringResource(R.string.row_license), "GPL-3.0+", T.Orange) { navigate(SettingsRoute.License) } }
        item { SettingsMenuRow(Icons.Rounded.Science, "UI Lab", pick(indo, "Pengaturan eksperimen antarmuka", "Experimental interface settings"), T.Cyan) { navigate(SettingsRoute.Lab) } }
    }
}

@Composable
private fun SimpleSettingsHeader(title: String) {
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, top = 22.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(22.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = .72f)))
        Spacer(Modifier.width(12.dp))
        Text(title.uppercase(), color = Color.White.copy(alpha = .78f), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
    }
}

@Composable
private fun SettingsMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth().padding(bottom = 9.dp)
            .glass(shape, tint = Color.Black.copy(alpha = .19f), profile = GlassProfile.Tile)
            .clip(shape)
            .border(0.8.dp, Color.White.copy(alpha = .12f), shape)
            .bouncyClick(onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(tint.copy(alpha = .12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(23.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(subtitle, color = Color.White.copy(alpha = .68f), fontSize = 12.sp, maxLines = 1)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = .58f), modifier = Modifier.size(22.dp))
    }
}

/** Living header: a slowly drifting aurora gradient, floating light blobs and a breathing logo. */
@Composable
private fun HeroCard(isDefaultHome: Boolean, onClick: () -> Unit) {
    val flow by loopingFloat(0f, 1f, 7000, "flow")
    val breathe by loopingFloat(1f, 1.07f, 2400, "breathe")
    // Colourless: a slow white sheen drifts over the glass, the wallpaper stays the only colour.
    val colors = listOf(Color.White.copy(alpha = 0.20f), Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Transparent)
    val shape = RoundedCornerShape(34.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(228.dp)
            .entrance(0)
            .bouncyClick(onClick)
            .glass(shape, tint = Color.Black.copy(alpha = 0.10f), profile = GlassProfile.Panel)
            .clip(shape)
            .drawBehind {
                val shift = size.width * flow
                // Aurora drifts over the glass body, translucent so the wallpaper still shows through.
                drawRect(
                    Brush.linearGradient(
                        colors = colors,
                        start = Offset(shift, 0f),
                        end = Offset(shift + size.width, size.height),
                        tileMode = TileMode.Mirror,
                    ),
                    alpha = 1f,
                )
                val a = flow * 2f * PI.toFloat()
                drawCircle(
                    Color.White.copy(alpha = 0.14f),
                    radius = size.minDimension * 0.42f,
                    center = Offset(size.width * (0.82f + 0.08f * sin(a)), size.height * (0.22f + 0.10f * cos(a))),
                )
                drawCircle(
                    Color.White.copy(alpha = 0.10f),
                    radius = size.minDimension * 0.30f,
                    center = Offset(size.width * (0.12f + 0.07f * cos(a)), size.height * (0.92f + 0.05f * sin(a))),
                )
            }
            .border(1.dp, Color.White.copy(alpha = 0.28f), shape),
    ) {
        Row(
            Modifier.align(Alignment.CenterStart).padding(horizontal = 26.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.graphicsLayer { scaleX = breathe; scaleY = breathe }) { AppLogo(size = 96.dp) }
            Spacer(Modifier.width(20.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.app_name), color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(if (isDefaultHome) R.string.default_home_active else R.string.default_home_select),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.16f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
    }
}

/** "Finish setting up" banner with a pulsing red badge: the onboarding steps the user skipped. */
@Composable
private fun FinishSetupBanner(count: Int, onClick: () -> Unit) {
    val pulse by loopingFloat(1f, 1.22f, 850, "pulse")
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .entrance(1)
            .bouncyClick(onClick)
            .glass(shape, tint = Color.Black.copy(alpha = 0.14f), profile = GlassProfile.Tile)
            .clip(shape)
            .border(1.dp, Color.White.copy(alpha = 0.24f), shape)
            .padding(horizontal = 22.dp, vertical = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(26.dp)
                .graphicsLayer { scaleX = pulse; scaleY = pulse }
                .background(Tokens.Destructive, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(count.toString(), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.width(14.dp))
        Text(
            stringResource(R.string.finish_setup_title),
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(24.dp))
    }
}

/** Display name of a page transition. */
val PageTransition.labelRes: Int
    get() = when (this) {
        PageTransition.Default -> R.string.effect_default
        PageTransition.Rotation -> R.string.effect_rotation
        PageTransition.Flip -> R.string.effect_flip
        PageTransition.ZoomIn -> R.string.effect_zoom_in
        PageTransition.Alpha -> R.string.effect_alpha
    }


/** One searchable settings destination. [keywords] are extra words (both languages) that also find it. */
private class SettingsSearchEntry(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val subtitle: String,
    val tint: Color,
    val keywords: String,
    val onClick: () -> Unit,
)

private fun filterSettingsEntries(entries: List<SettingsSearchEntry>, query: String): List<SettingsSearchEntry> {
    val tokens = query.lowercase().split(' ', '\n').map { it.trim() }.filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return emptyList()
    return entries
        .filter { e ->
            val hay = "${e.title} ${e.subtitle} ${e.keywords}".lowercase()
            tokens.all { hay.contains(it) }
        }
        // Title hits first, then the rest in menu order.
        .sortedBy { e -> if (tokens.all { e.title.lowercase().contains(it) }) 0 else 1 }
}

@Composable
private fun settingsSearchEntries(
    indo: Boolean,
    context: android.content.Context,
    navigate: (SettingsRoute) -> Unit,
    T: SettingsStyle.Tile,
): List<SettingsSearchEntry> {
    fun entry(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, tint: Color, keywords: String, onClick: () -> Unit) =
        SettingsSearchEntry(icon, title, subtitle, tint, keywords, onClick)
    val activity = { cls: String -> context.startActivity(Intent().setClassName(context, cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    return listOf(
        entry(Icons.Rounded.ViewCarousel, "Dynamic Island", pick(indo, "Aktivitas langsung dan kapsul", "Live activities and capsule"), T.Purple,
            "island pulau kapsul notifikasi musik timer live activity hiosly") { activity("com.akira.island.ui.MainActivity") },
        entry(Icons.Rounded.Tune, pick(indo, "Pusat Kontrol", "Control Center"), pick(indo, "Panel kontrol, media, dan notifikasi", "Controls, media and notifications"), T.Cyan,
            "control center panel kontrol tile kecerahan volume media shade") { activity("com.hoisly.launcher.controlcenter.ControlCenterSetupActivity") },
        entry(Icons.Rounded.GridView, pick(indo, "Tata letak Pusat Kontrol", "Control Center layout"), pick(indo, "Atur susunan tombol", "Arrange control tiles"), T.Cyan,
            "layout susunan tombol tile preset") { activity("com.hoisly.launcher.controlcenter.CcLayoutPickerActivity") },
        entry(Icons.Rounded.Tune, pick(indo, "Strip & Recent Apps", "Strips & Recent Apps"), pick(indo, "Atur strip Control Center dan aplikasi terbaru", "Configure Control Center and Recent Apps strips"), T.Teal,
            "strip garis posisi bebas panjang transparansi bezel bawah recent aplikasi terbaru rencet tekan") { navigate(SettingsRoute.ControlCenter) },
        entry(Icons.Rounded.Lock, "Lock Screen", pick(indo, "Wallpaper, jam, widget, dan PIN", "Wallpaper, clock, widgets and PIN"), T.Indigo,
            "lockscreen layar kunci jam wallpaper widget pin aod always on display senter") { navigate(SettingsRoute.LockScreen) },
        entry(Icons.Rounded.Notifications, "Notification Center", pick(indo, "Panel notifikasi tarik ke bawah, terpisah dari Lock Screen", "Pull-down notification panel, separate from Lock Screen"), T.Indigo,
            "notification center notifikasi panel tirai geser tarik bawah tembus transparan") { navigate(SettingsRoute.NotificationCenter) },
        entry(Icons.Rounded.Keyboard, "Keyboard", pick(indo, "Pengaturan Hoisly Keyboard", "Hoisly Keyboard settings"), T.Blue,
            "keyboard papan ketik tema emoji getar suara") { navigate(SettingsRoute.Keyboard) },
        entry(Icons.Rounded.Backup, stringResource(R.string.backup_title), pick(indo, "Simpan dan pulihkan pengaturan", "Save and restore settings"), T.Green,
            "backup cadangan pulihkan restore ekspor impor kode tampilan look code") { navigate(SettingsRoute.Backup) },
        entry(Icons.Rounded.Save, "Preset Hoisly", pick(indo, "Simpan dan terapkan tampilan lengkap sekali tap", "Save and apply a full look in one tap"), T.Orange,
            "preset setup simpan terapkan tampilan layout icon pack foto widget tema look") { navigate(SettingsRoute.HomeSetups) },
        entry(Icons.Rounded.Dock, stringResource(R.string.row_home_screen), pick(indo, "Dock, halaman, dan tampilan layar utama", "Dock, pages and home screen appearance"), T.Purple,
            "home layar utama dock halaman page setup simpan setup widget badge label") { navigate(SettingsRoute.HomeScreen) },
        entry(Icons.Rounded.GridView, stringResource(R.string.row_grid), pick(indo, "Jumlah kolom dan baris", "Columns and rows"), T.Indigo,
            "grid kolom baris ukuran susunan") { navigate(SettingsRoute.Grid) },
        entry(Icons.Rounded.Apps, stringResource(R.string.row_icons), pick(indo, "Ikon aplikasi dan ukuran", "App icons and sizing"), T.Orange,
            "ikon icon ukuran bentuk icon pack gaya") { navigate(SettingsRoute.Icons) },
        entry(Icons.Rounded.Folder, stringResource(R.string.area_folders), pick(indo, "Tampilan dan perilaku folder", "Folder appearance and behavior"), T.Indigo,
            "folder map tampilan") { navigate(SettingsRoute.Folders) },
        entry(Icons.Rounded.ViewModule, stringResource(R.string.library_title), pick(indo, "Atur App Library", "Configure App Library"), T.Blue,
            "app library perpustakaan aplikasi kategori") { navigate(SettingsRoute.AppLibrary) },
        entry(Icons.Rounded.WbSunny, stringResource(R.string.widget_weather), pick(indo, "Sumber dan tampilan cuaca", "Weather source and appearance"), T.Cyan,
            "cuaca weather suhu lokasi") { navigate(SettingsRoute.Weather) },
        entry(Icons.Rounded.BlurOn, stringResource(R.string.row_glass), pick(indo, "Liquid Glass, Frosted Glass, dan blur", "Liquid Glass, Frosted Glass and blur"), T.Teal,
            "glass kaca blur liquid frosted transparan") { navigate(SettingsRoute.Glass) },
        entry(Icons.Rounded.SignalCellularAlt, stringResource(R.string.statusbar_title), pick(indo, "Ikon dan tampilan status bar", "Status bar icons and appearance"), T.Blue,
            "status bar baterai sinyal wifi jam ikon sembunyikan") { navigate(SettingsRoute.StatusBar) },
        entry(Icons.Rounded.Animation, stringResource(R.string.row_animations), pick(indo, "Animasi buka aplikasi dan layar", "App and screen animations"), T.Yellow,
            "animasi buka tutup app signature flagship dynamic island kecepatan unlock speed") { navigate(SettingsRoute.Animations) },
        entry(Icons.Rounded.ViewCarousel, stringResource(R.string.row_transition), pick(indo, "Transisi pindah halaman", "Page transition"), T.Red,
            "transisi halaman geser efek page") { navigate(SettingsRoute.Transition) },
        entry(Icons.Rounded.Settings, stringResource(R.string.row_general), pick(indo, "Preferensi umum Hoisly", "General Hoisly preferences"), T.Gray,
            "umum general preferensi launcher default") { navigate(SettingsRoute.General) },
        entry(Icons.Rounded.Apps, stringResource(R.string.gestures_home), pick(indo, "Gestur dan tindakan layar utama", "Home gestures and actions"), T.Green,
            "gestur gesture geser ketuk dua kali pencarian search swipe") { navigate(SettingsRoute.HomeBehavior) },
        entry(Icons.AutoMirrored.Rounded.ViewList, stringResource(R.string.row_context_menu), pick(indo, "Atur menu saat ikon ditekan lama", "Configure long-press menus"), T.Gray,
            "menu tekan lama long press konteks") { navigate(SettingsRoute.ContextMenu) },
        entry(Icons.Rounded.VisibilityOff, stringResource(R.string.row_hidden_apps), pick(indo, "Kelola aplikasi tersembunyi", "Manage hidden apps"), T.Gray,
            "sembunyikan hidden aplikasi tersembunyi") { navigate(SettingsRoute.HiddenApps) },
        entry(Icons.Rounded.Category, stringResource(R.string.row_change_icon), pick(indo, "Ubah ikon aplikasi", "Change app icons"), T.Blue,
            "ubah ganti ikon custom icon") { navigate(SettingsRoute.AppIcons) },
        entry(Icons.Rounded.DriveFileRenameOutline, stringResource(R.string.row_change_name), pick(indo, "Ubah nama aplikasi", "Change app names"), T.Green,
            "ubah ganti nama label rename") { navigate(SettingsRoute.AppNames) },
        entry(Icons.Rounded.Translate, stringResource(R.string.row_language), pick(indo, "Bahasa aplikasi", "App language"), T.Teal,
            "bahasa language terjemahan indonesia english") { navigate(SettingsRoute.Language) },
        entry(Icons.Rounded.Info, stringResource(R.string.row_about), pick(indo, "Pengembang, versi, dan kredit", "Developer, version and credits"), T.Purple,
            "tentang about versi pengembang kredit update pembaruan") { navigate(SettingsRoute.About) },
        entry(Icons.Rounded.Gavel, stringResource(R.string.row_license), "GPL-3.0+", T.Orange,
            "lisensi license gpl") { navigate(SettingsRoute.License) },
        // ---- Deep entries: typing the name of a setting lands on the screen (or dialog) that holds it. ----
        entry(Icons.Rounded.Apps, "Icon pack", pick(indo, "Pilih icon pack: Hoisly White, Hoisly 2 Frosted, atau pack terpasang", "Pick an icon pack: Hoisly White, Hoisly 2 Frosted or an installed pack"), T.Orange,
            "icon pack iconpack ikon paket tema liquid glass frosted hoisly 2 putih ios pasang ganti") {
            SettingsDeepLink.request(SettingsDeepLink.ICON_PACK); navigate(SettingsRoute.Icons)
        },
        entry(Icons.Rounded.BlurOn, "Hoisly 2 (Frosted)", pick(indo, "Icon pack frosted satu warna, ikut warna wallpaper", "Frosted one-colour icon pack that follows the wallpaper"), T.Teal,
            "hoisly 2 frosted icon pack ikon kaca buram satu warna wallpaper") {
            SettingsDeepLink.request(SettingsDeepLink.ICON_PACK); navigate(SettingsRoute.Icons)
        },
        entry(Icons.Rounded.Apps, pick(indo, "Badge notifikasi & warnanya", "Notification badges & colour"), pick(indo, "Angka/titik di ikon: merah atau warna sistem wallpaper", "Count/dot on icons: red or wallpaper system colour"), T.Red,
            "badge notifikasi lencana angka titik merah warna sistem wallpaper kotak") { navigate(SettingsRoute.Icons) },
        entry(Icons.Rounded.Apps, pick(indo, "Ukuran ikon", "Icon size"), pick(indo, "Besar kecil ikon, tinggi baris, label", "Icon size, rows and labels"), T.Orange,
            "ukuran ikon besar kecil simetris label teks 300 persen sudut") { navigate(SettingsRoute.Icons) },
        entry(Icons.Rounded.Lock, "PIN & AOD", pick(indo, "PIN layar kunci dan Always-On Display", "Lock screen PIN and Always-On Display"), T.Indigo,
            "pin kunci aod always on display layar hitam keamanan") { navigate(SettingsRoute.LockScreen) },
        entry(Icons.Rounded.Dock, pick(indo, "Gaya widget (Frosted / Liquid, gelap & terang)", "Widget style (Frosted / Liquid, dark & light)"), pick(indo, "Tahan layar utama, Edit, tambah widget, lalu pilih gaya", "Hold the home screen, Edit, add a widget, then pick a style"), T.Purple,
            "widget gaya style frosted liquid glass gelap terang dark light otomatis tambah") { navigate(SettingsRoute.HomeScreen) },
        entry(Icons.Rounded.BlurOn, pick(indo, "Mode Performa", "Performance mode"), pick(indo, "Lebih ringan: frosted otomatis, animasi berat dimatikan", "Lighter: automatic frosted, heavy animations off"), T.Teal,
            "mode performa performance ringan frosted lag cepat hemat") { navigate(SettingsRoute.Glass) },
        entry(Icons.Rounded.BlurOn, "Liquid Glass / Frosted", pick(indo, "Pilih jenis kaca, refraksi, dan tint", "Pick glass type, refraction and tint"), T.Teal,
            "liquid glass frosted refraksi tint kecerahan kaca miring tilt") { navigate(SettingsRoute.Glass) },
        entry(Icons.Rounded.SignalCellularAlt, pick(indo, "Status bar iOS Duo", "iOS Duo status bar"), pick(indo, "Petir saat cas, headset, persentase baterai", "Charging bolt, headset, battery percentage"), T.Blue,
            "status bar duo ios petir cas headset airpods persentase baterai wifi sinyal") { navigate(SettingsRoute.StatusBar) },
        entry(Icons.Rounded.Science, "UI Lab", pick(indo, "Pengaturan eksperimen antarmuka", "Experimental interface settings"), T.Cyan,
            "lab eksperimen dim wallpaper teks ukuran") { navigate(SettingsRoute.Lab) },
    )
}

@Composable
private fun SettingsSearchField(query: String, indo: Boolean, onChange: (String) -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 9.dp)
            .glass(shape, tint = Color.Black.copy(alpha = .19f), profile = GlassProfile.Tile)
            .clip(shape)
            .border(0.8.dp, Color.White.copy(alpha = .16f), shape)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White.copy(alpha = .7f), modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(pick(indo, "Cari pengaturan…", "Search settings…"), color = Color.White.copy(alpha = .5f), fontSize = 16.sp, maxLines = 1)
            }
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                cursorBrush = SolidColor(Color.White),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Rounded.Close, contentDescription = pick(indo, "Hapus", "Clear"), tint = Color.White.copy(alpha = .7f),
                modifier = Modifier.size(22.dp).clip(CircleShape).clickable { onChange("") },
            )
        }
    }
}
