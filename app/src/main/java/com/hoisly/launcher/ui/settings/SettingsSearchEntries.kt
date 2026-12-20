package com.hoisly.launcher.ui.settings

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.hoisly.launcher.R
import com.hoisly.launcher.settings.PageTransition

/** Language switch used by the settings texts: Indonesian or English. */
internal fun pick(indo: Boolean, id: String, en: String): String = if (indo) id else en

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
internal class SettingsSearchEntry(
    val icon: String,
    val title: String,
    val subtitle: String,
    val tint: Color,
    val keywords: String,
    val onClick: () -> Unit,
)

internal fun filterSettingsEntries(entries: List<SettingsSearchEntry>, query: String): List<SettingsSearchEntry> {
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
internal fun settingsSearchEntries(
    indo: Boolean,
    context: android.content.Context,
    navigate: (SettingsRoute) -> Unit,
    T: SettingsStyle.Tile,
): List<SettingsSearchEntry> {
    fun entry(icon: String, title: String, subtitle: String, tint: Color, keywords: String, onClick: () -> Unit) =
        SettingsSearchEntry(icon, title, subtitle, tint, keywords, onClick)
    val activity = { cls: String -> context.startActivity(Intent().setClassName(context, cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    return listOf(
        entry("capsule.portrait", "Dynamic Island", pick(indo, "Aktivitas langsung dan kapsul", "Live activities and capsule"), T.Purple,
            "island pulau kapsul notifikasi musik timer live activity hiosly") { activity("com.akira.island.ui.MainActivity") },
        entry("slider.horizontal.3", pick(indo, "Pusat Kontrol", "Control Center"), pick(indo, "Panel kontrol, media, dan notifikasi", "Controls, media and notifications"), T.Cyan,
            "control center panel kontrol tile kecerahan volume media shade") { activity("com.hoisly.launcher.controlcenter.ControlCenterSetupActivity") },
        entry("slider.horizontal.3", pick(indo, "Strip & Recent Apps", "Strips & Recent Apps"), pick(indo, "Atur strip Control Center dan aplikasi terbaru", "Configure Control Center and Recent Apps strips"), T.Teal,
            "strip garis posisi bebas panjang transparansi bezel bawah recent aplikasi terbaru rencet tekan") { navigate(SettingsRoute.ControlCenter) },
        entry("lock", "Lock Screen", pick(indo, "Wallpaper, jam, widget, dan PIN", "Wallpaper, clock, widgets and PIN"), T.Indigo,
            "lockscreen layar kunci jam wallpaper widget pin aod always on display senter") { navigate(SettingsRoute.LockScreen) },
        entry("bell.badge", "Notification Center", pick(indo, "Panel notifikasi tarik ke bawah, terpisah dari Lock Screen", "Pull-down notification panel, separate from Lock Screen"), T.Indigo,
            "notification center notifikasi panel tirai geser tarik bawah tembus transparan") { navigate(SettingsRoute.NotificationCenter) },
        entry("keyboard", "Keyboard", pick(indo, "Pengaturan Hoisly Keyboard", "Hoisly Keyboard settings"), T.Blue,
            "keyboard papan ketik tema emoji getar suara") { navigate(SettingsRoute.Keyboard) },
        entry("externaldrive", stringResource(R.string.backup_title), pick(indo, "Simpan dan pulihkan pengaturan", "Save and restore settings"), T.Green,
            "backup cadangan pulihkan restore ekspor impor kode tampilan look code") { navigate(SettingsRoute.Backup) },
        entry("square.on.square", "Preset Hoisly", pick(indo, "Simpan dan terapkan tampilan lengkap sekali tap", "Save and apply a full look in one tap"), T.Orange,
            "preset setup simpan terapkan tampilan layout icon pack foto widget tema look") { navigate(SettingsRoute.HomeSetups) },
        entry("dock.rectangle", stringResource(R.string.row_home_screen), pick(indo, "Dock, halaman, dan tampilan layar utama", "Dock, pages and home screen appearance"), T.Purple,
            "home layar utama dock halaman page setup simpan setup widget badge label") { navigate(SettingsRoute.HomeScreen) },
        entry("square.grid.2x2", stringResource(R.string.row_grid), pick(indo, "Jumlah kolom dan baris", "Columns and rows"), T.Indigo,
            "grid kolom baris ukuran susunan") { navigate(SettingsRoute.Grid) },
        entry("square.grid.2x2", stringResource(R.string.row_icons), pick(indo, "Ikon aplikasi dan ukuran", "App icons and sizing"), T.Orange,
            "ikon icon ukuran bentuk icon pack gaya") { navigate(SettingsRoute.Icons) },
        entry("folder", stringResource(R.string.area_folders), pick(indo, "Tampilan dan perilaku folder", "Folder appearance and behavior"), T.Indigo,
            "folder map tampilan") { navigate(SettingsRoute.Folders) },
        entry("books.vertical", stringResource(R.string.library_title), pick(indo, "Atur App Library", "Configure App Library"), T.Blue,
            "app library perpustakaan aplikasi kategori") { navigate(SettingsRoute.AppLibrary) },
        entry("cloud.sun", stringResource(R.string.widget_weather), pick(indo, "Sumber dan tampilan cuaca", "Weather source and appearance"), T.Cyan,
            "cuaca weather suhu lokasi") { navigate(SettingsRoute.Weather) },
        entry("sparkles", stringResource(R.string.row_glass), pick(indo, "Liquid Glass, Frosted Glass, dan blur", "Liquid Glass, Frosted Glass and blur"), T.Teal,
            "glass kaca blur liquid frosted transparan") { navigate(SettingsRoute.Glass) },
        entry("antenna.radiowaves.left.and.right", stringResource(R.string.statusbar_title), pick(indo, "Ikon dan tampilan status bar", "Status bar icons and appearance"), T.Blue,
            "status bar baterai sinyal wifi jam ikon sembunyikan") { navigate(SettingsRoute.StatusBar) },
        entry("wand.and.stars", stringResource(R.string.row_animations), pick(indo, "Animasi buka aplikasi dan layar", "App and screen animations"), T.Yellow,
            "animasi buka tutup app signature flagship elastic dynamic island kecepatan unlock speed") { navigate(SettingsRoute.Animations) },
        entry("wand.and.stars", "Editor kurva animasi", pick(indo, "Atur kurva bezier, spring, scale dan blur semua animasi", "Edit bezier, spring, scale and blur curves of every animation"), T.Yellow,
            "kurva curva curve bezier spring animasi scale blur tile control center ikon spring elastic motion") { navigate(SettingsRoute.Curves) },
        entry("rectangle.stack", stringResource(R.string.row_transition), pick(indo, "Transisi pindah halaman", "Page transition"), T.Red,
            "transisi halaman geser efek page") { navigate(SettingsRoute.Transition) },
        entry("gearshape", stringResource(R.string.row_general), pick(indo, "Preferensi umum Hoisly", "General Hoisly preferences"), T.Gray,
            "umum general preferensi launcher default") { navigate(SettingsRoute.General) },
        entry("square.grid.2x2", stringResource(R.string.gestures_home), pick(indo, "Gestur dan tindakan layar utama", "Home gestures and actions"), T.Green,
            "gestur gesture geser ketuk dua kali pencarian search swipe") { navigate(SettingsRoute.HomeBehavior) },
        entry("list.bullet", stringResource(R.string.row_context_menu), pick(indo, "Atur menu saat ikon ditekan lama", "Configure long-press menus"), T.Gray,
            "menu tekan lama long press konteks") { navigate(SettingsRoute.ContextMenu) },
        entry("eye.slash", stringResource(R.string.row_hidden_apps), pick(indo, "Kelola aplikasi tersembunyi", "Manage hidden apps"), T.Gray,
            "sembunyikan hidden aplikasi tersembunyi") { navigate(SettingsRoute.HiddenApps) },
        entry("square.and.pencil", stringResource(R.string.row_change_icon), pick(indo, "Ubah ikon aplikasi", "Change app icons"), T.Blue,
            "ubah ganti ikon custom icon") { navigate(SettingsRoute.AppIcons) },
        entry("textformat", stringResource(R.string.row_change_name), pick(indo, "Ubah nama aplikasi", "Change app names"), T.Green,
            "ubah ganti nama label rename") { navigate(SettingsRoute.AppNames) },
        entry("globe", stringResource(R.string.row_language), pick(indo, "Bahasa aplikasi", "App language"), T.Teal,
            "bahasa language terjemahan indonesia english") { navigate(SettingsRoute.Language) },
        entry("info.circle", stringResource(R.string.row_about), pick(indo, "Pengembang, versi, dan kredit", "Developer, version and credits"), T.Purple,
            "tentang about versi pengembang kredit update pembaruan") { navigate(SettingsRoute.About) },
        entry("doc.text", stringResource(R.string.row_license), "GPL-3.0+", T.Orange,
            "lisensi license gpl") { navigate(SettingsRoute.License) },
        // ---- Deep entries: typing the name of a setting lands on the screen (or dialog) that holds it. ----
        entry("square.grid.2x2", "Icon pack", pick(indo, "Pilih icon pack: Hoisly White, Hoisly 2 Frosted, atau pack terpasang", "Pick an icon pack: Hoisly White, Hoisly 2 Frosted or an installed pack"), T.Orange,
            "icon pack iconpack ikon paket tema liquid glass frosted hoisly 2 putih ios pasang ganti") {
            SettingsDeepLink.request(SettingsDeepLink.ICON_PACK); navigate(SettingsRoute.Icons)
        },
        entry("sparkles", "Hoisly 2 (Frosted)", pick(indo, "Icon pack frosted satu warna, ikut warna wallpaper", "Frosted one-colour icon pack that follows the wallpaper"), T.Teal,
            "hoisly 2 frosted icon pack ikon kaca buram satu warna wallpaper") {
            SettingsDeepLink.request(SettingsDeepLink.ICON_PACK); navigate(SettingsRoute.Icons)
        },
        entry("square.grid.2x2", pick(indo, "Badge notifikasi & warnanya", "Notification badges & colour"), pick(indo, "Angka/titik di ikon: merah atau warna sistem wallpaper", "Count/dot on icons: red or wallpaper system colour"), T.Red,
            "badge notifikasi lencana angka titik merah warna sistem wallpaper kotak") { navigate(SettingsRoute.Icons) },
        entry("square.grid.2x2", pick(indo, "Ukuran ikon", "Icon size"), pick(indo, "Besar kecil ikon, tinggi baris, label", "Icon size, rows and labels"), T.Orange,
            "ukuran ikon besar kecil simetris label teks 300 persen sudut") { navigate(SettingsRoute.Icons) },
        entry("lock", "PIN & AOD", pick(indo, "PIN layar kunci dan Always-On Display", "Lock screen PIN and Always-On Display"), T.Indigo,
            "pin kunci aod always on display layar hitam keamanan") { navigate(SettingsRoute.LockScreen) },
        entry("dock.rectangle", pick(indo, "Gaya widget (Frosted / Liquid, gelap & terang)", "Widget style (Frosted / Liquid, dark & light)"), pick(indo, "Tahan layar utama, Edit, tambah widget, lalu pilih gaya", "Hold the home screen, Edit, add a widget, then pick a style"), T.Purple,
            "widget gaya style frosted liquid glass gelap terang dark light otomatis tambah") { navigate(SettingsRoute.HomeScreen) },
        entry("sparkles", pick(indo, "Mode Performa", "Performance mode"), pick(indo, "Lebih ringan: frosted otomatis, animasi berat dimatikan", "Lighter: automatic frosted, heavy animations off"), T.Teal,
            "mode performa performance ringan frosted lag cepat hemat") { navigate(SettingsRoute.Glass) },
        entry("sparkles", "Liquid Glass / Frosted", pick(indo, "Pilih jenis kaca, refraksi, dan tint", "Pick glass type, refraction and tint"), T.Teal,
            "liquid glass frosted refraksi tint kecerahan kaca miring tilt") { navigate(SettingsRoute.Glass) },
        entry("antenna.radiowaves.left.and.right", pick(indo, "Status bar iOS Duo", "iOS Duo status bar"), pick(indo, "Petir saat cas, headset, persentase baterai", "Charging bolt, headset, battery percentage"), T.Blue,
            "status bar duo ios petir cas headset airpods persentase baterai wifi sinyal") { navigate(SettingsRoute.StatusBar) },
        entry("flask", "UI Lab", pick(indo, "Pengaturan eksperimen antarmuka", "Experimental interface settings"), T.Cyan,
            "lab eksperimen dim wallpaper teks ukuran") { navigate(SettingsRoute.Lab) },
    )
}

