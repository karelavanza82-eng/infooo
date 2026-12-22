package com.akira.island.ui

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akira.island.core.tr
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.settings.GlassSwitch

@Composable
fun IslandSwitch(checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    GlassSwitch(checked, onChange, enabled = enabled, onTintColor = Tile.Green)
}

/** Кнопка «назад» для страниц, которые сами её не задают. */
val LocalPageBack = androidx.compose.runtime.compositionLocalOf<(() -> Unit)?> { null }

/** Страница: крупный заголовок, кнопка «назад» и действие справа. */
@Composable
fun Page(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
    preview: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var hasSections by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var previewAllowed by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(true) }
    var section by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val scroll = androidx.compose.runtime.remember(section) { androidx.compose.foundation.ScrollState(0) }
    val parentBack = onBack ?: LocalPageBack.current
    androidx.activity.compose.BackHandler(enabled = section != null) { section = null }
    @Suppress("NAME_SHADOWING")
    val onBack: (() -> Unit)? = if (section != null) ({ section = null }) else parentBack
    @Suppress("NAME_SHADOWING")
    val title = section ?: title
    // Hub shows only category buttons; preview appears on visual sub-pages only
    @Suppress("NAME_SHADOWING")
    val preview = if (hasSections && (section == null || !previewAllowed)) null else preview
    Column(
        Modifier.fillMaxSize()
            .then(if (preview == null) Modifier.verticalScroll(scroll) else Modifier)
            .padding(horizontal = 13.dp),
    ) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        Spacer(Modifier.height(14.dp))
        if (onBack != null) {
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onBack).padding(vertical = 8.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = Ui.Primary, modifier = Modifier.size(28.dp))
                Text(tr("Назад", "Back"), color = Ui.Primary, fontSize = 17.sp)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Ui.Text, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            if (action != null) {
                Spacer(Modifier.width(8.dp))
                action()
            }
        }
        if (subtitle != null) {
            Text(
                subtitle,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 9.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        Spacer(Modifier.height(16.dp))
        if (preview != null) {
            preview()
            Spacer(Modifier.height(12.dp))
            Column(Modifier.weight(1f).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.runtime.CompositionLocalProvider(LocalSection provides SectionState(section, { hasSections = true }) { name, show -> previewAllowed = show; section = name }) {
                    content()
                }
                Spacer(Modifier.height(28.dp))
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
            Spacer(Modifier.height(28.dp))
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

@Composable
fun PillAction(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .iosFill(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Text(text, color = Ui.Text.copy(alpha = 0.85f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SectionHeader(text: String, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Ui.Sub, fontSize = 13.sp, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** Отдельная карточка с иконкой в подложке и переключателем (экран карточек и событий). */
@Composable
fun ToggleCard(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    enabled: Boolean = true,
    color: Color? = null,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .iosFill(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ItemIcon(icon, color)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ui.Text, fontSize = 17.sp, fontWeight = FontWeight.Normal, lineHeight = 21.sp)
            if (subtitle != null) Text(subtitle, color = Ui.Sub, fontSize = 14.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.width(12.dp))
        IslandSwitch(checked, onChange, enabled)
    }
}

enum class Pos { Single, First, Middle, Last }

fun posOf(index: Int, count: Int): Pos = when {
    count == 1 -> Pos.Single
    index == 0 -> Pos.First
    index == count - 1 -> Pos.Last
    else -> Pos.Middle
}

private fun Pos.shape(): Shape = when (this) {
    Pos.Single -> RoundedCornerShape(12.dp)
    Pos.First -> RoundedCornerShape(12.dp, 12.dp, 0.dp, 0.dp)
    Pos.Middle -> RoundedCornerShape(0.dp)
    Pos.Last -> RoundedCornerShape(0.dp, 0.dp, 12.dp, 12.dp)
}

/** Склеенные строки настроек: одна карточка со скруглением сверху и снизу. */
@Composable
fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp), content = content)
}

/** Значок пункта: белый на цветном скруглённом квадрате, как в «Настройках» iPhone; без цвета — просто значок. */
@Composable
fun ItemIcon(icon: ImageVector, color: Color?, size: Dp = 30.dp) {
    if (color == null) {
        Icon(icon, null, tint = Ui.Text, modifier = Modifier.size(26.dp))
    } else {
        Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(color), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupItem(
    pos: Pos,
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    color: Color? = null,
    badge: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .iosFill(pos.shape())
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ItemIcon(icon, color)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            // Метка переносится на следующую строку целиком, а название не разрывается
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, color = Ui.Text, fontSize = 17.sp, fontWeight = FontWeight.Normal, lineHeight = 21.sp,
                    modifier = Modifier.align(Alignment.CenterVertically))
                if (badge != null) Badge(badge, Modifier.align(Alignment.CenterVertically))
            }
            if (subtitle != null) Text(subtitle, color = Ui.Sub, fontSize = 13.sp, lineHeight = 17.sp)
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

/** Строка списка со своим значком слева (например, значком приложения) вместо векторного. */
@Composable
fun GroupRow(
    pos: Pos,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .iosFill(pos.shape())
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ui.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp)
            if (subtitle != null) Text(subtitle, color = Ui.Sub, fontSize = 15.sp, lineHeight = 19.sp)
        }
    }
}

@Composable
fun GroupToggle(
    pos: Pos,
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    color: Color? = null,
    badge: String? = null,
    onChange: (Boolean) -> Unit,
) {
    GroupItem(pos, icon, title, subtitle, color = color, badge = badge, onClick = { onChange(!checked) }) { IslandSwitch(checked, onChange) }
}

/** Маленькая метка рядом с названием, например «Экспериментальный». */
@Composable
fun Badge(text: String, modifier: Modifier = Modifier, color: Color = Tile.Orange) {
    Text(
        text,
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 14.sp,
        maxLines = 1,
        modifier = modifier.clip(CircleShape).background(color.copy(alpha = 0.16f)).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** Круглая кнопка со значком в шапке страницы — в пару к кнопке «Назад», не отнимает место у заголовка. */
@Composable
fun IconAction(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).iosFill(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = Ui.Text)
    }
}

@Composable
fun GroupSlider(
    pos: Pos,
    icon: ImageVector,
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    label: String,
    steps: Int = 0,
    color: Color? = null,
    onChange: (Float) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .iosFill(pos.shape())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ItemIcon(icon, color)
            Spacer(Modifier.width(12.dp))
            Text(title, color = Ui.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(label, color = Ui.Sub, fontSize = 15.sp)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = Ui.Primary,
                activeTrackColor = Ui.Primary,
                inactiveTrackColor = Ui.IconBg,
            ),
        )
    }
}

/** Строка с ползунком и кнопками ±1 по краям — для точной подгонки размеров. */
@Composable
fun GroupStepSlider(
    pos: Pos,
    icon: ImageVector,
    title: String,
    value: Int,
    range: IntRange,
    unit: String = "dp",
    action: Pair<String, () -> Unit>? = null,
    color: Color? = null,
    onChange: (Int) -> Unit,
) {
    val view = androidx.compose.ui.platform.LocalView.current
    fun tick() = view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
    Column(
        Modifier
            .fillMaxWidth()
            .iosFill(pos.shape())
            .padding(start = 20.dp, end = 14.dp, top = 16.dp, bottom = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ItemIcon(icon, color)
            Spacer(Modifier.width(12.dp))
            Text(title, color = Ui.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (action != null) {
                Text(
                    action.first, color = Ui.Primary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(CircleShape).clickable { tick(); action.second() }.padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Spacer(Modifier.width(4.dp))
            }
            Box(Modifier.clip(CircleShape).background(Ui.IconBg).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text("$value $unit", color = Ui.Text, fontSize = 14.sp)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepButton(Icons.Rounded.Remove) {
                tick()
                onChange((value - 1).coerceAtLeast(range.first))
            }
            Slider(
                value = value.toFloat().coerceIn(range.first.toFloat(), range.last.toFloat()),
                onValueChange = { v ->
                    val next = Math.round(v)
                    if (next != value) onChange(next)
                },
                valueRange = range.first.toFloat()..range.last.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = Ui.Primary,
                    activeTrackColor = Ui.Primary,
                    inactiveTrackColor = Ui.IconBg,
                ),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            StepButton(Icons.Rounded.Add) {
                tick()
                onChange((value + 1).coerceAtMost(range.last))
            }
        }
    }
}

@Composable
private fun StepButton(icon: ImageVector, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(Ui.IconBg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Ui.Text, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Ui.Card,
        titleContentColor = Ui.Text,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { o ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onPick(o)
                                onDismiss()
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = o == selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = Ui.Primary, unselectedColor = Ui.Outline),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(label(o), color = Ui.Text, fontSize = 16.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Закрыть", "Close"), color = Ui.Primary) } },
    )
}

/** Плоская карточка в стиле «Настроек» iOS вместо стекла. */
fun Modifier.iosFill(shape: Shape): Modifier = clip(shape).background(Ui.Card)

class SectionState(val selected: String?, val register: () -> Unit, val open: (String, Boolean) -> Unit)

val LocalSection = androidx.compose.runtime.compositionLocalOf { SectionState(null, {}) { _, _ -> } }

/** Each section is its own sub-page: a menu row on the hub, its content once opened. */
@Composable
fun ColumnScope.Section(title: String, showPreview: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val state = LocalSection.current
    androidx.compose.runtime.SideEffect { state.register() }
    if (state.selected == title) content()
    if (state.selected == null) {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).iosFill(RoundedCornerShape(12.dp))
                .clickable { state.open(title, showPreview) }.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, color = Ui.Text, fontSize = 17.sp, modifier = Modifier.weight(1f))
            Text("›", color = Ui.Sub, fontSize = 22.sp)
        }
    }
}
