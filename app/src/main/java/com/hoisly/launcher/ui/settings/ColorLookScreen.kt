package com.hoisly.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.data.WidgetEntry
import com.hoisly.launcher.data.WidgetKind
import com.hoisly.launcher.data.WidgetSize
import com.hoisly.launcher.settings.SettingsState
import com.hoisly.launcher.settings.WidgetLook
import com.hoisly.launcher.ui.icon.IconAppearance
import com.hoisly.launcher.ui.icon.hsvToRgb
import com.hoisly.launcher.ui.icon.rgbToHsv
import com.hoisly.launcher.ui.widgets.WidgetBody
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Settings > "Warna ikon & widget". Same idea as the iOS "Customize" sheet (Home Screen > Edit > Customize):
 * a panel rising from the bottom with Terang / Gelap / Otomatis / Berwarna and a colour slider, for the app icons
 * AND for the widgets. The icons and widgets above the panel change as you drag.
 */
@Composable
fun ColorLookScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val settings by vm.settings.state.collectAsStateWithLifecycle()
    val apps = sampleApps(vm, 4)
    Box(Modifier.fillMaxSize()) {
        SettingsPage(title = "Warna ikon & widget", onBack = onBack, bottomPadding = 400.dp) {
            item { SettingsCard { IconPreviewRow(apps, settings) } }
            item { Spacer(Modifier.height(16.dp)) }
            item {
                SettingsCard {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WidgetBody(WidgetEntry("preview-date", WidgetKind.DateBig, WidgetSize.Small, null), Modifier.size(132.dp))
                        WidgetBody(WidgetEntry("preview-clock", WidgetKind.Clock, WidgetSize.Small, null), Modifier.size(132.dp))
                    }
                }
            }
            item {
                SectionFooter(
                    "Pilih Terang, Gelap, Otomatis (ikut tema sistem) atau Berwarna, lalu geser warnanya. " +
                        "Tab Ikon mengubah ikon aplikasi, tab Widget mengubah semua widget bawaan Hoisly. " +
                        "Widget dari aplikasi lain tidak bisa diwarnai.",
                )
            }
        }
        ColorLookSheet(
            settings = settings,
            onUpdate = { change -> vm.settings.update(change) },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/** The bottom panel. [onUpdate] receives a function that turns the current settings into the new ones. */
@Composable
fun ColorLookSheet(
    settings: SettingsState,
    onUpdate: ((SettingsState) -> SettingsState) -> Unit,
    modifier: Modifier = Modifier,
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = icons, 1 = widgets
    val currentOnUpdate by rememberUpdatedState(onUpdate)
    val shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)

    val storedColor = if (tab == 0) settings.iconTintColor else settings.widgetTintColor
    val storedSat = if (tab == 0) settings.iconTintSaturation else settings.widgetTintSaturation
    var hue by remember(tab) { mutableFloatStateOf(rgbToHsv(storedColor)[0]) }
    var sat by remember(tab) { mutableFloatStateOf(storedSat) }
    var touched by remember(tab) { mutableStateOf(false) }

    // Applies the colour while the finger moves, but not on every pixel: icons are redrawn per change.
    LaunchedEffect(hue, sat, touched, tab) {
        if (!touched) return@LaunchedEffect
        delay(90)
        val argb = hsvToRgb(hue, 1f, 1f) or (0xFF shl 24)
        val saturation = sat
        val onIcons = tab == 0
        currentOnUpdate { s ->
            if (onIcons) s.copy(
                iconAppearance = IconAppearance.Tinted,
                iconTintFromWallpaper = false,
                iconTintColor = argb,
                iconTintSaturation = saturation,
            ) else s.copy(
                widgetLook = WidgetLook.Tinted,
                widgetTintColor = argb,
                widgetTintSaturation = saturation,
            )
        }
    }

    val tinted = if (tab == 0) settings.iconAppearance == IconAppearance.Tinted else settings.widgetLook == WidgetLook.Tinted
    val swatchTint = Color(hsvToRgb(hue, 1f, 1f) or (0xFF shl 24))

    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xF2202024))
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .width(38.dp)
                .height(5.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.25f)),
        )
        Spacer(Modifier.height(14.dp))
        SegmentedControl(listOf("Ikon", "Widget"), tab, onSelect = { tab = it })
        Spacer(Modifier.height(16.dp))

        val labels = listOf("Terang", "Gelap", "Otomatis", "Berwarna")
        val selected = if (tab == 0) {
            when (settings.iconAppearance) {
                IconAppearance.Default -> 0
                IconAppearance.Dark -> 1
                IconAppearance.Auto -> 2
                IconAppearance.Tinted -> 3
            }
        } else {
            when (settings.widgetLook) {
                WidgetLook.Own -> -1
                WidgetLook.Light -> 0
                WidgetLook.Dark -> 1
                WidgetLook.Auto -> 2
                WidgetLook.Tinted -> 3
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEachIndexed { index, label ->
                LookTile(label, index, index == selected, swatchTint) {
                    if (tab == 0) {
                        val appearance = when (index) {
                            0 -> IconAppearance.Default
                            1 -> IconAppearance.Dark
                            2 -> IconAppearance.Auto
                            else -> IconAppearance.Tinted
                        }
                        onUpdate { it.copy(iconAppearance = appearance) }
                    } else {
                        val look = when (index) {
                            0 -> WidgetLook.Light
                            1 -> WidgetLook.Dark
                            2 -> WidgetLook.Auto
                            else -> WidgetLook.Tinted
                        }
                        onUpdate { it.copy(widgetLook = look) }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        val hueBrush = remember {
            Brush.horizontalGradient(
                listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f).map { Color(hsvToRgb(it, 1f, 1f) or (0xFF shl 24)) },
            )
        }
        GradientBar(
            value = hue / 360f,
            brush = hueBrush,
            thumb = swatchTint,
            enabled = tinted,
            onChange = { hue = it * 360f; touched = true },
        )
        Spacer(Modifier.height(8.dp))
        GradientBar(
            value = sat,
            brush = Brush.horizontalGradient(listOf(Color.White, swatchTint)),
            thumb = Color.White.mixToward(swatchTint, sat),
            enabled = tinted,
            onChange = { sat = it; touched = true },
        )
        if (tab == 1 && settings.widgetLook != WidgetLook.Own) {
            TextButton(
                onClick = { onUpdate { it.copy(widgetLook = WidgetLook.Own) } },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) { Text("Pakai gaya tiap widget", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp) }
        }
    }
}

private fun Color.mixToward(target: Color, amount: Float): Color {
    val a = amount.coerceIn(0f, 1f)
    return Color(
        red = red + (target.red - red) * a,
        green = green + (target.green - green) * a,
        blue = blue + (target.blue - blue) * a,
    )
}

/** One of Terang / Gelap / Otomatis / Berwarna: a small icon in that look, its name under it, a ring when chosen. */
@Composable
private fun LookTile(label: String, kind: Int, selected: Boolean, tint: Color, onClick: () -> Unit) {
    val corner = RoundedCornerShape(18.dp)
    Column(
        Modifier.width(72.dp).clickable(interactionSource = null, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(corner)
                .then(
                    when (kind) {
                        0 -> Modifier.background(Color(0xFFEFEFF4))
                        1 -> Modifier.background(Color(0xFF111114))
                        2 -> Modifier.drawBehind {
                            drawRect(Color(0xFFEFEFF4))
                            val dark = Path().apply {
                                moveTo(size.width, 0f)
                                lineTo(size.width, size.height)
                                lineTo(0f, size.height)
                                close()
                            }
                            drawPath(dark, Color(0xFF111114))
                        }
                        else -> Modifier.background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.55f), tint.copy(alpha = 0.25f))))
                    },
                )
                .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else Color.White.copy(alpha = 0.14f), corner),
            contentAlignment = Alignment.Center,
        ) {
            val glyph = when (kind) {
                0 -> Color(0xFF3478F6)
                1 -> Color.White
                2 -> Color(0xFF8E8E93)
                else -> tint
            }
            Icon(Icons.Rounded.Cloud, contentDescription = null, tint = glyph, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** A thick rounded track painted with [brush] and a round thumb; tap or drag sets [value] (0..1). */
@Composable
private fun GradientBar(value: Float, brush: Brush, thumb: Color, enabled: Boolean, onChange: (Float) -> Unit) {
    val current by rememberUpdatedState(onChange)
    val thumbSize = 30.dp
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(34.dp)
            .alpha(if (enabled) 1f else 0.5f),
    ) {
        val density = LocalDensity.current
        val travel = with(density) { (maxWidth - thumbSize).toPx() }
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(22.dp)
                .clip(CircleShape)
                .background(brush),
        )
        Box(
            Modifier
                .offset { IntOffset((travel * value.coerceIn(0f, 1f)).roundToInt(), 0) }
                .align(Alignment.CenterStart)
                .size(thumbSize)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
                .padding(4.dp)
                .clip(CircleShape)
                .background(thumb),
        )
        Box(
            Modifier
                .matchParentSize()
                .pointerInput(Unit) {
                    detectTapGestures { p -> current((p.x / size.width).coerceIn(0f, 1f)) }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        current((change.position.x / size.width).coerceIn(0f, 1f))
                    }
                },
        )
    }
}
