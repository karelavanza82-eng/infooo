package com.hoisly.launcher.ui.settings

import com.hoisly.launcher.ui.shape.iosCorner
import io.github.neoruaa.glasmio.icons.SfIcon
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import com.hoisly.launcher.ui.theme.rememberIosFling
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.onboarding.AppLogo
import com.hoisly.launcher.ui.onboarding.finishSetupItems
import com.hoisly.launcher.ui.onboarding.setupState
import io.github.neoruaa.glasmio.core.IosPageHorizontalPadding
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.scaffold.GlasmioFloatingSearch
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationBarWithTrailingItem
import io.github.neoruaa.glasmio.scaffold.glasmioNavigationScrollHint
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioNavigationScrollState
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import io.github.neoruaa.glasmio.ui.NavigationBarSurfaceHeight

/** Key of the detached search button; the four settings tabs use 0..3. */
private const val SEARCH_KEY = 4

/** iOS Settings tile: white glyph on a coloured continuous square. */
@Composable
private fun SettingsBadge(icon: String) {
    val color = when (icon) {
        "checkmark.circle.fill", "antenna.radiowaves.left.and.right", "externaldrive" -> Color(0xFF34C759)
        "bell.badge", "eye.slash" -> Color(0xFFFF3B30)
        "lock", "sparkles", "wand.and.stars", "books.vertical" -> Color(0xFF5856D6)
        "slider.horizontal.3", "gearshape", "keyboard", "doc.text", "list.bullet" -> Color(0xFF8E8E93)
        "cloud.sun", "flask", "hand.tap" -> Color(0xFFFF9500)
        "capsule.portrait" -> Color(0xFF3A3A3C)
        else -> Color(0xFF007AFF)
    }
    Box(
        Modifier.padding(end = 4.dp).size(29.dp).background(color, iosCorner(7.dp)),
        contentAlignment = Alignment.Center,
    ) {
        SfIcon(icon, null, size = 18.dp, tint = Color.White)
    }
}

/** A grouped list with an optional section title above it. */
private fun LazyListScope.destGroup(header: String?, dests: List<Dest>) {
    item {
        Column {
            if (header != null) GlasmioSectionTitle(header)
            GlasmioGroupedList {
                dests.forEachIndexed { index, d ->
                    GlasmioListRow(
                        title = d.title,
                        subtitle = d.subtitle,
                        detail = d.detail,
                        leading = { SettingsBadge(d.icon) },
                        showTopSeparator = index > 0,
                        trailing = d.trailing,
                        onClick = d.onClick,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/**
 * Settings home in Glasmio's iOS style: four tabs in the glass navigation bar, a detached search
 * button, and large-title pages of grouped rows. Search opens the floating search over the page.
 */
@Composable
fun MainSettingsScreen(vm: SettingsViewModel, actions: SettingsActions, navigate: (SettingsRoute) -> Unit) {
    val settings by vm.settings.state.collectAsStateWithLifecycle()
    val layout by vm.layout.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val context = LocalContext.current
    val indo = locale.language == "in" || locale.language == "id"
    val unfinished = finishSetupItems(actions.setupState()).size
    val entries = settingsSearchEntries(indo, context, navigate, SettingsStyle.Tile)

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by remember { mutableStateOf(TextFieldValue("")) }
    val listStates = listOf(rememberLazyListState(), rememberLazyListState(), rememberLazyListState(), rememberLazyListState())
    val navState = rememberGlasmioNavigationScrollState(listStates[tab])
    val backdrop = rememberLayerBackdrop()
    val barInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + NavigationBarSurfaceHeight + 8.dp

    val activity = { cls: String -> context.startActivity(Intent().setClassName(context, cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    val go = { route: SettingsRoute -> navigate(route) }

    // Row lists are built here: they read string resources, which a LazyListScope cannot.
    val finishList = if (unfinished > 0) {
        listOf(Dest("checkmark.circle.fill", stringResource(R.string.finish_setup_title), detail = unfinished.toString()) { go(SettingsRoute.FinishSetup) })
    } else emptyList()
    val permissionDest = Dest("checkmark.circle.fill", pick(indo, "Izinkan Semua", "Allow all permissions")) { activity("com.hoisly.launcher.PermissionsActivity") }
    val mainList = listOf(permissionDest) + mainDests(indo, activity, go)
    val homeList = homeDests(indo, (layout?.grid ?: vm.savedGrid()).toString(), go)
    val appearanceList = appearanceDests(indo, settings.dynamicColor, stringResource(settings.pageTransition.labelRes), { vm.settings.setDynamicColor(it) }, go)
    val behaviorList = behaviorDests(indo, locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }, settings.hiddenApps.size, go)
    val infoList = infoDests(indo, go)

    val tabs = listOf(
        GlasmioTabItem(0, pick(indo, "Utama", "Main"), SfSymbol.Gearshape),
        GlasmioTabItem(1, pick(indo, "Beranda", "Home"), if (tab == 1) SfSymbol.HouseFilled else SfSymbol.House),
        GlasmioTabItem(2, pick(indo, "Tampilan", "Appearance"), SfSymbol.Sparkles),
        GlasmioTabItem(3, pick(indo, "Lainnya", "More"), SfSymbol.Ellipsis),
    )

    GlasmioFloatingSearch(
        active = searching,
        query = query,
        onQueryChange = { query = it },
        onSearch = {},
        onDismiss = { searching = false; query = TextFieldValue("") },
        placeholder = pick(indo, "Cari pengaturan", "Search settings"),
        cancelLabel = pick(indo, "Batal", "Cancel"),
        backdrop = backdrop,
        handleBack = true,
        results = { padding -> SearchResults(filterSettingsEntries(entries, query.text), query.text, indo, padding) { searching = false; query = TextFieldValue("") } },
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop).nestedScroll(navState.nestedScrollConnection)) {
                when (tab) {
                    0 -> SettingsPage(stringResource(R.string.settings_title), null, listState = listStates[0], bottomPadding = barInset) {
                        item {
                            GlasmioGroupedList {
                                GlasmioListRow(
                                    title = stringResource(R.string.app_name),
                                    subtitle = stringResource(if (actions.isDefaultHome) R.string.default_home_active else R.string.default_home_select),
                                    leading = { AppLogo(size = 48.dp) },
                                    onClick = actions::requestDefaultHome,
                                    showTopSeparator = false,
                                )
                            }
                            Spacer(Modifier.height(20.dp))
                        }
                        item { TanyaSiriCard(indo, entries, navigate); Spacer(Modifier.height(20.dp)) }
                        if (finishList.isNotEmpty()) destGroup(null, finishList)
                        destGroup(null, mainList)
                        item { KeyboardThemeCard(indo); Spacer(Modifier.height(20.dp)) }
                    }
                    1 -> SettingsPage(pick(indo, "Layar Utama", "Home Screen"), null, listState = listStates[1], bottomPadding = barInset) {
                        destGroup(null, homeList)
                    }
                    2 -> SettingsPage(pick(indo, "Tampilan", "Appearance"), null, listState = listStates[2], bottomPadding = barInset) {
                        destGroup(null, appearanceList)
                    }
                    else -> SettingsPage(pick(indo, "Lainnya", "More"), null, listState = listStates[3], bottomPadding = barInset) {
                        destGroup(null, behaviorList)
                        item { CheckUpdateTile(Modifier.fillMaxWidth(), index = 26); Spacer(Modifier.height(20.dp)) }
                        destGroup(null, infoList)
                        item { CoffeeCard(indo); Spacer(Modifier.height(20.dp)) }
                    }
                }
            }
            if (!searching) {
                GlasmioNavigationBarWithTrailingItem(
                    items = tabs,
                    trailingItem = GlasmioTabItem(SEARCH_KEY, pick(indo, "Cari", "Search"), SfSymbol.Search),
                    selectedKey = tab,
                    onSelected = { key -> if (key == SEARCH_KEY) searching = true else tab = key },
                    onExpand = navState::expand,
                    compactProgress = navState.compactProgress,
                    backdrop = backdrop,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 8.dp)
                        .glasmioNavigationScrollHint(navState.scrollHintProgress)
                        .navigationBarsPadding(),
                )
            }
        }
    }
}

@Composable
private fun SearchResults(
    matches: List<SettingsSearchEntry>,
    text: String,
    indo: Boolean,
    padding: PaddingValues,
    onOpened: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = IosPageHorizontalPadding, end = IosPageHorizontalPadding,
            top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp,
        ), flingBehavior = rememberIosFling()
    ) {
        if (text.isBlank()) return@LazyColumn
        if (matches.isEmpty()) {
            item {
                GlasmioSectionTitle(pick(indo, "Tidak ada hasil untuk \"${text.trim()}\"", "No results for \"${text.trim()}\""), Modifier.alpha(0.9f))
            }
        } else {
            item {
                GlasmioGroupedList {
                    matches.forEachIndexed { index, e ->
                        GlasmioListRow(
                            title = e.title,
                            subtitle = e.subtitle,
                            systemName = e.icon,
                            showTopSeparator = index > 0,
                            onClick = { onOpened(); e.onClick() },
                        )
                    }
                }
            }
        }
    }
}
