package com.hoisly.launcher.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R
import com.hoisly.launcher.data.AppInfo
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import com.hoisly.launcher.island.IslandGrants
import com.hoisly.launcher.settings.BadgeStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.settings.SettingsState
import com.hoisly.launcher.ui.icon.AppIconImage
import com.hoisly.launcher.ui.icon.IconAppearance
import com.hoisly.launcher.ui.icon.IconLabel
import com.hoisly.launcher.ui.shape.IconShape
import com.hoisly.launcher.ui.theme.Tokens

/**
 * Live preview of real app icons at real size, drawn by the same loader as the home screen (so
 * in the saved appearance). [scale], [corner] and [labelScale] may be unsaved values while a
 * slider is dragged: the bitmap keeps the saved [savedScale] until then, and the new shape is
 * clipped on top. Shared by Settings › Icons, the sizes of each area and the onboarding.
 */
@Composable
fun IconPreviewRow(
    apps: List<AppInfo>,
    settings: SettingsState,
    scale: Float = settings.iconScale,
    corner: Float = settings.iconCorner,
    savedScale: Float = settings.iconScale,
    labelScale: Float = settings.labelScale,
    showLabels: Boolean = settings.showLabels,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(PREVIEW_MAX_ICON + 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        apps.forEach { app ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                AppIconImage(app, Modifier.clip(IconShape(corner)), size = (Tokens.IconSize * scale).coerceAtMost(PREVIEW_MAX_ICON), renderSize = (Tokens.IconSize * savedScale).coerceAtMost(PREVIEW_MAX_ICON))
                if (showLabels) {
                    Spacer(Modifier.height(6.dp))
                    IconLabel(settings.customLabels[app.key] ?: app.label, scale = labelScale)
                }
            }
        }
    }
}

/** The preview never draws an icon bigger than this, so 300% still fits the card. */
private val PREVIEW_MAX_ICON = 112.dp

/** Default / Dark / Tinted / Automatic as check rows, for use inside a [SettingsCard]. */
@Composable
fun IconAppearanceRows(selected: IconAppearance, onSelect: (IconAppearance) -> Unit) {
    listOf(IconAppearance.Default, IconAppearance.Dark, IconAppearance.Clear, IconAppearance.Tinted).forEach { appearance ->
        CheckRow(stringResource(appearance.labelRes), selected == appearance, onClick = { onSelect(appearance) })
    }
}

/**
 * Badge style choices and, while badges are on, the one notification access the Island also
 * uses: allowed or not, and reconnecting a granted listener the system didn't bind.
 */
@Composable
fun BadgeRows(
    selected: BadgeStyle,
    grants: IslandGrants,
    actions: SettingsActions,
    color: com.hoisly.launcher.settings.BadgeColor = com.hoisly.launcher.settings.BadgeColor.Red,
    onColor: (com.hoisly.launcher.settings.BadgeColor) -> Unit = {},
    onEditCustom: () -> Unit = {},
    onSelect: (BadgeStyle) -> Unit,
) {
    BadgeStyle.entries.forEach { style ->
        CheckRow(stringResource(style.labelRes), selected == style, onClick = { onSelect(style) })
    }
    if (selected == BadgeStyle.Off) return
    if (selected == BadgeStyle.Custom) {
        NavRow(Icons.Rounded.Notifications, "Edit jumlah per aplikasi", onEditCustom, tileColor = SettingsStyle.Tile.Red)
    }
    val badgeContext = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) { com.hoisly.launcher.island.NotificationBadgeFeed.load(badgeContext) }
    val follow = com.hoisly.launcher.island.NotificationBadgeFeed.follow.collectAsStateWithLifecycle().value
    CheckRow("Tampil hanya saat ada notif", follow, onClick = { com.hoisly.launcher.island.NotificationBadgeFeed.setFollow(badgeContext, true) })
    CheckRow("Selalu tampil, tidak reset otomatis", !follow, onClick = { com.hoisly.launcher.island.NotificationBadgeFeed.setFollow(badgeContext, false) })
    NavRow(Icons.Rounded.Notifications, "Reset semua badge", { com.hoisly.launcher.island.NotificationBadgeFeed.reset(badgeContext, null) }, tileColor = SettingsStyle.Tile.Red)
    // Colour of the badge box: classic red, or the system colour of the wallpaper (the number is darker than the box).
    CheckRow("Warna badge: Merah", color == com.hoisly.launcher.settings.BadgeColor.Red, onClick = { onColor(com.hoisly.launcher.settings.BadgeColor.Red) })
    CheckRow("Warna badge: Sistem (ikut wallpaper)", color == com.hoisly.launcher.settings.BadgeColor.System, onClick = { onColor(com.hoisly.launcher.settings.BadgeColor.System) })
    CheckRow("Warna badge: Clear (kaca)", color == com.hoisly.launcher.settings.BadgeColor.Clear, onClick = { onColor(com.hoisly.launcher.settings.BadgeColor.Clear) })
    NavRow(Icons.Rounded.Notifications, stringResource(R.string.badges_access), actions::requestIslandMusicAccess,
        value = stringResource(if (grants.notifications) R.string.island_allowed else R.string.island_allow), tileColor = SettingsStyle.Tile.Red)
    if (grants.notifications && !grants.connected) {
        NavRow(Icons.Rounded.Notifications, stringResource(R.string.badges_connect), actions::reconnectIsland, tileColor = SettingsStyle.Tile.Red)
    }
}

private val BadgeStyle.labelRes: Int
    get() = when (this) {
        BadgeStyle.Off -> R.string.badges_off
        BadgeStyle.Number -> R.string.badges_number
        BadgeStyle.Dot -> R.string.badges_dot
        BadgeStyle.Custom -> R.string.badges_custom
    }

private val IconAppearance.labelRes: Int
    get() = when (this) {
        IconAppearance.Default -> R.string.icons_appearance_default
        IconAppearance.Dark -> R.string.icons_appearance_dark
        IconAppearance.Tinted -> R.string.icons_appearance_tinted
        IconAppearance.Auto -> R.string.icons_appearance_auto
        IconAppearance.Light -> R.string.icons_appearance_light
        IconAppearance.Clear -> R.string.icons_appearance_clear
    }
