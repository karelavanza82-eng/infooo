package com.hoisly.launcher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.hoisly.launcher.R

/** One row of a tab: an SF symbol, a title and what it does when tapped. */
internal class Dest(
    val icon: String,
    val title: String,
    val subtitle: String? = null,
    val detail: String? = null,
    val trailing: (@Composable () -> Unit)? = null,
    val onClick: () -> Unit,
)

/** Rows of the four settings tabs. Each one opens a real settings page or activity. */

@Composable
internal fun mainDests(indo: Boolean, activity: (String) -> Unit, go: (SettingsRoute) -> Unit): List<Dest> = listOf(
    Dest("capsule.portrait", "Dynamic Island", pick(indo, "Aktivitas langsung dan kapsul", "Live activities and capsule")) { activity("com.akira.island.ui.MainActivity") },
    Dest("slider.horizontal.3", pick(indo, "Pusat Kontrol", "Control Center"), pick(indo, "Panel kontrol, media, dan notifikasi", "Controls, media and notifications")) { activity("com.hoisly.launcher.controlcenter.ControlCenterSetupActivity") },
    Dest("square.grid.2x2", pick(indo, "Tata letak Pusat Kontrol", "Control Center layout"), pick(indo, "Atur susunan tombol", "Arrange control tiles")) { activity("com.hoisly.launcher.controlcenter.CcLayoutPickerActivity") },
    Dest("slider.horizontal.3", pick(indo, "Strip & Recent Apps", "Strips & Recent Apps"), pick(indo, "Atur strip Control Center dan aplikasi terbaru", "Configure Control Center and Recent Apps strips")) { go(SettingsRoute.ControlCenter) },
    Dest("lock", "Lock Screen", pick(indo, "Wallpaper, jam, widget, dan PIN", "Wallpaper, clock, widgets and PIN")) { go(SettingsRoute.LockScreen) },
    Dest("bell.badge", "Notification Center", pick(indo, "Panel notifikasi tarik ke bawah", "Pull-down notification panel")) { go(SettingsRoute.NotificationCenter) },
    Dest("keyboard", "Keyboard", pick(indo, "Pengaturan Hoisly Keyboard", "Hoisly Keyboard settings")) { go(SettingsRoute.Keyboard) },
    Dest("externaldrive", stringResource(R.string.backup_title), pick(indo, "Simpan dan pulihkan pengaturan", "Save and restore settings")) { go(SettingsRoute.Backup) },
    Dest("square.on.square", "Preset Hoisly", pick(indo, "Simpan dan terapkan tampilan lengkap sekali tap", "Save and apply a full look in one tap")) { go(SettingsRoute.HomeSetups) },
)

@Composable
internal fun homeDests(indo: Boolean, grid: String, go: (SettingsRoute) -> Unit): List<Dest> = listOf(
    Dest("dock.rectangle", stringResource(R.string.row_home_screen), pick(indo, "Dock, halaman, dan tampilan layar utama", "Dock, pages and home screen appearance")) { go(SettingsRoute.HomeScreen) },
    Dest("square.grid.2x2", stringResource(R.string.row_grid), detail = grid) { go(SettingsRoute.Grid) },
    Dest("square.grid.2x2", stringResource(R.string.row_icons), pick(indo, "Ikon aplikasi dan ukuran", "App icons and sizing")) { go(SettingsRoute.Icons) },
    Dest("folder", stringResource(R.string.area_folders), pick(indo, "Tampilan dan perilaku folder", "Folder appearance and behavior")) { go(SettingsRoute.Folders) },
    Dest("books.vertical", stringResource(R.string.library_title), pick(indo, "Atur App Library", "Configure App Library")) { go(SettingsRoute.AppLibrary) },
    Dest("cloud.sun", stringResource(R.string.widget_weather), pick(indo, "Sumber dan tampilan cuaca", "Weather source and appearance")) { go(SettingsRoute.Weather) },
)

@Composable
internal fun appearanceDests(
    indo: Boolean,
    dynamicColor: Boolean,
    transition: String,
    onDynamicColor: (Boolean) -> Unit,
    go: (SettingsRoute) -> Unit,
): List<Dest> = listOf(
    Dest("sparkles", stringResource(R.string.row_glass), pick(indo, "Liquid Glass, Frosted Glass, dan blur", "Liquid Glass, Frosted Glass and blur")) { go(SettingsRoute.Glass) },
    Dest(
        "paintpalette", stringResource(R.string.row_dynamic_color), pick(indo, "Warna antarmuka", "Interface colors"),
        trailing = { GlassSwitch(dynamicColor, onDynamicColor) },
    ) { onDynamicColor(!dynamicColor) },
    Dest("antenna.radiowaves.left.and.right", stringResource(R.string.statusbar_title), pick(indo, "Ikon dan tampilan status bar", "Status bar icons and appearance")) { go(SettingsRoute.StatusBar) },
    Dest("wand.and.stars", stringResource(R.string.row_animations), pick(indo, "Animasi buka aplikasi dan layar", "App and screen animations")) { go(SettingsRoute.Animations) },
    Dest("rectangle.stack", stringResource(R.string.row_transition), detail = transition) { go(SettingsRoute.Transition) },
)

@Composable
internal fun behaviorDests(indo: Boolean, language: String, hiddenCount: Int, go: (SettingsRoute) -> Unit): List<Dest> = listOf(
    Dest("gearshape", stringResource(R.string.row_general), pick(indo, "Preferensi umum Hoisly", "General Hoisly preferences")) { go(SettingsRoute.General) },
    Dest("hand.tap", stringResource(R.string.gestures_home), pick(indo, "Gestur dan tindakan layar utama", "Home gestures and actions")) { go(SettingsRoute.HomeBehavior) },
    Dest("list.bullet", stringResource(R.string.row_context_menu), pick(indo, "Atur menu saat ikon ditekan lama", "Configure long-press menus")) { go(SettingsRoute.ContextMenu) },
    Dest("eye.slash", stringResource(R.string.row_hidden_apps), detail = hiddenCount.takeIf { it > 0 }?.toString()) { go(SettingsRoute.HiddenApps) },
    Dest("square.and.pencil", stringResource(R.string.row_change_icon), pick(indo, "Ubah ikon aplikasi", "Change app icons")) { go(SettingsRoute.AppIcons) },
    Dest("textformat", stringResource(R.string.row_change_name), pick(indo, "Ubah nama aplikasi", "Change app names")) { go(SettingsRoute.AppNames) },
    Dest("globe", stringResource(R.string.row_language), detail = language) { go(SettingsRoute.Language) },
)

@Composable
internal fun infoDests(indo: Boolean, go: (SettingsRoute) -> Unit): List<Dest> = listOf(
    Dest("info.circle", stringResource(R.string.row_about), pick(indo, "Pengembang, versi, dan kredit", "Developer, version and credits")) { go(SettingsRoute.About) },
    Dest("doc.text", stringResource(R.string.row_license), detail = "GPL-3.0+") { go(SettingsRoute.License) },
    Dest("flask", "UI Lab", pick(indo, "Pengaturan eksperimen antarmuka", "Experimental interface settings")) { go(SettingsRoute.Lab) },
)
