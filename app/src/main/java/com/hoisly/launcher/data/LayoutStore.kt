package com.hoisly.launcher.data

import android.content.Context
import android.content.pm.ApplicationInfo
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
     * First-launch layout: the digital clock and sun widgets, the fixed [HomeSlot] icons and dock. The phone's other
     * apps start on page 2; the ones a slot already opens stay out so they don't show twice.
     */
    fun initialLayout(apps: List<AppInfo>): LayoutData {
        val bySlot = apps.filter { it.slot != null }.associateBy { it.slot }
        fun items(slots: List<HomeSlot>) = slots.mapNotNull { bySlot[it]?.key }.map(::AppItem)
        val claimed = HomeSlot.entries.mapNotNullTo(HashSet()) { it.installedPackage(context) }
        val (covered, others) = apps.filter { it.slot == null }.partition { it.packageName in claimed }
        val page1: List<HomeItem> = DEFAULT_HOME_WIDGETS + items(HomeSlot.HOME)
        val page2: List<HomeItem> = others.sortedBy { IosIconPack.homeRank(it.packageName) }.map { AppItem(it.key) }
        val pages = if (page2.isEmpty()) listOf(page1) else listOf(page1, page2)
        return LayoutData(
            pages = pages,
            dock = items(HomeSlot.DOCK),
            removed = covered.mapTo(mutableSetOf()) { it.key },
            grid = legacyGrid(),
        ).normalized()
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

        /** Whether a Home Screen layout was ever saved on this install. */
        fun hasSavedLayout(context: Context): Boolean = File(context.filesDir, FILE_NAME).exists()
    }
}
