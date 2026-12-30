package com.hoisly.launcher.controlcenter

import com.hoisly.launcher.ui.shape.IosShape
import com.hoisly.launcher.ui.theme.rememberIosFling
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.hoisly.launcher.data.HomePresets
import com.hoisly.launcher.data.HomeSetupStore
import com.hoisly.launcher.ui.glass.GlassProfile
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Whether the Focus preset list (the screen behind the <> of the Focus pill) is open. */
class FocusPresetState {
    var open by mutableStateOf(false)
    fun show() { open = true }
    fun close() { open = false }
}

val LocalFocusPresets = staticCompositionLocalOf<FocusPresetState?> { null }

private val presetIcons: List<ImageVector> get() = listOf(Icons.Rounded.Headphones, Icons.Rounded.Favorite, Icons.Rounded.Work, Icons.Rounded.Star, Icons.Rounded.Home)

private fun iconFor(id: String): ImageVector = presetIcons[(id.hashCode() and 0x7fffffff) % presetIcons.size]

/**
 * The preset list of the Focus pill, like the reference photo: "Do Not Disturb" first (the real switch), then every saved
 * preset by name, the applied one white with "On", "..." for update / rename / delete, and a round + to save the Home as
 * it is now. Tapping a preset applies the WHOLE preset (layout, widgets, icons, settings, wallpaper).
 */
@Composable
fun FocusPresetOverlay(state: FocusPresetState, dnd: TileUi?, onDnd: () -> Unit, host: ShadeService) {
    if (!state.open) return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val presets by HomePresets.presets.collectAsState()
    val activeId by HomePresets.activeId.collectAsState()
    var menuFor by remember { mutableStateOf<HomeSetupStore.Setup?>(null) }
    var busyId by remember { mutableStateOf<String?>(null) }
    val fade = remember { Animatable(0f) }
    val spread = remember { Animatable(0f) }
    LaunchedEffect(Unit) { HomePresets.refresh(ctx) }
    // First every row appears stacked on top of each other, then they fan out into the list (a little spring at the end).
    LaunchedEffect(Unit) {
        fade.animateTo(1f, tween(160))
        delay(70)
        spread.animateTo(1f, spring(dampingRatio = 0.74f, stiffness = 230f))
    }
    val pitchPx = with(androidx.compose.ui.platform.LocalDensity.current) { 79.u.toPx() }
    val rowCount = presets.size + 1
    fun stackFx(index: Int): Modifier = Modifier.graphicsLayer {
        val e = spread.value
        translationY = -(index - (rowCount - 1) / 2f) * pitchPx * (1f - e)
        val sc = 0.9f + 0.1f * e.coerceAtMost(1f)
        scaleX = sc; scaleY = sc
    }

    fun toast(text: String) = Toast.makeText(ctx.applicationContext, text, Toast.LENGTH_SHORT).show()
    fun report(r: HomePresets.Result) = toast(when (r) { is HomePresets.Result.Ok -> r.message; is HomePresets.Result.Fail -> r.message })

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = fade.value.coerceIn(0f, 1f) }
            .background(Color.Black.copy(alpha = 0.45f))
            .pointerInput(Unit) { detectTapGestures { if (menuFor != null) menuFor = null else state.close() } },
        contentAlignment = Alignment.Center,
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 110.u, bottom = 150.u),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.u, Alignment.CenterVertically), flingBehavior = rememberIosFling()
        ) {
            item(key = "dnd") {
                val dndOn = dnd?.active == true
                PresetRow(
                    icon = Icons.Rounded.Bedtime, title = "Do Not Disturb", subtitle = if (dndOn) "On" else "Silence all notifications",
                    on = dndOn, onClick = onDnd, onMore = null, modifier = stackFx(0),
                )
            }
            itemsIndexed(presets, key = { _, p -> p.id }) { index, setup ->
                val on = setup.id == activeId
                PresetRow(
                    icon = iconFor(setup.id), title = setup.name, subtitle = if (busyId == setup.id) "..." else if (on) "On" else null,
                    on = on,
                    onClick = {
                        if (busyId == null) {
                            busyId = setup.id
                            scope.launch {
                                val r = HomePresets.apply(ctx, setup.id)
                                busyId = null
                                if (r is HomePresets.Result.Fail) { report(r) } else {
                                    delay(260)
                                    state.close()
                                    host.collapse()
                                }
                            }
                        }
                    },
                    onMore = { menuFor = setup }, modifier = stackFx(index + 1),
                )
            }
            if (presets.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "Belum ada preset. Atur Home seperti yang kamu mau, lalu tekan + untuk menyimpannya.",
                        color = Color.White.copy(alpha = 0.7f), fontSize = 13.us, textAlign = TextAlign.Center, fontFamily = Op.Body,
                        modifier = Modifier.width(260.u).padding(top = 8.u),
                    )
                }
            }
        }
        // Round +: saves the Home as it is now (the name is typed in a small panel, the shade can't show a keyboard).
        GlassButton(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 36.u).size(46.u),
            CircleShape, G.fill,
            onClick = { host.launch(PresetNameActivity.intentNew(ctx, HomePresets.suggestName())) },
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, "Simpan preset baru", tint = Color.White, modifier = Modifier.size(26.u))
            }
        }
        menuFor?.let { target ->
            Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 100.u).width(279.u)
                    .glass(IosShape(28.u), G.fill, GlassProfile.Button)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(vertical = 8.u),
            ) {
                Text(
                    target.name, color = Color.White.copy(alpha = 0.6f), fontSize = 12.us, fontFamily = Op.Body, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 20.u, vertical = 6.u),
                )
                MenuItem("Perbarui dengan tampilan sekarang") {
                    menuFor = null
                    scope.launch { report(HomePresets.saveCurrent(ctx, target.name)) }
                }
                MenuItem("Ganti nama") {
                    menuFor = null
                    host.launch(PresetNameActivity.intentRename(ctx, target.id, target.name))
                }
                MenuItem("Hapus", destructive = true) {
                    menuFor = null
                    scope.launch { report(HomePresets.delete(ctx, target.id)) }
                }
            }
        }
    }
}

@Composable
private fun MenuItem(text: String, destructive: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(44.u).clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 20.u),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text, color = if (destructive) G.red else Color.White, fontSize = 15.us, fontFamily = Op.Body,
            fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** One stadium of the list: glyph on the left, name (and a small state line) centred, "..." on the right. */
@Composable
private fun PresetRow(icon: ImageVector, title: String, subtitle: String?, on: Boolean, onClick: () -> Unit, onMore: (() -> Unit)?, modifier: Modifier = Modifier) {
    val text = Color.White
    GlassButton(modifier.width(279.u).height(67.u), IosShape(50), G.fill, onClick) {
        Box(Modifier.fillMaxSize()) {
            // Only the badge of the icon takes colour when this row is on.
            Box(
                Modifier.align(Alignment.CenterStart).padding(start = 14.u).size(42.u).clip(CircleShape)
                    .background(if (on) Color(0xFFB08D57) else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.u)) }
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 62.u),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    title, color = text, fontSize = 17.us, fontFamily = Op.Body, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                )
                if (subtitle != null) {
                    Text(subtitle, color = text.copy(alpha = 0.55f), fontSize = 13.us, fontFamily = Op.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (onMore != null) {
                Box(
                    Modifier.align(Alignment.CenterEnd).padding(end = 12.u).size(44.u).clip(CircleShape)
                        .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onMore),
                    contentAlignment = Alignment.Center,
                ) { Dots(Color.White) }
            } else {
                Box(Modifier.align(Alignment.CenterEnd).padding(end = 12.u).size(44.u), contentAlignment = Alignment.Center) {
                    Dots(Color.White)
                }
            }
        }
    }
}

@Composable
private fun Dots(color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.u)) {
        repeat(3) { Box(Modifier.size(5.u).clip(CircleShape).background(color)) }
    }
}
