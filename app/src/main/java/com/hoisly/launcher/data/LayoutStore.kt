package com.hoisly.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.core.content.edit
import androidx.core.net.toUri
import com.hoisly.launcher.R
import com.hoisly.launcher.settings.LauncherSettings
import com.hoisly.launcher.ui.icon.IosIconPack
import java.io.File

/**
 * Persists the home screen layout (pages, dock, folders) as JSON in the app's files dir.
 * A small JSON file is plenty for a few hundred items and keeps the project dependency-free.
 */
class LayoutStore(private val context: Context) {
    private val file = LayoutFile(File(context.filesDir, FILE_NAME))

    /** The saved layout, or null on first launch. */
    fun load(): LayoutData? = file.read(legacyGrid())

    fun save(layout: LayoutData): Unit = file.write(layout)

    /**
     * Grid of layouts saved before the grid was part of the layout file: four columns and the
     * rows chosen in the settings of those versions. Also the grid of a fresh install.
     */
    fun legacyGrid(): GridSpec =
        LauncherSettings.legacyGridRows(context)?.let { GridSpec.home(GridSpec.LEGACY_COLUMNS, it) } ?: GridSpec.Default

    /**
     * First-launch layout, like an iPhone: digital clock and agenda widgets on top, a fixed
     * first page, the other apps after it, and a dock of phone, browser, messages and Pinterest.
     * Respects a dock saved by older versions.
     */
    fun initialLayout(apps: List<AppInfo>): LayoutData {
        val dockKeys = legacyDockKeys() ?: defaultDock(apps)
        val dock = dockKeys.filter { key -> apps.any { it.key == key } }.take(DEFAULT_DOCK_CAPACITY)
        // Page 1 is fixed (4 x 4 under the widgets); every other app starts on page 2.
        val free = apps.filter { it.key !in dock }.toMutableList()
        val first = HOME_SLOTS.mapNotNull { candidates ->
            candidates.firstNotNullOfOrNull { pkg -> free.firstOrNull { it.packageName == pkg } }?.also { free.remove(it) }
        }
        val rest = free.sortedBy { IosIconPack.homeRank(it.packageName) }
        val page1: List<HomeItem> = DEFAULT_HOME_WIDGETS + first.map { AppItem(it.key) }
        val page2: List<HomeItem> = rest.map { AppItem(it.key) }
        val pages = if (page2.isEmpty()) listOf(page1) else listOf(page1, page2)
        return LayoutData(pages = pages, dock = dock.map(::AppItem), grid = legacyGrid()).normalized()
    }

    /** Dock saved by v0.1 in SharedPreferences, migrated once into the layout file. */
    private fun legacyDockKeys(): List<String>? {
        val prefs = context.getSharedPreferences("layout", Context.MODE_PRIVATE)
        val keys = prefs.getString("dock", null)?.split('\n')?.filter { it.isNotEmpty() }
        if (keys != null) prefs.edit { remove("dock") }
        return keys
    }

    private fun defaultDock(apps: List<AppInfo>): List<String> {
        val pm = context.packageManager
        fun keyFor(intent: Intent): String? {
            val pkg = pm.resolveActivity(intent, 0)?.activityInfo?.packageName
                ?: pm.queryIntentActivities(intent, 0).firstOrNull()?.activityInfo?.packageName
            return apps.firstOrNull { it.packageName == pkg }?.key
        }
        // Phone, browser (Safari's place), Messages, then Pinterest.
        val first = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_VIEW, "https://example.com".toUri()),
            Intent(Intent.ACTION_SENDTO, "smsto:".toUri()),
        ).mapNotNull(::keyFor)
        val pinterest = apps.firstOrNull { it.packageName == "com.pinterest" }?.key
        return (first + listOfNotNull(pinterest)).distinct()
    }

    /**
     * Name for a new folder, like iOS: the Play Store category of the app it was created
     * from ("Games", "Productivity", …), localized by the system; "Folder" otherwise.
     */
    fun folderNameFor(app: AppInfo?): String {
        val category = app?.info?.applicationInfo?.category ?: ApplicationInfo.CATEGORY_UNDEFINED
        return ApplicationInfo.getCategoryTitle(context, category)?.toString()
            ?: context.getString(R.string.folder_default_name)
    }

    companion object {
        private const val FILE_NAME = "layout.json"

        /** First page in reading order; each slot takes the first installed candidate. */
        private val HOME_SLOTS: List<List<String>> = listOf(
            // FaceTime, Email, Photo, Kamera
            listOf("com.google.android.apps.tachyon", "com.whatsapp"),
            listOf("com.google.android.gm", "com.samsung.android.email.provider", "com.android.email"),
            listOf("com.google.android.apps.photos", "com.sec.android.gallery3d", "com.miui.gallery", "com.android.gallery3d"),
            listOf("com.android.camera", "com.android.camera2", "com.google.android.GoogleCamera", "com.sec.android.app.camera", "com.mediatek.camera"),
            // Kalender, Jam, Catatan, Maps
            listOf("com.google.android.calendar", "com.samsung.android.calendar", "com.android.calendar"),
            listOf("com.google.android.deskclock", "com.sec.android.app.clockpackage", "com.android.deskclock"),
            listOf("com.google.android.keep", "com.samsung.android.app.notes", "com.miui.notes"),
            listOf("com.google.android.apps.maps"),
            // Kalkulator, TV, Pengaturan, App Store
            listOf("com.google.android.calculator", "com.sec.android.app.popupcalculator", "com.miui.calculator", "com.android.calculator2"),
            listOf("com.google.android.videos", "com.google.android.youtube"),
            listOf("com.android.settings"),
            listOf("com.android.vending"),
            // Kesehatan, Wallet, Pengingat, Cuaca
            listOf("com.sec.android.app.shealth", "com.google.android.apps.fitness", "com.mi.health"),
            listOf("com.google.android.apps.walletnfcrel", "com.samsung.android.spay"),
            listOf("com.google.android.apps.tasks", "com.samsung.android.app.reminder"),
            listOf("com.sec.android.daemonapp", "com.miui.weather2", "com.google.android.apps.weather", "com.coloros.weather2"),
        )

        /** Whether a Home Screen layout was ever saved on this install. */
        fun hasSavedLayout(context: Context): Boolean = File(context.filesDir, FILE_NAME).exists()
    }
}
