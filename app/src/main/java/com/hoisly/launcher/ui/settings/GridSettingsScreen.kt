package com.hoisly.launcher.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.R
import com.hoisly.launcher.data.GridSpec
import com.hoisly.launcher.settings.GridAlignment
import com.hoisly.launcher.settings.GridMargins
import com.hoisly.launcher.settings.WidgetGridPrefs
import com.hoisly.launcher.ui.home.HomePreview
import com.hoisly.launcher.ui.shape.ContinuousRoundedShape
import com.hoisly.launcher.ui.shape.shapeBorder
import com.hoisly.launcher.ui.theme.LocalAccent
import com.hoisly.launcher.ui.theme.Tokens
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Everything the Screen Grid page edits before "Apply". */
private data class GridDraft(val grid: GridSpec, val margins: GridMargins, val widgets: WidgetGridPrefs)

/**
 * The home grid, in two folded blocks: the widgets' own settings (sides, distance from the status bar, gap between widgets,
 * row height, gap down to the icons) and the icons' own (columns, rows, sides, distance from the status bar, row gap).
 * Tap the arrow of a block to open it. There is a live preview of the user's own home screen; nothing is written until
 * "Apply"; Back and "Cancel" leave everything as it was. A grid some widget doesn't fit can't be applied.
 */
@Composable
fun GridSettingsScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val settings by vm.settings.state.collectAsStateWithLifecycle()
    val apps by vm.repository.apps.collectAsStateWithLifecycle()
    val wallpaper by vm.wallpaper.collectAsStateWithLifecycle()
    val layout by vm.layout.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val saved = GridDraft(layout?.grid ?: vm.savedGrid(), settings.gridMargins, settings.widgetGrid)
    // Null until the user changes something: the page follows the saved values until then.
    var edited by remember { mutableStateOf<GridDraft?>(null) }
    val draft = edited ?: saved
    val preview = remember(apps, settings, layout, draft.grid) { vm.gridPreview(apps, settings, draft.grid) }
    val fits = preview != null
    val update: (GridDraft) -> Unit = { edited = it }
    // "Auto Grid iOS": also resets icon size, label size and label gap on Apply (the grid part shows live in the preview).
    var iosPending by remember { mutableStateOf(false) }
    val screenWidthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp

    SettingsPage(
        title = stringResource(R.string.row_grid),
        onBack = onBack,
        action = { ResetAction { iosPending = false; update(GridDraft(GridSpec.Default, GridMargins.Default, WidgetGridPrefs())) } },
    ) {
        item {
            val shape = ContinuousRoundedShape(34.dp)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                HomePreview(
                    state = preview ?: vm.homePreview(apps, settings),
                    wallpaper = wallpaper,
                    prefs = settings.copy(gridMargins = draft.margins, widgetGrid = draft.widgets, gridAlignment = GridAlignment.Top),
                    modifier = Modifier
                        .width(232.dp)
                        .clip(shape)
                        .shapeBorder(2.dp, Color.White.copy(alpha = 0.3f), shape),
                )
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
        item {
            PrimaryButton(
                "Auto Grid iOS",
                onClick = {
                    // iPhone proportions: 4 columns x 6 rows, side margin 3% of the width, default top, square cells (row gap 15 = iOS mode).
                    val side = (screenWidthDp * 0.03f).roundToInt().coerceIn(8, 20).dp
                    update(GridDraft(GridSpec.home(4, 6), GridMargins(side, Tokens.GridTopPadding, 0.dp, Tokens.GridRowGapDefault), WidgetGridPrefs()))
                    iosPending = true
                },
            )
            Text(
                "Kolom 4 x baris 6, margin samping, ukuran ikon 64 dp, teks 12 sp, jarak ikon-teks 6 dp, sel kotak. Widget dan ikon ikut satu grid. Tekan Terapkan untuk menyimpan.",
                color = Color(0xFF1C1C1E).copy(alpha = .6f),
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }

        // Icons: columns and rows of the grid, their own sides, distance from the status bar and row gap.
        item {
            FoldCard(stringResource(R.string.grid_section_icons)) {
                Choice(stringResource(R.string.grid_columns), GridSpec.HOME_COLUMNS.toList(), draft.grid.columns) { columns ->
                    update(draft.copy(grid = GridSpec.home(columns, draft.grid.rows)))
                }
                Choice(stringResource(R.string.grid_rows), GridSpec.HOME_ROWS.toList(), draft.grid.rows) { rows ->
                    update(draft.copy(grid = GridSpec.home(draft.grid.columns, rows)))
                }
                MarginRow(stringResource(R.string.grid_margin_side), draft.margins.side, Tokens.GridSideMarginMax) {
                    update(draft.copy(margins = draft.margins.copy(side = it)))
                }
                MarginRow(stringResource(R.string.grid_from_status_bar), draft.margins.top, Tokens.GridVerticalMarginMax) {
                    update(draft.copy(margins = draft.margins.copy(top = it)))
                }
                MarginRow(stringResource(R.string.grid_row_gap), draft.margins.rowGap ?: Tokens.GridRowGapDefault, Tokens.GridRowGapMax) {
                    update(draft.copy(margins = draft.margins.copy(rowGap = it)))
                }
            }
        }
        if (!fits) item { SectionFooter(stringResource(R.string.grid_too_small)) }
        item {
            Spacer(Modifier.height(24.dp))
            PrimaryButton(
                stringResource(R.string.grid_apply),
                enabled = fits && (draft != saved || iosPending),
                onClick = {
                    scope.launch {
                        if (vm.applyGrid(draft.grid, draft.margins, GridAlignment.Top, draft.widgets)) {
                            if (iosPending) vm.resetToIosLook()
                            onBack()
                        }
                    }
                },
            )
        }
        item {
            Text(
                stringResource(R.string.action_cancel),
                color = LocalAccent.current.primary,
                fontSize = 17.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(ContinuousRoundedShape(12.dp))
                    .clickable(onClick = onBack)
                    .padding(vertical = 14.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

/** A card that is folded by default; its title row has an arrow that opens it (like the status bar settings). */
@Composable
private fun FoldCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(true) }
    val rotation by animateFloatAsState(if (open) 180f else 0f, tween(280), label = "gridArrow")
    SettingsCard {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { open = !open }
                .padding(horizontal = SettingsStyle.RowPadding, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, color = Color(0xFF1C1C1E), fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Icon(
                Icons.Rounded.KeyboardArrowDown, contentDescription = null,
                tint = Color(0xFF1C1C1E).copy(alpha = .75f),
                modifier = Modifier.size(28.dp).rotate(rotation),
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(tween(300)) + fadeIn(tween(300)),
            exit = shrinkVertically(tween(240)) + fadeOut(tween(160)),
        ) { Column(Modifier.fillMaxWidth(), content = content) }
    }
}

/** A titled segmented choice between [options]. */
@Composable
private fun Choice(title: String, options: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = SettingsStyle.RowPadding, vertical = 12.dp)) {
        RowTitle(title)
        Spacer(Modifier.height(10.dp))
        SegmentedControl(
            options = options.map { it.toString() },
            selectedIndex = options.indexOf(selected),
            onSelect = { onSelect(options[it]) },
        )
    }
}

/** A dp slider; the draft (and so the preview) follows the finger. */
@Composable
private fun MarginRow(title: String, value: Dp, max: Dp, onChange: (Dp) -> Unit) {
    SliderRow(
        title = title,
        value = value.value.coerceIn(0f, max.value),
        valueText = "${value.value.roundToInt()} dp",
        onValueChange = { onChange(it.roundToInt().dp) },
        onValueChangeFinished = {},
        valueRange = 0f..max.value,
    )
}
