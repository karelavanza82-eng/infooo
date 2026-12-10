package com.hoisly.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.settings.PageTransition
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.onboarding.AppLogo
import com.hoisly.launcher.ui.onboarding.finishSetupItems
import com.hoisly.launcher.ui.onboarding.setupState
import com.hoisly.launcher.ui.theme.Tokens
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Settings home in the Glasmio style: a black page, a hero card over the blurred wallpaper and one
 * card per category ("Explore settings"). A floating bar switches between the home, the full list
 * and the about page, and opens the search. Every card leads to a page of the same look.
 */
@Composable
fun MainSettingsScreen(
    vm: SettingsViewModel,
    actions: SettingsActions,
    navigate: (SettingsRoute) -> Unit,
    openCategory: (SettingsCategory) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val context = LocalContext.current
    val indo = locale.language == "in" || locale.language == "id"
    val unfinished = finishSetupItems(actions.setupState()).size
    var tab by rememberSaveable { mutableStateOf(MainTab.Home) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val entries = settingsEntries(vm, indo, context, navigate)

    SettingsPage(
        title = stringResource(R.string.settings_title),
        onBack = null,
        bottomBar = {
            SettingsBottomBar(
                tab = tab,
                searching = searching,
                indo = indo,
                onTab = { tab = it; searching = false },
                onSearch = { searching = !searching; if (!searching) query = "" },
            )
        },
    ) {
        if (searching) {
            item { SettingsSearchField(query, indo, onChange = { query = it }) }
            val results = filterSettingsEntries(entries, query)
            if (query.isNotBlank() && results.isEmpty()) {
                item {
                    Text(
                        pick(indo, "Tidak ada pengaturan yang cocok dengan \"${query.trim()}\"", "No settings match \"${query.trim()}\""),
                        color = SettingsStyle.SecondaryText, fontSize = 15.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 18.dp),
                    )
                }
            } else if (results.isNotEmpty()) {
                item { SettingsCard { results.forEach { e -> DetailNavRow(e.icon, e.title, e.subtitle, e.onClick) } } }
            }
            return@SettingsPage
        }
        when (tab) {
            MainTab.Home -> {
                item { HeroCard(actions.isDefaultHome, indo, onClick = actions::requestDefaultHome) }
                // Donation card right under the hero, where everybody sees it.
                item { Spacer(Modifier.height(16.dp)) }
                item { CoffeeCard(indo) }
                if (unfinished > 0) {
                    item { Spacer(Modifier.height(16.dp)) }
                    item { FinishSetupBanner(unfinished) { navigate(SettingsRoute.FinishSetup) } }
                }
                item { SectionHeader(pick(indo, "Jelajahi pengaturan", "Explore settings")) }
                SettingsCategory.entries.forEach { category ->
                    item(key = "category_${category.name}") {
                        SettingsCategoryCard(category, indo, onClick = { openCategory(category) })
                        Spacer(Modifier.height(14.dp))
                    }
                }
            }
            MainTab.All -> SettingsCategory.entries.forEach { category ->
                val rows = entries.filter { it.category == category }
                if (rows.isEmpty()) return@forEach
                item(key = "header_${category.name}") { SectionHeader(category.title(indo)) }
                item(key = "rows_${category.name}") {
                    SettingsCard { rows.forEach { e -> DetailNavRow(e.icon, e.title, e.subtitle, e.onClick) } }
                }
            }
            MainTab.About -> {
                item { CheckUpdateTile(Modifier.fillMaxWidth()) }
                item { Spacer(Modifier.height(16.dp)) }
                item {
                    SettingsCard {
                        entries.filter { it.category == SettingsCategory.About }
                            .forEach { e -> DetailNavRow(e.icon, e.title, e.subtitle, e.onClick) }
                    }
                }
            }
        }
    }
}

/**
 * Big card over the blurred wallpaper with a frosted plate inside, like "Materials" in the Glasmio
 * sample. It shows the app and whether it is the default home, and asks to become it when tapped.
 */
@Composable
private fun HeroCard(isDefaultHome: Boolean, indo: Boolean, onClick: () -> Unit) {
    val glass = LocalGlassSource.current
    val outer = RoundedCornerShape(40.dp)
    val plate = RoundedCornerShape(32.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(232.dp)
            .clip(outer)
            .drawBehind {
                if (glass != null) {
                    val image = glass.image
                    // Fill the card with the wallpaper, cropping the middle so it is not stretched.
                    val scale = max(size.width / image.width, size.height / image.height)
                    val srcW = (size.width / scale).roundToInt().coerceIn(1, image.width)
                    val srcH = (size.height / scale).roundToInt().coerceIn(1, image.height)
                    drawImage(
                        image = image,
                        srcOffset = IntOffset((image.width - srcW) / 2, (image.height - srcH) / 2),
                        srcSize = IntSize(srcW, srcH),
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                        filterQuality = FilterQuality.Medium,
                    )
                    drawRect(Color.Black.copy(alpha = 0.28f))
                } else {
                    drawRect(Brush.verticalGradient(listOf(Color(0xFF3A3F70), Color(0xFF0B0E26))))
                }
            }
            .border(0.8.dp, Color.White.copy(alpha = 0.10f), outer)
            .padding(horizontal = 18.dp, vertical = 30.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(plate)
                .background(Color.White.copy(alpha = 0.14f))
                .border(1.dp, Color.White.copy(alpha = 0.22f), plate)
                .bouncyClick(onClick)
                .padding(horizontal = 20.dp, vertical = 22.dp)
                .align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppLogo(size = 64.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.app_name), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(
                    stringResource(if (isDefaultHome) R.string.default_home_active else R.string.default_home_select),
                    color = Color.White.copy(alpha = 0.86f), fontSize = 15.sp, maxLines = 2,
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = pick(indo, "Jadikan layar utama", "Set as home"), tint = Color.White, modifier = Modifier.size(30.dp))
        }
    }
}

/** One category of the "Explore settings" list: blue glyph, title and a line of what is inside. */
@Composable
private fun SettingsCategoryCard(category: SettingsCategory, indo: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(32.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .bouncyClick(onClick)
            .clip(shape)
            .background(SettingsStyle.SolidCard)
            .border(0.8.dp, SettingsStyle.CardStroke, shape)
            .padding(horizontal = 24.dp, vertical = 22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(category.icon, contentDescription = null, tint = SettingsStyle.Accent, modifier = Modifier.size(34.dp))
            Spacer(Modifier.weight(1f))
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SettingsStyle.Chevron, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(category.title(indo), color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(category.subtitle(indo), color = SettingsStyle.SecondaryText, fontSize = 16.sp, lineHeight = 21.sp, maxLines = 2)
    }
}

/** "Finish setting up" banner with a red badge: the onboarding steps the user skipped. */
@Composable
private fun FinishSetupBanner(count: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .bouncyClick(onClick)
            .clip(shape)
            .background(SettingsStyle.SolidCard)
            .border(0.8.dp, SettingsStyle.CardStroke, shape)
            .padding(horizontal = 22.dp, vertical = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp).background(Tokens.Destructive, CircleShape), contentAlignment = Alignment.Center) {
            Text(count.toString(), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.width(14.dp))
        Text(
            stringResource(R.string.finish_setup_title),
            color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SettingsStyle.Chevron, modifier = Modifier.size(26.dp))
    }
}

/** Display name of a page transition. */
val PageTransition.labelRes: Int
    get() = when (this) {
        PageTransition.Default -> R.string.effect_default
        PageTransition.Rotation -> R.string.effect_rotation
        PageTransition.Flip -> R.string.effect_flip
        PageTransition.ZoomIn -> R.string.effect_zoom_in
        PageTransition.Alpha -> R.string.effect_alpha
    }
