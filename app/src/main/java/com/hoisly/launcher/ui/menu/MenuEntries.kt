package com.hoisly.launcher.ui.menu

import com.hoisly.launcher.ui.widgets.supportsTextColor
import com.hoisly.launcher.ui.widgets.supportsMediaBackground
import com.hoisly.launcher.data.WidgetTextColor
import android.content.pm.ShortcutInfo
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import android.app.Activity
import com.hoisly.launcher.AppBubbles
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.hoisly.launcher.MenuTarget
import com.hoisly.launcher.R
import com.hoisly.launcher.data.AppEntry
import com.hoisly.launcher.data.AppInfo
import com.hoisly.launcher.data.FolderEntry
import com.hoisly.launcher.data.HomeEntry
import com.hoisly.launcher.data.PageWidgetEntry
import com.hoisly.launcher.data.WidgetEntry
import com.hoisly.launcher.data.WidgetKind
import com.hoisly.launcher.data.WidgetStackEntry
import com.hoisly.launcher.settings.MenuAction
import com.hoisly.launcher.settings.SettingsState
import com.hoisly.launcher.ui.home.LauncherActions

/*
 * The rows of the long-press menu for an app, a folder or a widget; ContextMenuOverlay draws them.
 */

/** App Library actions of the menu: pinning and the category of an app. */
interface LibraryMenuActions {
    fun isPinned(app: AppInfo): Boolean
    fun togglePin(app: AppInfo)
    fun chooseCategory(app: AppInfo)
}

/** What is drawn on the left side of a menu row. */
internal sealed interface MenuIcon {
    data class Vector(val image: ImageVector) : MenuIcon
    data class Shortcut(val shortcut: ShortcutInfo) : MenuIcon
    data object MinusCircle : MenuIcon
}

/** One row of the menu. */
internal data class MenuItem(
    val label: String,
    val icon: MenuIcon,
    val destructive: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

@Composable
internal fun buildEntries(
    target: MenuTarget,
    settings: SettingsState,
    dockIsFull: Boolean,
    onDismiss: () -> Unit,
    onToggleDock: (HomeEntry) -> Unit,
    onHide: (AppInfo) -> Unit,
    onEditHome: () -> Unit,
    onRenameFolder: (FolderEntry, Rect) -> Unit,
    onEditFolderSize: (FolderEntry, Rect) -> Unit,
    onAddToHome: (AppInfo) -> Unit,
    library: LibraryMenuActions,
    actions: LauncherActions,
    onEditIconPack: (AppInfo) -> Unit = {},
    onTileColor: (AppInfo) -> Unit = {},
): List<MenuItem> {
    val entry = target.entry
    val folder = entry as? FolderEntry
    val app = (entry as? AppEntry)?.app
    if (folder == null && app == null) return emptyList()
    val context = LocalContext.current
    val menuItems = menuActionsFor(folder != null, target.onHome, settings.hiddenMenuActions, settings.layoutLocked, target.inLibrary).flatMap { action ->
        when (action) {
            MenuAction.Shortcuts -> target.shortcuts.map { shortcut ->
                MenuItem(
                    label = (shortcut.shortLabel ?: shortcut.longLabel ?: "").toString(),
                    icon = MenuIcon.Shortcut(shortcut),
                    onClick = { onDismiss(); actions.launchShortcut(shortcut, target.iconBounds) },
                )
            }
            MenuAction.RenameFolder -> listOf(
                MenuItem(stringResource(R.string.menu_rename_folder), MenuIcon.Vector(Icons.Outlined.Edit)) {
                    onRenameFolder(folder!!, target.iconBounds)
                },
            )
            MenuAction.AddToHome -> listOf(
                MenuItem(stringResource(R.string.menu_add_to_home), MenuIcon.Vector(Icons.Outlined.AddBox)) { onAddToHome(app!!) },
            )
            MenuAction.LibraryPin -> listOf(
                if (library.isPinned(app!!)) {
                    MenuItem(stringResource(R.string.menu_library_unpin), MenuIcon.Vector(Icons.Outlined.PushPin)) { library.togglePin(app) }
                } else {
                    MenuItem(stringResource(R.string.menu_library_pin), MenuIcon.Vector(Icons.Outlined.PushPin)) { library.togglePin(app) }
                },
            )
            MenuAction.LibraryCategory -> listOf(
                MenuItem(stringResource(R.string.menu_library_category), MenuIcon.Vector(Icons.Outlined.Folder)) { library.chooseCategory(app!!) },
            )
            MenuAction.AppInfo -> listOf(
                MenuItem(stringResource(R.string.menu_app_info), MenuIcon.Vector(Icons.Outlined.Info)) {
                    onDismiss(); actions.openAppInfo(app!!)
                },
            )
            MenuAction.Dock -> listOf(
                when {
                    target.inDock -> MenuItem(stringResource(R.string.menu_remove_from_dock), MenuIcon.Vector(Icons.Outlined.Close)) {
                        onToggleDock(entry)
                    }
                    dockIsFull -> MenuItem(stringResource(R.string.menu_dock_full), MenuIcon.Vector(Icons.Outlined.Star), enabled = false) {}
                    else -> MenuItem(stringResource(R.string.menu_add_to_dock), MenuIcon.Vector(Icons.Outlined.Star)) {
                        onToggleDock(entry)
                    }
                },
            )
            MenuAction.HideApp -> listOf(
                MenuItem(stringResource(R.string.menu_hide_app), MenuIcon.Vector(Icons.Outlined.VisibilityOff)) { onHide(app!!) },
            )
            MenuAction.EditHome -> listOf(
                MenuItem(stringResource(R.string.menu_edit_home), MenuIcon.Vector(Icons.Outlined.Apps)) { onEditHome() },
            )
            MenuAction.RemoveApp -> listOf(
                MenuItem(stringResource(R.string.menu_remove_app), MenuIcon.MinusCircle, destructive = true) {
                    onDismiss(); actions.uninstall(app!!)
                },
            )
        }
    }
    if (folder != null) {
        return if (settings.layoutLocked) menuItems else menuItems + MenuItem(
            label = "Edit Size / Edit Ukuran",
            icon = MenuIcon.Vector(Icons.Outlined.Edit),
            onClick = { onEditFolderSize(folder, target.iconBounds) },
        )
    }
    if (app == null) return menuItems
    // "Edit icon pack": pick one of the icon packs installed on the phone, then an icon from it, for this app only.
    val editIconPack = MenuItem(
        label = "Edit icon pack",
        icon = MenuIcon.Vector(Icons.Outlined.Image),
        onClick = { onDismiss(); onEditIconPack(app) },
    )
    val removeAt = menuItems.indexOfFirst { it.destructive }.let { if (it < 0) menuItems.size else it }
    val withEdit = menuItems.toMutableList().apply { add(removeAt, editIconPack) }
    withEdit.add(removeAt, MenuItem(label = "Warna tile", icon = MenuIcon.Vector(Icons.Outlined.Edit), onClick = { onDismiss(); onTileColor(app) }))
    // Muncul hanya saat aplikasi ini sedang punya badge.
    val badgeShown = (com.hoisly.launcher.ui.icon.LocalBadges.current?.counts?.value?.get(app.badgeKey) ?: 0L) > 0L
    val resetBadge = if (!badgeShown) emptyList() else listOf(
        MenuItem(label = "Reset badge", icon = MenuIcon.Vector(Icons.Outlined.Close)) {
            onDismiss()
            com.hoisly.launcher.island.NotificationBadgeFeed.reset(context, app.badgeKey)
        },
    )
    return withEdit + resetBadge + MenuItem(
        label = "Open in bubble",
        icon = MenuIcon.Vector(Icons.Outlined.Layers),
        onClick = {
            onDismiss()
            val fallback = { actions.launch(app, target.iconBounds) }
            val activity = context as? Activity
            if (activity != null) AppBubbles.openOrSetup(activity, app, fallback) else fallback()
        },
    )
}

@Composable
internal fun widgetEntries(widget: PageWidgetEntry, hidden: Set<MenuAction>, locked: Boolean, onEditHome: () -> Unit, actions: WidgetMenuActions): List<MenuItem> {
    val stack = widget as? WidgetStackEntry
    // In a stack, the photo choice applies to the widget being shown.
    val shown = stack?.currentItem ?: widget
    return listOfNotNull(
        // A locked layout keeps only what changes no arrangement: the photo of a photo widget.
        MenuItem(stringResource(R.string.stack_edit), MenuIcon.Vector(Icons.Outlined.Layers)) { actions.editStack(widget.id) }
            .takeIf { stack != null && !locked },
        MenuItem(stringResource(R.string.widget_choose_photo), MenuIcon.Vector(Icons.Outlined.Image)) {
            actions.pickPhoto(shown.id)
        }.takeIf { shown is WidgetEntry && shown.kind == WidgetKind.Photo },
        // Every other widget (calendar, clock, weather, battery ...) can take a photo or a video as its background.
        MenuItem(
            if ((shown as? WidgetEntry)?.photo == null) "Latar foto / video" else "Ganti latar foto / video",
            MenuIcon.Vector(Icons.Outlined.Image),
        ) { actions.pickPhoto(shown.id) }.takeIf { shown is WidgetEntry && shown.kind.supportsMediaBackground },
        MenuItem("Hapus latar foto / video", MenuIcon.Vector(Icons.Outlined.Image), destructive = true) {
            actions.clearPhoto(shown.id)
        }.takeIf { shown is WidgetEntry && shown.kind.supportsMediaBackground && shown.photo != null },
        (shown as? WidgetEntry)?.let { widgetEntry ->
            MenuItem("Ubah warna widget", MenuIcon.Vector(Icons.Outlined.Edit)) { actions.editColors(widgetEntry.id) }
        },
        (shown as? WidgetEntry)?.takeIf { it.kind == com.hoisly.launcher.data.WidgetKind.DigitalClock }?.let { widgetEntry ->
            MenuItem(stringResource(R.string.digital_clock_choose_city), MenuIcon.Vector(Icons.Outlined.Edit)) { actions.chooseCity(widgetEntry.id) }
        },
        MenuItem(stringResource(R.string.menu_edit_home), MenuIcon.Vector(Icons.Outlined.Apps)) { onEditHome() }
            .takeIf { MenuAction.EditHome !in hidden && !locked },
        MenuItem(stringResource(if (stack != null) R.string.stack_remove else R.string.widget_remove), MenuIcon.MinusCircle, destructive = true) {
            actions.remove(widget.id)
        }.takeIf { !locked },
    )
}
