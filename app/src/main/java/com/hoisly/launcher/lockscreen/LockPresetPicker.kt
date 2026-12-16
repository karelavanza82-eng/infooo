package com.hoisly.launcher.lockscreen

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Opened by tapping the "N Notification" text on the lock screen: the user's saved full presets
 * (lock screen + Notification Center + Control Center) as glass pills, like the iOS focus list.
 * Tap = apply, "..." = update with current look / delete, "+" = save the current look as a new preset.
 */
@Composable
fun LockPresetPicker(onClose: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { LockSetupStore(context) }
    val items = remember { mutableStateListOf<LockSetupStore.Setup>().apply { addAll(store.all()) } }
    var active by remember { mutableStateOf(store.activeId) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    fun refresh() { items.clear(); items.addAll(store.all()); active = store.activeId }

    // Opening animation: background dims + pills rise a little and fade in.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val t by animateFloatAsState(if (shown) 1f else 0f, tween(320, easing = FastOutSlowInEasing), label = "presetPicker")

    Box(
        modifier.fillMaxSize()
            .graphicsLayer { alpha = t }
            .background(Color(0xFF05070C).copy(alpha = 0.28f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() },
    ) {
        Column(
            Modifier.align(Alignment.Center).statusBarsPadding().imePadding().padding(horizontal = 26.dp)
                .heightIn(max = 560.dp).verticalScroll(rememberScrollState())
                .graphicsLayer { translationY = (1f - t) * 40.dp.toPx(); scaleX = 0.96f + 0.04f * t; scaleY = 0.96f + 0.04f * t },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items.forEach { s ->
                val on = s.id == active
                PresetPill(
                    title = s.title(), subtitle = if (on) "On" else null, on = on,
                    onClick = { if (store.apply(s.id)) { refresh(); onClose() } },
                    onMore = { menuFor = if (menuFor == s.id) null else s.id },
                )
                if (menuFor == s.id) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniAction("Perbarui", Modifier.weight(1f)) { store.save(s.name, s.id); menuFor = null; refresh() }
                    MiniAction("Ganti nama", Modifier.weight(1f)) { renaming = s.id; newName = s.name; menuFor = null }
                    MiniAction("Hapus", Modifier.weight(1f)) { store.delete(s.id); menuFor = null; refresh() }
                }
                if (renaming == s.id) {
                    val commit = { store.rename(s.id, newName); renaming = null; refresh() }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BasicTextField(
                            value = newName, onValueChange = { newName = it.take(40) }, singleLine = true,
                            textStyle = TextStyle(fontFamily = LockSfBold, fontSize = 17.sp, color = Color.White),
                            cursorBrush = SolidColor(Color.White),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { commit() }),
                            modifier = Modifier.weight(1f).iosLockGlass(RoundedCornerShape(50), cornerRadius = 22.dp).padding(horizontal = 18.dp, vertical = 12.dp),
                        )
                        MiniAction("Simpan", Modifier.width(96.dp)) { commit() }
                    }
                }
            }
            PresetPill(
                title = "Simpan tampilan sekarang", subtitle = "Lockscreen + Notifikasi + Kontrol", on = false, icon = Icons.Rounded.Add,
                onClick = { store.save("Preset ${items.size + 1}"); refresh() }, onMore = null,
            )
        }
    }
}

private fun LockSetupStore.Setup.title() = name

@Composable
private fun PresetPill(
    title: String, subtitle: String?, on: Boolean,
    onClick: () -> Unit, onMore: (() -> Unit)?,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Rounded.Home,
) {
    val shape = RoundedCornerShape(50)
    val ink = if (on) Color(0xFF16181C) else Color.White
    val base = if (on) Modifier.background(Color(0xF5F7F7F8), shape) else Modifier.iosLockGlass(shape, cornerRadius = 40.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 68.dp).clip(shape).then(base).clickable(onClick = onClick).padding(horizontal = 22.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (on) Color(0xFFB58E55) else Color.White, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                style = TextStyle(fontFamily = LockSfBold, fontSize = 19.sp, fontWeight = FontWeight.Bold))
            if (subtitle != null) Text(subtitle, color = ink.copy(alpha = 0.55f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = LockSfBold, fontSize = 14.sp))
        }
        if (onMore != null) Icon(Icons.Rounded.MoreHoriz, null, tint = ink.copy(alpha = if (on) 0.4f else 0.9f),
            modifier = Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onMore))
        else Spacer(Modifier.width(30.dp))
    }
}

@Composable
private fun MiniAction(label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.heightIn(min = 44.dp).iosLockGlass(RoundedCornerShape(50), cornerRadius = 22.dp).clip(RoundedCornerShape(50)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Text(label, color = Color.White, style = TextStyle(fontFamily = LockSfBold, fontSize = 15.sp))
    }
}
