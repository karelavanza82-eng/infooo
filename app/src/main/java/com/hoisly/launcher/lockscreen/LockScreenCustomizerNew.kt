package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Newly rebuilt lock-screen style picker/editor. Its state is persisted through the lock-screen store. */
@Composable
fun LockScreenCustomizerNew(onDismiss: () -> Unit, onWallpaper: () -> Unit) {
    val context = LocalContext.current
    val prefs by LockScreenPreferences.state.collectAsState()
    var page by remember { mutableIntStateOf(0) } // preset carousel
    var editing by remember { mutableStateOf(false) }
    var section by remember { mutableIntStateOf(0) }
    val original = remember { prefs }
    val themes = listOf(
        LockPreset("Aurora", 0xFF76B8FF, 0f, 1.7f, ClockAlign.Center, true),
        LockPreset("Minimal", 0xFFFFFFFF, 0f, 1.35f, ClockAlign.Center, false),
        LockPreset("Ocean", 0xFF65D9F2, 10f, 1.9f, ClockAlign.Center, true),
        LockPreset("Editorial", 0xFFFFC58A, -8f, 1.45f, ClockAlign.Start, false),
        LockPreset("Neon", 0xFFC5A3FF, 0f, 1.8f, ClockAlign.End, true),
    )
    Dialog(onDismissRequest = { LockScreenPreferences.restore(context, original); onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF101116), shape = RoundedCornerShape(28.dp)) {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("‹", color = Color.White, fontSize = 28.sp, modifier = Modifier.clickable { if (editing) editing = false else onDismiss() }.padding(end = 12.dp))
                    Text(if (editing) "Customize lock screen" else "Lock screen styles", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("Reset", color = Color.White.copy(.7f), modifier = Modifier.clickable { LockScreenPreferences.reset(context); page = 0 })
                }
                Spacer(Modifier.height(12.dp))
                // Large live preview card, modeled after the reference's style carousel.
                Box(Modifier.fillMaxWidth().weight(1f).padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxHeight(.94f).aspectRatio(.48f).background(Color(0xFF182944), RoundedCornerShape(32.dp)).padding(16.dp), contentAlignment = Alignment.TopCenter) {
                        Column(Modifier.fillMaxSize(), horizontalAlignment = when (prefs.align) { ClockAlign.Start -> Alignment.Start; ClockAlign.End -> Alignment.End; ClockAlign.Center -> Alignment.CenterHorizontally }) {
                            Text("MONDAY · NOV 30", color = Color.White.copy(.85f), fontSize = 10.sp)
                            Text("09:41", color = Color(prefs.clockColor), fontSize = (48 * prefs.clockSize).sp, fontWeight = FontWeight.Light, lineHeight = (52 * prefs.clockSize).sp)
                            Text("Weather  ·  18°", color = Color.White.copy(.8f), fontSize = 11.sp)
                            Spacer(Modifier.weight(1f))
                            if (prefs.showMedia) Text("♫  Now Playing\n      Music · Artist", color = Color.White, fontSize = 11.sp, modifier = Modifier.fillMaxWidth().background(Color.White.copy(.15f), RoundedCornerShape(14.dp)).padding(10.dp))
                            if (prefs.showNotifications) { Spacer(Modifier.height(7.dp)); Text("Notifications\nMessages · New message", color = Color.White, fontSize = 10.sp, modifier = Modifier.fillMaxWidth().background(Color.White.copy(.15f), RoundedCornerShape(14.dp)).padding(10.dp)) }
                            Spacer(Modifier.height(14.dp)); Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("◉", color = Color.White); Text("Swipe up", color = Color.White.copy(.65f)); Text("◉", color = Color.White) }
                        }
                    }
                }
                if (!editing) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 4.dp)) {
                        items(themes) { theme ->
                            val selected = page == themes.indexOf(theme)
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { page = themes.indexOf(theme); LockScreenPreferences.update(context) { it.copy(clockColor = theme.color, clockOffsetY = theme.offset, clockStretch = theme.stretch, clockAlign = theme.align.key, glassClock = theme.glass, clockFont = ClockFont.SfBold.key, clockOpacity = 1f) } }) {
                                Box(Modifier.size(width = 52.dp, height = 70.dp).background(Color(0xFF263D5A), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Text("09\n41", color = Color(theme.color), fontSize = 17.sp, lineHeight = 18.sp) }
                                Spacer(Modifier.height(5.dp)); Text(theme.name, color = if (selected) Color.White else Color.White.copy(.55f), fontSize = 10.sp)
                                if (selected) Box(Modifier.padding(top = 3.dp).size(5.dp).background(Color.White, CircleShape))
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { editing = true }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37343F)), shape = RoundedCornerShape(18.dp)) { Text("Customize", color = Color.White) }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Clock", "Date", "Wallpaper", "Widgets").forEachIndexed { index, label ->
                            val active = section == index
                            Text(label, modifier = Modifier.weight(1f).background(if (active) Color(0xFF45414D) else Color(0xFF25232B), RoundedCornerShape(12.dp)).clickable { section = index }.padding(vertical = 9.dp), color = Color.White, fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                    Column(Modifier.weight(.75f).fillMaxWidth().padding(top = 8.dp).background(Color(0xFF1D1B22), RoundedCornerShape(18.dp)).padding(14.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        when(section) {
                            0 -> {
                                Text("Font style", color = Color.White, fontWeight = FontWeight.Medium)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) { items(ClockFont.entries.filter { it != ClockFont.Custom }) { font -> Text(font.name.replace("SansSerif", "Sans"), color = Color.White, fontSize = 10.sp, modifier = Modifier.background(if (prefs.clockFont == font.key) Color(0xFF5B5368) else Color(0xFF302D36), RoundedCornerShape(10.dp)).clickable { LockScreenPreferences.update(context) { it.copy(clockFont = font.key) } }.padding(9.dp)) } }
                                SliderLine("Clock size", prefs.clockSize, .6f, 1.2f) { v -> LockScreenPreferences.update(context) { it.copy(clockSize = v) } }
                                SliderLine("Clock height", prefs.clockStretch, 1f, 2.4f) { v -> LockScreenPreferences.update(context) { it.copy(clockStretch = v) } }
                                SliderLine("Vertical position", prefs.clockOffsetY, -80f, 80f) { v -> LockScreenPreferences.update(context) { it.copy(clockOffsetY = v) } }
                                SliderLine("Opacity", prefs.clockOpacity, .1f, 1f) { v -> LockScreenPreferences.update(context) { it.copy(clockOpacity = v) } }
                                Text("Alignment", color = Color.White)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { ClockAlign.entries.forEach { align -> Text(align.name, color = Color.White, modifier = Modifier.background(if (prefs.clockAlign == align.key) Color(0xFF5B5368) else Color(0xFF302D36), RoundedCornerShape(9.dp)).clickable { LockScreenPreferences.update(context) { it.copy(clockAlign = align.key) } }.padding(10.dp)) } }
                                SwatchRow(prefs.clockColor) { c -> LockScreenPreferences.update(context) { it.copy(clockColor = c) } }
                                ToggleLine("Glass effect", prefs.glassClock) { v -> LockScreenPreferences.update(context) { it.copy(glassClock = v) } }
                                ToggleLine("Animate digits", prefs.clockAnimate) { v -> LockScreenPreferences.update(context) { it.copy(clockAnimate = v) } }
                                ToggleLine("Vertical clock", prefs.clockVertical) { v -> LockScreenPreferences.update(context) { it.copy(clockVertical = v) } }
                                ToggleLine("Colon indicator", prefs.clockIndicator) { v -> LockScreenPreferences.update(context) { it.copy(clockIndicator = v) } }
                                ToggleLine("24-hour clock", prefs.clock24Hour) { v -> LockScreenPreferences.update(context) { it.copy(clock24Hour = v) } }
                            }
                            1 -> { ToggleLine("Show date", prefs.showDate) { v -> LockScreenPreferences.update(context) { it.copy(showDate = v) } }; SliderLine("Date opacity", prefs.dateOpacity, .1f, 1f) { v -> LockScreenPreferences.update(context) { it.copy(dateOpacity = v) } }; SwatchRow(prefs.dateColor) { c -> LockScreenPreferences.update(context) { it.copy(dateColor = c) } } }
                            2 -> { Text("Wallpaper", color = Color.White); Button(onClick = onWallpaper, modifier = Modifier.fillMaxWidth()) { Text("Choose from gallery") }; SliderLine("Blur", prefs.wallpaperBlur, 0f, 24f) { v -> LockScreenPreferences.update(context) { it.copy(wallpaperBlur = v) } }; SliderLine("Darkening", prefs.dim, 0f, .6f) { v -> LockScreenPreferences.update(context) { it.copy(dim = v) } } }
                            3 -> { ToggleLine("Media player", prefs.showMedia) { v -> LockScreenPreferences.update(context) { it.copy(showMedia = v) } }; ToggleLine("Battery display", prefs.showBattery) { v -> LockScreenPreferences.update(context) { it.copy(showBattery = v) } }; ToggleLine("Notifications", prefs.showNotifications) { v -> LockScreenPreferences.update(context) { it.copy(showNotifications = v) } }; ToggleLine("Bottom shortcuts", prefs.showShortcuts) { v -> LockScreenPreferences.update(context) { it.copy(showShortcuts = v) } }; ToggleLine("Unlock hint", prefs.showUnlockRing) { v -> LockScreenPreferences.update(context) { it.copy(showUnlockRing = v) } }
                                Text("Notification cards", color = Color.White, fontWeight = FontWeight.Medium)
                                SliderLine("Maximum visible", prefs.notificationLimit.toFloat(), 1f, 6f) { v -> LockScreenPreferences.update(context) { it.copy(notificationLimit = v.toInt().coerceIn(1, 6)) } }
                                Text("Weather slot", color = Color.White, fontWeight = FontWeight.Medium)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("WEATHER" to "Weather", "BATTERY" to "Battery", "NONE" to "Off").forEach { (key, label) -> Text(label, color = Color.White, modifier = Modifier.background(if (prefs.belowClockWidget == key) Color(0xFF5B5368) else Color(0xFF302D36), RoundedCornerShape(9.dp)).clickable { LockScreenPreferences.update(context) { it.copy(belowClockWidget = key) } }.padding(horizontal = 10.dp, vertical = 8.dp)) } }
                                Text("Bottom buttons", color = Color.White, fontWeight = FontWeight.Medium)
                                ShortcutPicker("Left", prefs.leftShortcut) { key -> LockScreenPreferences.update(context) { it.copy(leftShortcut = key) } }
                                ShortcutPicker("Right", prefs.rightShortcut) { key -> LockScreenPreferences.update(context) { it.copy(rightShortcut = key) } }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { OutlinedButton(onClick = { LockScreenPreferences.restore(context, original); onDismiss() }, modifier = Modifier.weight(1f)) { Text("Cancel") }; Button(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Done") } }
                }
            }
        }
    }
}

@Composable private fun ShortcutPicker(label: String, selected: String, change: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = Color.White.copy(.8f), fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(LockShortcut.None, LockShortcut.Flashlight, LockShortcut.Camera).forEach { option ->
                val text = when(option) { LockShortcut.None -> "Off"; LockShortcut.Flashlight -> "Torch"; LockShortcut.Camera -> "Camera" }
                Text(text, color = Color.White, modifier = Modifier.background(if (selected == option.key) Color(0xFF5B5368) else Color(0xFF302D36), RoundedCornerShape(9.dp)).clickable { change(option.key) }.padding(horizontal = 10.dp, vertical = 8.dp), fontSize = 11.sp)
            }
        }
    }
}

private data class LockPreset(val name: String, val color: Long, val offset: Float, val stretch: Float, val align: ClockAlign, val glass: Boolean)
@Composable private fun SliderLine(title: String, value: Float, min: Float, max: Float, update: (Float) -> Unit) { Column { Text(title, color = Color.White, fontSize = 12.sp); Slider(value = value.coerceIn(min,max), onValueChange = update, valueRange = min..max) } }
@Composable private fun ToggleLine(title: String, checked: Boolean, change: (Boolean) -> Unit) { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(title, color = Color.White, modifier = Modifier.weight(1f), fontSize = 12.sp); Switch(checked, change) } }
@Composable private fun SwatchRow(selected: Long, change: (Long) -> Unit) { Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.padding(vertical = 5.dp)) { LockSwatches.forEach { color -> Box(Modifier.size(27.dp).background(Color(color), CircleShape).clickable { change(color) }.padding(2.dp), contentAlignment = Alignment.Center) { if (selected == color) Text("✓", color = if (color == WHITE) Color.Black else Color.White, fontSize = 11.sp) } } } }
