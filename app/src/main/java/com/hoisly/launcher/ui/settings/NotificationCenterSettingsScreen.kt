package com.hoisly.launcher.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.hoisly.launcher.lockscreen.LockSubjectCutout
import com.hoisly.launcher.lockscreen.LockSubjectLayer
import com.hoisly.launcher.lockscreen.MAX_CLOCK_STRETCH
import com.hoisly.launcher.lockscreen.MAX_CLOCK_WEIGHT
import com.hoisly.launcher.lockscreen.MIN_CLOCK_STRETCH
import com.hoisly.launcher.lockscreen.MIN_CLOCK_WEIGHT
import com.hoisly.launcher.lockscreen.NotificationCenterSubject
import com.hoisly.launcher.lockscreen.NotificationCenterWallpaper
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.hoisly.launcher.lockscreen.LockPreset
import com.hoisly.launcher.lockscreen.LockScreenPreferences
import com.hoisly.launcher.lockscreen.MAX_CLOCK_BRIGHTNESS
import com.hoisly.launcher.lockscreen.MAX_NC_ZONE_HEIGHT_DP
import com.hoisly.launcher.lockscreen.MAX_NC_ZONE_TOP_DP
import com.hoisly.launcher.lockscreen.MIN_CLOCK_BRIGHTNESS
import com.hoisly.launcher.lockscreen.MIN_NC_ZONE_HEIGHT_DP
import com.hoisly.launcher.lockscreen.MIN_NC_ZONE_TOP_DP
import com.hoisly.launcher.lockscreen.NcFeel
import com.hoisly.launcher.lockscreen.NotificationCenterPreferences

/**
 * Notification Center settings. Completely separate from the Lock Screen page: everything here is stored in the
 * Notification Center's own preferences, so changing the clock, widgets or notifications here never changes the
 * real lock screen (and the other way round).
 */
@Composable
fun NotificationCenterSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    LockScreenPreferences.init(context)
    NotificationCenterPreferences.init(context)
    val zone by LockScreenPreferences.state.collectAsState()
    val nc by NotificationCenterPreferences.state.collectAsState()
    fun edit(change: (NotificationCenterPreferences) -> NotificationCenterPreferences) =
        NotificationCenterPreferences.update(context, change)

    val scope = rememberCoroutineScope()
    var subjectMessage by remember { mutableStateOf("") }
    val pickWallpaper = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val stamp = NotificationCenterWallpaper.save(context, uri)
            if (stamp == null) Toast.makeText(context, "Gagal membaca gambar itu", Toast.LENGTH_SHORT).show()
            else {
                // A new picture: the old cut-out no longer lines up with it.
                NotificationCenterSubject.remove(context)
                subjectMessage = ""
                edit { it.copy(wallpaperVersion = stamp) }
                Toast.makeText(context, "Wallpaper Notification Center dipasang", Toast.LENGTH_SHORT).show()
            }
        }
    }
    // Depth effect (manual): a transparent PNG of the wallpaper's subject that the user cut out themselves.
    val subjectVersion by NotificationCenterSubject.version.collectAsState()
    val hasSubject = remember(subjectVersion) { NotificationCenterSubject.exists(context) }
    val pickSubject = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            subjectMessage = when (NotificationCenterSubject.import(context, uri)) {
                NotificationCenterSubject.ImportResult.OK -> "PNG berhasil dipasang."
                NotificationCenterSubject.ImportResult.UNREADABLE -> "Gagal membaca gambar itu."
                NotificationCenterSubject.ImportResult.NO_TRANSPARENCY ->
                    "Gambar itu tidak punya latar transparan. Pilih PNG hasil cutout (objek saja, latar sudah dihapus)."
            }
        }
    }

    val cutProgress by LockSubjectCutout.status.collectAsState()
    val cutFailure by NotificationCenterSubject.failure.collectAsState()


    SettingsPage(title = "Notification Center", onBack = onBack) {
        item {
            SettingsCard {
                SwitchRow(
                    title = "Aktifkan Notification Center",
                    description = "Geser ke bawah dari area di dekat atas layar untuk menarik panel notifikasi. Geser ke atas atau tombol Back untuk menutup.",
                    checked = zone.ncEnabled,
                    onCheckedChange = { v -> LockScreenPreferences.update(context) { it.copy(ncEnabled = v) } },
                )
                SwitchRow(
                    title = "Tembus saat ditarik",
                    description = "Saat digeser ke bawah semuanya tembus (tidak ada wallpaper), Home tetap kelihatan. Wallpaper baru muncul setelah panel sampai di bawah.",
                    checked = nc.seeThroughPull,
                    onCheckedChange = { v -> edit { it.copy(seeThroughPull = v) } },
                )
            }
            SectionFooter("Tampilan jam dan isi Notification Center selalu sama dengan Lock Screen.")
        }
        item {
            SettingsCard {
                NavRow(
                    Icons.Rounded.Settings, "Wallpaper Notification Center",
                    value = if (nc.wallpaperVersion > 0L) "Wallpaper sendiri" else "Sama dengan Home",
                    onClick = { pickWallpaper.launch("image/*") },
                )
                if (nc.wallpaperVersion > 0L) {
                    NavRow(Icons.Rounded.Refresh, "Pakai wallpaper Home lagi", onClick = {
                        NotificationCenterWallpaper.remove(context)
                        NotificationCenterSubject.remove(context)
                        subjectMessage = ""
                        edit { it.copy(wallpaperVersion = 0L) }
                    })
                }
                SwitchRow(
                    title = "Wallpaper tetap saat menutup",
                    description = "Saat panel digeser ke atas, yang muncul di belakangnya adalah wallpaper Notification Center (bukan langsung aplikasi Home). Setelah panel benar-benar habis, wallpaper memudar dan ikon / widget muncul dengan efek pegas.",
                    checked = nc.closeBackdrop,
                    onCheckedChange = { v -> edit { it.copy(closeBackdrop = v) } },
                )
            }
            SectionFooter("Wallpaper ini hanya untuk Notification Center. Wallpaper Home dan Lock Screen tidak berubah. Gambar dipotong otomatis mengikuti rasio layar.")
        }
        if (zone.ncEnabled) {
            item {
                SettingsCard {
                    SliderRow(
                        title = "Posisi area geser (dari atas)",
                        value = zone.ncZoneTopDp,
                        valueText = "${zone.ncZoneTopDp.toInt()} dp",
                        onValueChange = { v -> LockScreenPreferences.update(context) { it.copy(ncZoneTopDp = v) } },
                        onValueChangeFinished = {},
                        valueRange = MIN_NC_ZONE_TOP_DP..MAX_NC_ZONE_TOP_DP,
                    )
                    SliderRow(
                        title = "Tinggi area geser",
                        value = zone.ncZoneHeightDp,
                        valueText = "${zone.ncZoneHeightDp.toInt()} dp",
                        onValueChange = { v -> LockScreenPreferences.update(context) { it.copy(ncZoneHeightDp = v) } },
                        onValueChangeFinished = {},
                        valueRange = MIN_NC_ZONE_HEIGHT_DP..MAX_NC_ZONE_HEIGHT_DP,
                    )
                    SwitchRow(
                        title = "Tampilkan garis bantu area",
                        description = "Kotak merah tipis di Home supaya kamu bisa melihat dan mengatur posisinya. Matikan kalau sudah pas.",
                        checked = zone.ncShowGuide,
                        onCheckedChange = { v -> LockScreenPreferences.update(context) { it.copy(ncShowGuide = v) } },
                    )
                }
                SectionFooter("Geser ke bawah di luar area ini tetap membuka Search seperti biasa.")
            }
        }
        item {
            SettingsCard {
                SwitchRow(
                    title = "Tutup: wallpaper ikut naik",
                    description = "Setelah panel sampai di bawah, wallpaper-nya tetap ada dan ikut naik bersama panel waktu digeser ke atas (seperti tirai). Mati = wallpaper langsung hilang dan tembus lagi.",
                    checked = nc.closeKeepsWallpaper,
                    onCheckedChange = { v -> edit { it.copy(closeKeepsWallpaper = v) } },
                )
                SwitchRow(
                    title = "Animasi pegas di Home",
                    description = "Saat panel ditutup di atas Home, ikon dan widget memantul masuk seperti setelah buka PIN Lock Screen.",
                    checked = nc.homeSpring,
                    onCheckedChange = { v -> edit { it.copy(homeSpring = v) } },
                )
            }
            SectionFooter("Di dalam aplikasi lain (TikTok dll) tidak ada ikon Home yang bisa dianimasikan, jadi animasi pegas hanya terlihat di Home.")
        }
        item {
            SettingsCard {
                SwitchRow(
                    title = "Bisa dipakai di semua aplikasi",
                    description = "Pasang strip tak terlihat di tepi paling atas layar. Geser ke bawah dari strip itu untuk menarik Notification Center di atas aplikasi apa pun (TikTok, game, dll). Perlu layanan aksesibilitas Hoisly aktif.",
                    checked = nc.globalEnabled,
                    onCheckedChange = { v -> edit { it.copy(globalEnabled = v) } },
                )
                if (nc.globalEnabled) {
                    SwitchRow(
                        title = "Aktif saat landscape",
                        description = "Mati = tidak ada strip sama sekali saat layar miring (aman untuk game). Hidup = strip tetap ada di landscape dan panel tampil dua kolom.",
                        checked = nc.globalLandscape,
                        onCheckedChange = { v -> edit { it.copy(globalLandscape = v) } },
                    )
                    SliderRow(
                        title = "Tinggi strip",
                        value = nc.globalStripHeightDp,
                        valueText = "${nc.globalStripHeightDp.toInt()} dp",
                        onValueChange = { v -> edit { it.copy(globalStripHeightDp = v) } },
                        onValueChangeFinished = {},
                        valueRange = NotificationCenterPreferences.MIN_STRIP_HEIGHT_DP..NotificationCenterPreferences.MAX_STRIP_HEIGHT_DP,
                    )
                    SwitchRow(
                        title = "Tampilkan strip (merah tipis)",
                        description = "Untuk melihat ukuran strip saat mengatur. Matikan kalau sudah pas.",
                        checked = nc.globalShowStrip,
                        onCheckedChange = { v -> edit { it.copy(globalShowStrip = v) } },
                    )
                }
            }
            SectionFooter("Strip menyentuh tepi atas layar, jadi ketukan di sana tidak diteruskan ke aplikasi. Semakin tipis semakin aman. Strip hilang di Lock Screen dan saat Control Center terbuka.")
        }
        item {
            SettingsCard {
                NcFeel.values().forEach { f ->
                    CheckRow("${f.label} - ${f.hint}", selected = nc.matchingFeel() == f, onClick = { edit { it.withFeel(f) } })
                }
            }
            SectionFooter("Sensitivitas tarikan. Pilih profil jadi, lalu atur manual di bawah kalau mau. Nilai yang diubah manual tidak cocok profil mana pun (tidak ada yang tercentang).")
        }
        item {
            SettingsCard {
                SliderRow(
                    title = "Kecepatan ikut jari",
                    value = nc.pullGain,
                    valueText = "${"%.1f".format(nc.pullGain)}x",
                    onValueChange = { v -> edit { it.copy(pullGain = v) } },
                    onValueChangeFinished = {},
                    valueRange = NotificationCenterPreferences.MIN_PULL_GAIN..NotificationCenterPreferences.MAX_PULL_GAIN,
                )
                SliderRow(
                    title = "Jarak tarik supaya tetap terbuka",
                    value = nc.openThreshold,
                    valueText = "${(nc.openThreshold * 100).toInt()}% layar",
                    onValueChange = { v -> edit { it.copy(openThreshold = v) } },
                    onValueChangeFinished = {},
                    valueRange = NotificationCenterPreferences.MIN_OPEN_THRESHOLD..NotificationCenterPreferences.MAX_OPEN_THRESHOLD,
                )
                SliderRow(
                    title = "Kecepatan lempar (flick)",
                    value = nc.flingThresholdDp,
                    valueText = "${nc.flingThresholdDp.toInt()} dp/dtk",
                    onValueChange = { v -> edit { it.copy(flingThresholdDp = v) } },
                    onValueChangeFinished = {},
                    valueRange = NotificationCenterPreferences.MIN_FLING_DP..NotificationCenterPreferences.MAX_FLING_DP,
                )
                SliderRow(
                    title = "Jarak sebelum tarikan mulai",
                    value = nc.startSlopFactor,
                    valueText = "${"%.1f".format(nc.startSlopFactor)}x",
                    onValueChange = { v -> edit { it.copy(startSlopFactor = v) } },
                    onValueChangeFinished = {},
                    valueRange = NotificationCenterPreferences.MIN_START_SLOP..NotificationCenterPreferences.MAX_START_SLOP,
                )
                SliderRow(
                    title = "Kecepatan animasi buka / tutup",
                    value = nc.springStiffness,
                    valueText = "${nc.springStiffness.toInt()}",
                    onValueChange = { v -> edit { it.copy(springStiffness = v) } },
                    onValueChangeFinished = {},
                    valueRange = NotificationCenterPreferences.MIN_STIFFNESS..NotificationCenterPreferences.MAX_STIFFNESS,
                )
            }
            SectionFooter("Lebih kecil = lebih lambat dan berat. Kecepatan ikut jari: seberapa jauh panel turun dibanding jari. Kecepatan lempar: makin besar makin susah terbuka/tertutup hanya dengan sentilan. Kecepatan animasi: makin kecil makin pelan.")
        }
        item {
            SettingsCard {
                NavRow(Icons.Rounded.Refresh, "Kembalikan setelan Notification Center", onClick = {
                    NotificationCenterPreferences.reset(context)
                })
            }
            SectionFooter("Mengembalikan pengaturan Notification Center ke bawaan (wallpaper, sensitivitas, semua aplikasi). Area geser di Home dan Lock Screen tidak berubah.")
        }
    }
}
