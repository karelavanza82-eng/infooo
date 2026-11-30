package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.FormatAlignRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val SheetColor = Color(0xF2262629)
private val Blue = Color(0xFF2F80FF)
private val Muted = Color(0xFFB4B4BA)

/** All the words of the lock-screen editor in one place (English, as in the reference). */
object LockText {
    const val Cancel = "Cancel"
    const val Done = "Done"
    const val Date = "Date"
    const val FontColor = "Font & Color"
    const val Utilities = "Utilities"
    const val ShowDate = "Show Date"
    const val Opacity = "Opacity"
    const val Color = "Color"
    const val Easy = "Easy"
    const val Edit = "Edit"
    const val Animate = "Animate"
    const val Indicator = "Indicator"
    const val Vertical = "Vertical"
    const val GlassClock = "Glass clock"
    const val VerticalSpacing = "Vertical spacing"
    const val HorizontalSpacing = "Horizontal spacing"
    const val Spacing = "Spacing"
    const val DepthEffect = "Depth Effect"
    const val DepthEffectPick = "Choose foreground cutout"
    const val DepthEffectClear = "Remove cutout"
    const val BelowClockWidget = "Widget below clock"
    const val None = "None"
    const val Height = "Height"
    const val Size = "Size"
    const val Hour24 = "24-hour clock"
    const val Shortcuts = "Show shortcuts"
    const val Left = "Left button"
    const val Right = "Right button"
    const val UnlockRing = "Unlock ring"
    const val Battery = "Battery"
    const val Media = "Music player"
    const val Notifications = "Notifications"
    const val Background = "Background"
    const val Wallpaper = "Choose wallpaper"
    const val SystemWallpaper = "Use system wallpaper"
    const val Dim = "Dim"
    const val Blur = "Blur"
}

/** The dark bottom sheet that edits whichever part of the lock screen is selected. */
@Composable
fun LockEditorSheet(
    target: LockEditTarget,
    prefs: LockScreenPreferences,
    family: (ClockFont) -> FontFamily,
    onChange: ((LockScreenPreferences) -> LockScreenPreferences) -> Unit,
    onPickFont: () -> Unit,
    onPickWallpaper: () -> Unit,
    onPickDepthForeground: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var easy by remember { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp, bottomStart = 26.dp, bottomEnd = 26.dp))
            .background(SheetColor)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.width(38.dp).height(4.dp).clip(CircleShape).background(Color(0x66FFFFFF)))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            Text(
                when (target) { LockEditTarget.Date -> LockText.Date; LockEditTarget.Clock -> LockText.FontColor; LockEditTarget.Utilities -> LockText.Utilities },
                color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium,
            )
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)) {
                if (target == LockEditTarget.Clock) {
                    Chip(LockText.Easy, easy) { easy = true }
                    Chip(LockText.Edit, !easy) { easy = false }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
            when (target) {
                LockEditTarget.Date -> DateEditor(prefs, onChange)
                LockEditTarget.Clock -> ClockEditor(prefs, easy, family, onChange, onPickFont)
                LockEditTarget.Utilities -> UtilitiesEditor(prefs, onChange, onPickWallpaper, onPickDepthForeground)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun DateEditor(p: LockScreenPreferences, set: ((LockScreenPreferences) -> LockScreenPreferences) -> Unit) {
    SwitchLine(LockText.ShowDate, p.showDate) { v -> set { it.copy(showDate = v) } }
    SliderLine(LockText.Opacity, p.dateOpacity, 0.1f..1f, "${(p.dateOpacity * 100).roundToInt()}%") { v -> set { it.copy(dateOpacity = v) } }
    SwatchRow(p.dateColor) { c -> set { it.copy(dateColor = c) } }
}

@Composable
private fun ClockEditor(
    p: LockScreenPreferences, easy: Boolean, family: (ClockFont) -> FontFamily,
    set: ((LockScreenPreferences) -> LockScreenPreferences) -> Unit, onPickFont: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        AlignButton(Icons.Rounded.FormatAlignLeft, p.align == ClockAlign.Start) { set { it.copy(clockAlign = ClockAlign.Start.key) } }
        AlignButton(Icons.Rounded.FormatAlignCenter, p.align == ClockAlign.Center) { set { it.copy(clockAlign = ClockAlign.Center.key) } }
        AlignButton(Icons.Rounded.FormatAlignRight, p.align == ClockAlign.End) { set { it.copy(clockAlign = ClockAlign.End.key) } }
    }
    Spacer(Modifier.height(10.dp))
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(Color(0x22FFFFFF)).clickable(onClick = onPickFont),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Add, "Import font", tint = Color.White) }
        val fonts = ClockFont.entries.filter { it != ClockFont.Custom || customFontAvailable(p) }
        fonts.forEach { f ->
            val on = p.font == f
            Box(
                Modifier.size(42.dp).clip(CircleShape)
                    .then(if (on) Modifier.border(BorderStroke(2.dp, Color.White), CircleShape).background(Color(0x33FFFFFF)) else Modifier)
                    .clickable { set { it.copy(clockFont = f.key) } },
                contentAlignment = Alignment.Center,
            ) { Text("12", color = Color.White, fontFamily = family(f), fontSize = 17.sp, textAlign = TextAlign.Center) }
        }
    }
    SliderLine(LockText.Opacity, p.clockOpacity, 0.1f..1f, "${(p.clockOpacity * 100).roundToInt()}%") { v -> set { it.copy(clockOpacity = v) } }
    SwatchRow(p.clockColor) { c -> set { it.copy(clockColor = c) } }
    SliderLine(LockText.Size, p.clockSize, MIN_CLOCK_SIZE..MAX_CLOCK_SIZE, "${(p.clockSize * 100).roundToInt()}%") { v -> set { it.copy(clockSize = v) } }
    // Direct vertical offset of the clock, right here instead of a separate preview step.
    SliderLine(LockText.Spacing, p.clockOffsetY, MIN_CLOCK_OFFSET..MAX_CLOCK_OFFSET, "${p.clockOffsetY.roundToInt()}dp") { v -> set { it.copy(clockOffsetY = v) } }
    if (easy) return
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        ModeButton({ Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(20.dp)) }, LockText.Animate, p.clockAnimate) { set { it.copy(clockAnimate = !it.clockAnimate) } }
        ModeButton({ Text(":", color = Color.White, fontSize = 22.sp) }, LockText.Indicator, p.clockIndicator) { set { it.copy(clockIndicator = !it.clockIndicator) } }
        ModeButton({ Text("=", color = Color.White, fontSize = 22.sp) }, LockText.Vertical, p.clockVertical) { set { it.copy(clockVertical = !it.clockVertical) } }
    }
    SwitchLine(LockText.GlassClock, p.glassClock) { v -> set { it.copy(glassClock = v) } }
    SwitchLine(LockText.Hour24, p.clock24Hour) { v -> set { it.copy(clock24Hour = v) } }
    SliderLine(LockText.Height, p.clockStretch, MIN_STRETCH..MAX_STRETCH, "${"%.1f".format(p.clockStretch)}x") { v -> set { it.copy(clockStretch = v) } }
    if (p.clockVertical) {
        SliderLine(LockText.VerticalSpacing, p.verticalSpacing, MIN_SPACING..MAX_SPACING, "${p.verticalSpacing.roundToInt()}dp") { v -> set { it.copy(verticalSpacing = v) } }
    }
    SliderLine(LockText.HorizontalSpacing, p.horizontalSpacing, MIN_SPACING..MAX_SPACING, "${p.horizontalSpacing.roundToInt()}dp") { v -> set { it.copy(horizontalSpacing = v) } }
}

/** The "12" for the imported font only appears once a font was actually imported. */
private fun customFontAvailable(p: LockScreenPreferences): Boolean = p.customFontStamp != 0L

@Composable
private fun UtilitiesEditor(
    p: LockScreenPreferences, set: ((LockScreenPreferences) -> LockScreenPreferences) -> Unit,
    onPickWallpaper: () -> Unit, onPickDepthForeground: () -> Unit = {},
) {
    SwitchLine(LockText.Shortcuts, p.showShortcuts) { v -> set { it.copy(showShortcuts = v) } }
    if (p.showShortcuts) {
        ChoiceLine(LockText.Left, p.left) { s -> set { it.copy(leftShortcut = s.key) } }
        ChoiceLine(LockText.Right, p.right) { s -> set { it.copy(rightShortcut = s.key) } }
    }
    SwitchLine(LockText.UnlockRing, p.showUnlockRing) { v -> set { it.copy(showUnlockRing = v) } }
    SwitchLine(LockText.Battery, p.showBattery) { v -> set { it.copy(showBattery = v) } }
    SwitchLine(LockText.Media, p.showMedia) { v -> set { it.copy(showMedia = v) } }
    SwitchLine(LockText.Notifications, p.showNotifications) { v -> set { it.copy(showNotifications = v) } }
    Spacer(Modifier.height(8.dp))
    Text(LockText.Background, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip(LockText.Wallpaper, false, onClick = onPickWallpaper)
        if (p.wallpaperUri.isNotBlank()) Chip(LockText.SystemWallpaper, false) { set { it.copy(wallpaperUri = "") } }
    }
    SliderLine(LockText.Dim, p.dim, 0f..0.6f, "${(p.dim * 100).roundToInt()}%") { v -> set { it.copy(dim = v) } }
    SliderLine(LockText.Blur, p.wallpaperBlur, 0f..24f, "${p.wallpaperBlur.roundToInt()}dp") { v -> set { it.copy(wallpaperBlur = v) } }

    Spacer(Modifier.height(8.dp))
    Text(LockText.DepthEffect, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
    SwitchLine(LockText.DepthEffect, p.depthEffectEnabled) { v -> set { it.copy(depthEffectEnabled = v) } }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip(LockText.DepthEffectPick, false, onClick = onPickDepthForeground)
        if (p.depthForegroundUri.isNotBlank()) Chip(LockText.DepthEffectClear, false) { set { it.copy(depthForegroundUri = "") } }
    }

    Spacer(Modifier.height(8.dp))
    Text(LockText.BelowClockWidget, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip(LockText.None, p.belowClockWidget.isBlank()) { set { it.copy(belowClockWidget = "") } }
        BelowClockWidgetOptions.forEach { kind ->
            Chip(kind.name, p.belowClockWidget == kind.name) { set { it.copy(belowClockWidget = kind.name) } }
        }
    }
}

/** Compact built-in widgets that make sense in the small slot under the clock. */
private val BelowClockWidgetOptions = listOf(
    com.hoisly.launcher.data.WidgetKind.Weather,
    com.hoisly.launcher.data.WidgetKind.Calendar,
    com.hoisly.launcher.data.WidgetKind.Battery,
    com.hoisly.launcher.data.WidgetKind.Music,
    com.hoisly.launcher.data.WidgetKind.WorldClock,
    com.hoisly.launcher.data.WidgetKind.DailyQuote,
)

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(if (selected) Blue else Color(0x2EFFFFFF))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White, fontSize = 12.sp) }
}

@Composable
private fun AlignButton(icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(horizontal = 4.dp).size(width = 44.dp, height = 32.dp).clip(RoundedCornerShape(50))
            .background(if (selected) Color(0x44FFFFFF) else Color.Transparent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
}

@Composable
private fun ModeButton(icon: @Composable () -> Unit, label: String, on: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick).padding(4.dp)) {
        Box(
            Modifier.size(46.dp).clip(CircleShape).background(if (on) Color(0x332F80FF) else Color(0x22FFFFFF))
                .border(BorderStroke(1.5.dp, if (on) Blue else Color.Transparent), CircleShape),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Spacer(Modifier.height(3.dp))
        Text(label, color = if (on) Color.White else Muted, fontSize = 11.sp)
    }
}

@Composable
private fun SwitchLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Blue, checkedThumbColor = Color.White, uncheckedTrackColor = Color(0xFF555559), uncheckedThumbColor = Color.White, uncheckedBorderColor = Color.Transparent),
        )
    }
}

@Composable
private fun SliderLine(label: String, value: Float, range: ClosedFloatingPointRange<Float>, valueText: String, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(valueText, color = Muted, fontSize = 12.sp)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Blue, inactiveTrackColor = Color(0xFF3D3D41)),
        )
    }
}

@Composable
private fun SwatchRow(selected: Long, onPick: (Long) -> Unit) {
    Text(LockText.Color, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        LockSwatches.forEach { c ->
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(Color(c))
                    .border(BorderStroke(if (c == selected) 3.dp else 1.dp, if (c == selected) Blue else Color(0x55FFFFFF)), CircleShape)
                    .clickable { onPick(c) },
            )
        }
    }
}

@Composable
private fun ChoiceLine(label: String, current: LockShortcut, onPick: (LockShortcut) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LockShortcut.entries.forEach { s ->
                Chip(
                    when (s) { LockShortcut.None -> "None"; LockShortcut.Flashlight -> "Flashlight"; LockShortcut.Camera -> "Camera" },
                    current == s,
                ) { onPick(s) }
            }
        }
    }
}
