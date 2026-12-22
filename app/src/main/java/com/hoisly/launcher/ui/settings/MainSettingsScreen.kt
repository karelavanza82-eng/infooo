package com.hoisly.launcher.ui.settings

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import io.github.neoruaa.glasmio.icons.SfIcon
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle

/** A grouped list with an optional section title above it. */
private fun LazyListScope.destGroup(header: String?, dests: List<Dest>) {
    item {
        Column {
            if (header != null) GlasmioSectionTitle(header)
            GlasmioGroupedList {
                dests.forEachIndexed { index, d ->
                    GlasmioListRow(
                        title = d.title,
                        detail = d.detail,
                        systemName = d.icon,
                        showTopSeparator = index > 0,
                        trailing = d.trailing,
                        onClick = d.onClick,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Beranda pengaturan gaya iOS: judul besar, kolom cari, lalu satu daftar panjang berkelompok. */
@Composable
fun MainSettingsScreen(vm: SettingsViewModel, actions: SettingsActions, navigate: (SettingsRoute) -> Unit) {
    val settings by vm.settings.state.collectAsStateWithLifecycle()
    val layout by vm.layout.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val context = LocalContext.current
    val indo = locale.language == "in" || locale.language == "id"
    val unfinished = finishSetupItems(actions.setupState()).size
    val entries = settingsSearchEntries(indo, context, navigate, SettingsStyle.Tile)

    var searching by rememberSaveable { mutableStateOf(false) }
    var query by remember { mutableStateOf(TextFieldValue("")) }
    val listState = rememberLazyListState()
    val backdrop = rememberLayerBackdrop()

    val activity = { cls: String -> context.startActivity(Intent().setClassName(context, cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    val go = { route: SettingsRoute -> navigate(route) }

    // Row lists are built here: they read string resources, which a LazyListScope cannot.
    val finishList = if (unfinished > 0) {
        listOf(Dest("checkmark.circle.fill", stringResource(R.string.finish_setup_title), detail = unfinished.toString()) { go(SettingsRoute.FinishSetup) })
    } else emptyList()
    val permissionDest = Dest("checkmark.circle.fill", pick(indo, "Izinkan Semua", "Allow all permissions")) { activity("com.hoisly.launcher.PermissionsActivity") }
    val all = mainDests(indo, activity, go)
    val systemList = all.take(6)
    val dataList = all.drop(6)
    val homeList = homeDests(indo, (layout?.grid ?: vm.savedGrid()).toString(), go)
    val appearanceList = appearanceDests(indo, settings.dynamicColor, stringResource(settings.pageTransition.labelRes), { vm.settings.setDynamicColor(it) }, go)
    val behaviorList = behaviorDests(indo, locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }, settings.hiddenApps.size, go)
    val infoList = infoDests(indo, go)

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
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
            SettingsPage(stringResource(R.string.settings_title), null, listState = listState) {
                item {
                    Row(
                        Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1C1C1E)).clickable { searching = true }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SfIcon(SfSymbol.Search, null, size = 17.dp, tint = Color(0xFF8E8E93))
                        Spacer(Modifier.width(6.dp))
                        Text(pick(indo, "Cari", "Search"), color = Color(0xFF8E8E93), fontSize = 17.sp)
                    }
                    Spacer(Modifier.height(16.dp))
                }
                item {
                    GlasmioGroupedList {
                        GlasmioListRow(
                            title = stringResource(R.string.app_name),
                            subtitle = stringResource(if (actions.isDefaultHome) R.string.default_home_active else R.string.default_home_select),
                            leading = { AppLogo(size = 60.dp) },
                            onClick = actions::requestDefaultHome,
                            showTopSeparator = false,
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
                destGroup(null, finishList + permissionDest)
                destGroup(null, systemList)
                destGroup(null, homeList)
                destGroup(null, appearanceList)
                destGroup(null, behaviorList)
                destGroup(null, dataList)
                item { CheckUpdateTile(Modifier.fillMaxWidth(), index = 26); Spacer(Modifier.height(24.dp)) }
                destGroup(null, infoList)
                item { CoffeeCard(indo); Spacer(Modifier.height(24.dp)) }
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
        ),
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
