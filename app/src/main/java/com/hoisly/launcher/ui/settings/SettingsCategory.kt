package com.hoisly.launcher.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * Groups of the settings home, each one a card that opens a page listing its settings. The order here
 * is the order of the cards. Titles are written for people, not for developers: a setting is found
 * by what it changes (icons, lock screen, animations), not by the screen that holds it.
 */
enum class SettingsCategory(val icon: ImageVector) {
    IconPack(Icons.Rounded.Apps),
    HomeScreen(Icons.Rounded.Dock),
    Lock(Icons.Rounded.Lock),
    Control(Icons.Rounded.Tune),
    Appearance(Icons.Rounded.BlurOn),
    Animation(Icons.Rounded.Animation),
    Keyboard(Icons.Rounded.Keyboard),
    Behavior(Icons.Rounded.Settings),
    Backup(Icons.Rounded.Backup),
    About(Icons.Rounded.Info);

    fun title(indo: Boolean): String = when (this) {
        IconPack -> pick(indo, "Ikon & Icon Pack", "Icons & Icon Packs")
        HomeScreen -> pick(indo, "Layar Utama", "Home Screen")
        Lock -> pick(indo, "Lock Screen & Notifikasi", "Lock Screen & Notifications")
        Control -> pick(indo, "Pusat Kontrol & Island", "Control Center & Island")
        Appearance -> pick(indo, "Tampilan & Efek", "Appearance & Effects")
        Animation -> pick(indo, "Animasi", "Animations")
        Keyboard -> "Keyboard"
        Behavior -> pick(indo, "Gestur & Perilaku", "Gestures & Behavior")
        Backup -> pick(indo, "Cadangan & Preset", "Backup & Presets")
        About -> pick(indo, "Tentang & Info", "About & Info")
    }

    fun subtitle(indo: Boolean): String = when (this) {
        IconPack -> pick(indo, "Icon pack, ukuran, folder, dan nama aplikasi", "Icon packs, size, folders and app names")
        HomeScreen -> pick(indo, "Dock, grid, App Library, dan cuaca", "Dock, grid, App Library and weather")
        Lock -> pick(indo, "Jam, wallpaper, PIN, dan panel notifikasi", "Clock, wallpaper, PIN and notification panel")
        Control -> pick(indo, "Control Center, strip, dan Dynamic Island", "Control Center, strips and Dynamic Island")
        Appearance -> pick(indo, "Liquid Glass, blur, status bar, dan warna", "Liquid Glass, blur, status bar and colours")
        Animation -> pick(indo, "Buka-tutup aplikasi dan pindah halaman", "Opening, closing apps and page changes")
        Keyboard -> pick(indo, "Tema, suara, dan tampilan keyboard", "Keyboard theme, sound and look")
        Behavior -> pick(indo, "Gestur, menu tekan lama, dan bahasa", "Gestures, long-press menus and language")
        Backup -> pick(indo, "Simpan, pulihkan, dan terapkan tampilan", "Save, restore and apply a full look")
        About -> pick(indo, "Versi, pembaruan, lisensi, dan UI Lab", "Version, updates, license and UI Lab")
    }
}

/** A category opened from the settings home: its settings as one grouped card, each with a one-line explanation. */
@Composable
fun CategoryScreen(
    vm: SettingsViewModel,
    category: SettingsCategory,
    navigate: (SettingsRoute) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val language = LocalConfiguration.current.locales[0].language
    val indo = language == "in" || language == "id"
    val entries = settingsEntries(vm, indo, context, navigate).filter { it.category == category }
    SettingsPage(title = category.title(indo), onBack = onBack) {
        if (category == SettingsCategory.Keyboard) {
            item { KeyboardThemeCard(indo); Spacer(Modifier.height(16.dp)) }
        }
        if (category == SettingsCategory.About) {
            item { CheckUpdateTile(Modifier.fillMaxWidth()); Spacer(Modifier.height(16.dp)) }
        }
        item {
            SettingsCard {
                entries.forEach { e -> DetailNavRow(e.icon, e.title, e.subtitle, e.onClick) }
            }
        }
    }
}
