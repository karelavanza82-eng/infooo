package com.hoisly.launcher.ui.settings

import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.R

internal fun pick(indo: Boolean, id: String, en: String) = if (indo) id else en

/**
 * One destination of the settings app. It is listed in its [category] page and found by the search,
 * which also looks at [keywords] (both languages). Entries without a category are search-only shortcuts.
 */
internal class SettingsEntry(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val category: SettingsCategory?,
    val keywords: String,
    val onClick: () -> Unit,
)

/** Every settings destination, in menu order. The single source for category pages, the full list and search. */
@Composable
internal fun settingsEntries(
    vm: SettingsViewModel,
    indo: Boolean,
    context: Context,
    navigate: (SettingsRoute) -> Unit,
): List<SettingsEntry> {
    val settings by vm.settings.state.collectAsStateWithLifecycle()
    fun entry(icon: ImageVector, title: String, subtitle: String, category: SettingsCategory?, keywords: String, onClick: () -> Unit) =
        SettingsEntry(icon, title, subtitle, category, keywords, onClick)
    val activity = { cls: String -> context.startActivity(Intent().setClassName(context, cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    return listOf(
        entry(Icons.Rounded.Wallpaper, "Icon pack", pick(indo, "Pilih icon pack: Hoisly White, Hoisly 2 Frosted, atau pack terpasang", "Pick an icon pack: Hoisly White, Hoisly 2 Frosted or an installed pack"), SettingsCategory.IconPack,
            "icon pack iconpack ikon paket tema liquid glass frosted hoisly 2 putih ios pasang ganti") {
            SettingsDeepLink.request(SettingsDeepLink.ICON_PACK); navigate(SettingsRoute.Icons)
        },
        entry(Icons.Rounded.ViewCarousel, "Dynamic Island", pick(indo, "Aktivitas langsung dan kapsul", "Live activities and capsule"), SettingsCategory.Control,
            "island pulau kapsul notifikasi musik timer live activity hiosly") { activity("com.akira.island.ui.MainActivity") },
        entry(Icons.Rounded.Tune, pick(indo, "Pusat Kontrol", "Control Center"), pick(indo, "Panel kontrol, media, dan notifikasi", "Controls, media and notifications"), SettingsCategory.Control,
            "control center panel kontrol tile kecerahan volume media shade") { activity("com.hoisly.launcher.controlcenter.ControlCenterSetupActivity") },
        entry(Icons.Rounded.GridView, pick(indo, "Tata letak Pusat Kontrol", "Control Center layout"), pick(indo, "Atur susunan tombol", "Arrange control tiles"), SettingsCategory.Control,
            "layout susunan tombol tile preset") { activity("com.hoisly.launcher.controlcenter.CcLayoutPickerActivity") },
        entry(Icons.Rounded.Tune, pick(indo, "Strip & Recent Apps", "Strips & Recent Apps"), pick(indo, "Atur strip Control Center dan aplikasi terbaru", "Configure Control Center and Recent Apps strips"), SettingsCategory.Control,
            "strip garis posisi bebas panjang transparansi bezel bawah recent aplikasi terbaru rencet tekan") { navigate(SettingsRoute.ControlCenter) },
        entry(Icons.Rounded.Lock, "Lock Screen", pick(indo, "Wallpaper, jam, widget, dan PIN", "Wallpaper, clock, widgets and PIN"), SettingsCategory.Lock,
            "lockscreen layar kunci jam wallpaper widget pin aod always on display senter") { navigate(SettingsRoute.LockScreen) },
        entry(Icons.Rounded.Notifications, "Notification Center", pick(indo, "Panel notifikasi tarik ke bawah, terpisah dari Lock Screen", "Pull-down notification panel, separate from Lock Screen"), SettingsCategory.Lock,
            "notification center notifikasi panel tirai geser tarik bawah tembus transparan") { navigate(SettingsRoute.NotificationCenter) },
        entry(Icons.Rounded.Keyboard, "Keyboard", pick(indo, "Pengaturan Hoisly Keyboard", "Hoisly Keyboard settings"), SettingsCategory.Keyboard,
            "keyboard papan ketik tema emoji getar suara") { navigate(SettingsRoute.Keyboard) },
        entry(Icons.Rounded.Backup, stringResource(R.string.backup_title), pick(indo, "Simpan dan pulihkan pengaturan", "Save and restore settings"), SettingsCategory.Backup,
            "backup cadangan pulihkan restore ekspor impor kode tampilan look code") { navigate(SettingsRoute.Backup) },
        entry(Icons.Rounded.Save, "Preset Hoisly", pick(indo, "Simpan dan terapkan tampilan lengkap sekali tap", "Save and apply a full look in one tap"), SettingsCategory.Backup,
            "preset setup simpan terapkan tampilan layout icon pack foto widget tema look") { navigate(SettingsRoute.HomeSetups) },
        entry(Icons.Rounded.Dock, stringResource(R.string.row_home_screen), pick(indo, "Dock, halaman, dan tampilan layar utama", "Dock, pages and home screen appearance"), SettingsCategory.HomeScreen,
            "home layar utama dock halaman page setup simpan setup widget badge label") { navigate(SettingsRoute.HomeScreen) },
        entry(Icons.Rounded.GridView, stringResource(R.string.row_grid), pick(indo, "Jumlah kolom dan baris", "Columns and rows"), SettingsCategory.HomeScreen,
            "grid kolom baris ukuran susunan") { navigate(SettingsRoute.Grid) },
        entry(Icons.Rounded.Apps, stringResource(R.string.row_icons), pick(indo, "Ikon aplikasi dan ukuran", "App icons and sizing"), SettingsCategory.IconPack,
            "ikon icon ukuran bentuk icon pack gaya") { navigate(SettingsRoute.Icons) },
        entry(Icons.Rounded.Folder, stringResource(R.string.area_folders), pick(indo, "Tampilan dan perilaku folder", "Folder appearance and behavior"), SettingsCategory.IconPack,
            "folder map tampilan") { navigate(SettingsRoute.Folders) },
        entry(Icons.Rounded.ViewModule, stringResource(R.string.library_title), pick(indo, "Atur App Library", "Configure App Library"), SettingsCategory.HomeScreen,
            "app library perpustakaan aplikasi kategori") { navigate(SettingsRoute.AppLibrary) },
        entry(Icons.Rounded.WbSunny, stringResource(R.string.widget_weather), pick(indo, "Sumber dan tampilan cuaca", "Weather source and appearance"), SettingsCategory.HomeScreen,
            "cuaca weather suhu lokasi") { navigate(SettingsRoute.Weather) },
        entry(Icons.Rounded.BlurOn, stringResource(R.string.row_glass), pick(indo, "Liquid Glass, Frosted Glass, dan blur", "Liquid Glass, Frosted Glass and blur"), SettingsCategory.Appearance,
            "glass kaca blur liquid frosted transparan") { navigate(SettingsRoute.Glass) },
        entry(Icons.Rounded.SignalCellularAlt, stringResource(R.string.statusbar_title), pick(indo, "Ikon dan tampilan status bar", "Status bar icons and appearance"), SettingsCategory.Appearance,
            "status bar baterai sinyal wifi jam ikon sembunyikan") { navigate(SettingsRoute.StatusBar) },
        entry(Icons.Rounded.Animation, stringResource(R.string.row_animations), pick(indo, "Animasi buka aplikasi dan layar", "App and screen animations"), SettingsCategory.Animation,
            "animasi buka tutup app signature flagship dynamic island kecepatan unlock speed") { navigate(SettingsRoute.Animations) },
        entry(Icons.Rounded.ViewCarousel, stringResource(R.string.row_transition), pick(indo, "Transisi pindah halaman", "Page transition"), SettingsCategory.Animation,
            "transisi halaman geser efek page") { navigate(SettingsRoute.Transition) },
        entry(Icons.Rounded.Settings, stringResource(R.string.row_general), pick(indo, "Preferensi umum Hoisly", "General Hoisly preferences"), SettingsCategory.Behavior,
            "umum general preferensi launcher default") { navigate(SettingsRoute.General) },
        entry(Icons.Rounded.Apps, stringResource(R.string.gestures_home), pick(indo, "Gestur dan tindakan layar utama", "Home gestures and actions"), SettingsCategory.Behavior,
            "gestur gesture geser ketuk dua kali pencarian search swipe") { navigate(SettingsRoute.HomeBehavior) },
        entry(Icons.AutoMirrored.Rounded.ViewList, stringResource(R.string.row_context_menu), pick(indo, "Atur menu saat ikon ditekan lama", "Configure long-press menus"), SettingsCategory.Behavior,
            "menu tekan lama long press konteks") { navigate(SettingsRoute.ContextMenu) },
        entry(Icons.Rounded.VisibilityOff, stringResource(R.string.row_hidden_apps), pick(indo, "Kelola aplikasi tersembunyi", "Manage hidden apps"), SettingsCategory.IconPack,
            "sembunyikan hidden aplikasi tersembunyi") { navigate(SettingsRoute.HiddenApps) },
        entry(Icons.Rounded.Category, stringResource(R.string.row_change_icon), pick(indo, "Ubah ikon aplikasi", "Change app icons"), SettingsCategory.IconPack,
            "ubah ganti ikon custom icon") { navigate(SettingsRoute.AppIcons) },
        entry(Icons.Rounded.DriveFileRenameOutline, stringResource(R.string.row_change_name), pick(indo, "Ubah nama aplikasi", "Change app names"), SettingsCategory.IconPack,
            "ubah ganti nama label rename") { navigate(SettingsRoute.AppNames) },
        entry(Icons.Rounded.Translate, stringResource(R.string.row_language), pick(indo, "Bahasa aplikasi", "App language"), SettingsCategory.Behavior,
            "bahasa language terjemahan indonesia english") { navigate(SettingsRoute.Language) },
        entry(Icons.Rounded.Info, stringResource(R.string.row_about), pick(indo, "Pengembang, versi, dan kredit", "Developer, version and credits"), SettingsCategory.About,
            "tentang about versi pengembang kredit update pembaruan") { navigate(SettingsRoute.About) },
        entry(Icons.Rounded.Gavel, stringResource(R.string.row_license), "GPL-3.0+", SettingsCategory.About,
            "lisensi license gpl") { navigate(SettingsRoute.License) },
        // ---- Deep entries: typing the name of a setting lands on the screen (or dialog) that holds it. ----
        entry(Icons.Rounded.BlurOn, "Hoisly 2 (Frosted)", pick(indo, "Icon pack frosted satu warna, ikut warna wallpaper", "Frosted one-colour icon pack that follows the wallpaper"), null,
            "hoisly 2 frosted icon pack ikon kaca buram satu warna wallpaper") {
            SettingsDeepLink.request(SettingsDeepLink.ICON_PACK); navigate(SettingsRoute.Icons)
        },
        entry(Icons.Rounded.Notifications, pick(indo, "Badge notifikasi & warnanya", "Notification badges & colour"), pick(indo, "Angka/titik di ikon: merah atau warna sistem wallpaper", "Count/dot on icons: red or wallpaper system colour"), SettingsCategory.IconPack,
            "badge notifikasi lencana angka titik merah warna sistem wallpaper kotak") { navigate(SettingsRoute.Icons) },
        entry(Icons.Rounded.Apps, pick(indo, "Ukuran ikon", "Icon size"), pick(indo, "Besar kecil ikon, tinggi baris, label", "Icon size, rows and labels"), null,
            "ukuran ikon besar kecil simetris label teks 300 persen sudut") { navigate(SettingsRoute.Icons) },
        entry(Icons.Rounded.Lock, "PIN & AOD", pick(indo, "PIN layar kunci dan Always-On Display", "Lock screen PIN and Always-On Display"), null,
            "pin kunci aod always on display layar hitam keamanan") { navigate(SettingsRoute.LockScreen) },
        entry(Icons.Rounded.Dock, pick(indo, "Gaya widget (Frosted / Liquid, gelap & terang)", "Widget style (Frosted / Liquid, dark & light)"), pick(indo, "Tahan layar utama, Edit, tambah widget, lalu pilih gaya", "Hold the home screen, Edit, add a widget, then pick a style"), null,
            "widget gaya style frosted liquid glass gelap terang dark light otomatis tambah") { navigate(SettingsRoute.HomeScreen) },
        entry(Icons.Rounded.BlurOn, pick(indo, "Mode Performa", "Performance mode"), pick(indo, "Lebih ringan: frosted otomatis, animasi berat dimatikan", "Lighter: automatic frosted, heavy animations off"), null,
            "mode performa performance ringan frosted lag cepat hemat") { navigate(SettingsRoute.Glass) },
        entry(Icons.Rounded.BlurOn, "Liquid Glass / Frosted", pick(indo, "Pilih jenis kaca, refraksi, dan tint", "Pick glass type, refraction and tint"), null,
            "liquid glass frosted refraksi tint kecerahan kaca miring tilt") { navigate(SettingsRoute.Glass) },
        entry(Icons.Rounded.SignalCellularAlt, pick(indo, "Status bar iOS Duo", "iOS Duo status bar"), pick(indo, "Petir saat cas, headset, persentase baterai", "Charging bolt, headset, battery percentage"), null,
            "status bar duo ios petir cas headset airpods persentase baterai wifi sinyal") { navigate(SettingsRoute.StatusBar) },
        entry(Icons.Rounded.Science, "UI Lab", pick(indo, "Pengaturan eksperimen antarmuka", "Experimental interface settings"), SettingsCategory.About,
            "lab eksperimen dim wallpaper teks ukuran") { navigate(SettingsRoute.Lab) },
        entry(Icons.Rounded.Palette, stringResource(R.string.row_dynamic_color), pick(indo, "Warna antarmuka", "Interface colors"), SettingsCategory.Appearance,
            "warna dinamis dynamic color tema material you wallpaper") { vm.settings.setDynamicColor(!settings.dynamicColor) },
    )
}
