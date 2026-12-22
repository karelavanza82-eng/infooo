package com.hoisly.launcher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R
import io.github.neoruaa.glasmio.scaffold.GlasmioPinnedListPage

/**
 * Common frame of a settings screen: Glasmio's iOS page with a large title that collapses into
 * the glass navigation bar, a glass back button on sub pages and an optional trailing [action].
 * Rows are grouped in [SettingsCard]s, which use Glasmio's grouped-list material.
 */
@Composable
fun SettingsPage(
    title: String,
    onBack: (() -> Unit)?,
    action: (@Composable () -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    bottomPadding: Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
    content: LazyListScope.() -> Unit,
) {
    val actions: @Composable RowScope.() -> Unit = if (action != null) ({ action() }) else ({})
    CompositionLocalProvider(LocalSettingsSurface provides SettingsSurface.Glass) {
        GlasmioPinnedListPage(
            title = title,
            bottomPadding = bottomPadding,
            listState = listState,
            // The cards and section titles own their spacing, like the iOS grouped list.
            verticalArrangement = Arrangement.spacedBy(0.dp),
            onNavigateBack = onBack,
            navigateBackContentDescription = stringResource(R.string.action_back),
            navigateBackLabel = stringResource(R.string.settings_title),
            actions = actions,
            backgroundColor = androidx.compose.ui.graphics.Color.Black,
            content = content,
        )
    }
}
