package com.hoisly.launcher.lockscreen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hoisly.launcher.controlcenter.MediaRepo
import com.hoisly.launcher.controlcenter.NotifListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.util.Date
import java.util.Locale

/** Actions stay in the Activity so system functions are isolated from screen presentation. */
class LockActions(
    val unlock: () -> Unit,
    val toggleTorch: () -> Unit,
    val openCamera: () -> Unit,
    val pickWallpaper: () -> Unit,
)

/**
 * The Hoisly lock screen — one fixed look copied from the "PRESET V11 iOS GLASS" KLCK preset:
 * lock icon, "Senin, 2 Nov" date, the huge tall glass clock, the battery widget with the phone's
 * type name, glass music widget, stacked scrolling notifications on blurred wallpaper, fingerprint
 * ring, flashlight / "● N Notification" / camera and the home bar.
 *
 * Nothing is customisable except the wallpaper and the clock brightness (long-press the screen).
 */
@Composable
fun HoislyLockScreen(actions: LockActions, torchOn: Boolean, settingsSignal: Int) {
    val base = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        // Responsive: the layout was tuned on a 390 x 844 dp phone. Every dp / sp inside is scaled by how much
        // the real screen differs from that (the smaller of the width and height ratios, so nothing is pushed
        // off a short or narrow screen), and the system font size is capped so big text cannot break the layout.
        val scale = minOf(maxWidth.value / REF_WIDTH_DP, maxHeight.value / REF_HEIGHT_DP).coerceIn(MIN_SCALE, MAX_SCALE)
        val scaled = Density(base.density * scale, fontScale = base.fontScale.coerceIn(0.85f, 1.15f))
        CompositionLocalProvider(LocalDensity provides scaled) {
            LockScreenContent(actions, torchOn, settingsSignal)
        }
    }
}

private const val REF_WIDTH_DP = 390f
private const val REF_HEIGHT_DP = 844f
private const val MIN_SCALE = 0.72f
private const val MAX_SCALE = 1.35f

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LockScreenContent(actions: LockActions, torchOn: Boolean, settingsSignal: Int) {
    val context = LocalContext.current
    val prefs by LockScreenPreferences.state.collectAsState()
    val mediaList by MediaRepo.items.collectAsState()
    val notifications by NotifListener.items.collectAsState()
    val wallpaper by rememberLockWallpaper(prefs.wallpaperUri)
    val tilt = rememberLockTilt(prefs.wallpaperMoving)
    val battery = rememberBattery(context)
    val preset = LockPreset.from(prefs.preset)
    val weather = rememberLockWeather()
    val backdrop = remember { LockBackdropState() }
    var dragDistance by remember { mutableFloatStateOf(0f) }
    var currentTime by remember { mutableStateOf(LocalDateTime.now()) }
    var expanded by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(settingsSignal > 0) }
    val requestUnlock = { actions.unlock() }
    LaunchedEffect(settingsSignal) { if (settingsSignal > 0) showSettings = true }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalDateTime.now()
            delay(1_000L)
        }
    }
    LaunchedEffect(wallpaper) {
        val source = wallpaper
        backdrop.blurred = if (source == null) null else withContext(Dispatchers.Default) { blurForGlass(source) }
    }
    LaunchedEffect(notifications.size) { if (notifications.size <= 1) expanded = false }

    val clock = remember(currentTime.hour, currentTime.minute) { clockParts(currentTime.hour, currentTime.minute, is24Hour = false) }
    val dateText = remember(currentTime.toLocalDate()) {
        val locale = Locale.getDefault()
        SimpleDateFormat("EEEE, d MMM", locale).format(Date()).replaceFirstChar { it.titlecase(locale) }
    }
    val presetDate = remember(currentTime.toLocalDate()) { SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date()) }
    val dayName = remember(currentTime.toLocalDate()) {
        SimpleDateFormat("EEEE", Locale.getDefault()).format(Date()).replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }
    val media = mediaList.firstOrNull { it.playing } ?: mediaList.firstOrNull()
    val unlockThresholdPx = with(LocalDensity.current) { 115.dp.toPx() }
    // iOS: the clock steps back (smaller) while the notification list is spread open.
    val clockShare by animateFloatAsState(if (expanded) 0.24f else 0.36f, spring(dampingRatio = 0.82f, stiffness = 380f), label = "clockShare")

    CompositionLocalProvider(LocalLockBackdrop provides backdrop) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(Color.Black)
                .onSizeChanged { backdrop.rootSize = it }
                .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}, onLongClick = { showSettings = true })
                ,
        ) {
            val screenHeight = maxHeight
            val current = wallpaper
            if (current != null) {
                Image(
                    current, null,
                    Modifier.fillMaxSize()
                        .graphicsLayer {
                            translationX = if (prefs.wallpaperMoving) (tilt.x * LOCK_MOTION_MAX_DP).dp.toPx() else 0f
                            translationY = if (prefs.wallpaperMoving) (tilt.y * LOCK_MOTION_MAX_DP).dp.toPx() else 0f
                            scaleX = if (prefs.wallpaperMoving) 1.055f else 1f
                            scaleY = if (prefs.wallpaperMoving) 1.055f else 1f
                        }
                        .blur((prefs.wallpaperBlurPercent * 0.24f).dp),
                    contentScale = ContentScale.Crop,
                )
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0f to Color.Black.copy(alpha = .16f), .30f to Color.Transparent, .72f to Color.Transparent, 1f to Color.Black.copy(alpha = .30f),
            )))
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)
                    .graphicsLayer {
                        translationY = -dragDistance * .35f
                        alpha = (1f - dragDistance / (unlockThresholdPx * 2.1f)).coerceIn(.3f, 1f)
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Only the height changes: the clock keeps its size and shape, it is just lowered (see settings).
                Spacer(Modifier.height(8.dp + prefs.clockOffsetY.dp))
                if (preset == LockPreset.IOS_GLASS) {
                    Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(6.dp))
                    LockDate(dateText)
                    Spacer(Modifier.height(4.dp))
                    GlassClock(
                        clock.text, prefs.clockBrightness,
                        Modifier.fillMaxWidth(0.9f).height(screenHeight * clockShare),
                    )
                    Spacer(Modifier.height(14.dp))
                    if (prefs.showWidgets) DeviceBatteryWidget(battery.first, battery.second)
                } else {
                    PresetHeader(preset, presetDate, requestUnlock)
                    Spacer(Modifier.height(6.dp))
                    PresetBody(
                        preset,
                        PresetData(clock, battery.first, battery.second, weather, dayName, remember { deviceTypeName(context) }),
                        prefs,
                    )
                }
                LockFeed(
                    media = if (prefs.showMusic) media else null,
                    notifications = if (prefs.showNotifications) notifications else emptyList(),
                    expanded = expanded,
                    onExpandedChange = { expanded = it },
                    onDismiss = { item -> NotifListener.instance?.dismiss(item) },
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                )
                if (preset == LockPreset.IOS_GLASS) {
                    LockBottomControls(
                        notificationCount = notifications.size,
                        torchOn = torchOn,
                        onUnlock = requestUnlock,
                        onTorch = actions.toggleTorch,
                        onCamera = actions.openCamera,
                        onNotifications = { if (notifications.size > 1) expanded = !expanded },
                        modifier = Modifier.pointerInput(Unit) {
                            var swipe = 0f
                            detectVerticalDragGestures(
                                onDragEnd = { if (swipe < -unlockThresholdPx) requestUnlock(); swipe = 0f },
                                onDragCancel = { swipe = 0f },
                                onVerticalDrag = { _, delta -> swipe += delta },
                            )
                        },
                    )
                } else {
                    PresetBottomControls(
                        preset = preset,
                        notificationCount = notifications.size,
                        owner = prefs.ownerName.ifBlank { remember { deviceTypeName(context) } },
                        torchOn = torchOn,
                        onTorch = actions.toggleTorch,
                        onCamera = actions.openCamera,
                        onNotifications = { if (notifications.size > 1) expanded = !expanded },
                    )
                }
            }
            if (showSettings) LockQuickSettings(prefs, onWallpaper = actions.pickWallpaper, onDismiss = { showSettings = false })
        }
    }
}

/**
 * The only lock-screen settings left: change the wallpaper (or go back to the system one) and
 * make the glass clock more transparent or brighter.
 */
@Composable
private fun LockQuickSettings(prefs: LockScreenPreferences, onWallpaper: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var brightness by remember { mutableFloatStateOf(prefs.clockBrightness) }
    var offsetY by remember { mutableFloatStateOf(prefs.clockOffsetY) }
    var owner by remember { mutableStateOf(prefs.ownerName) }
    var banner by remember { mutableStateOf(prefs.bannerText) }
    var blurPercent by remember { mutableFloatStateOf(prefs.wallpaperBlurPercent) }
    var moving by remember { mutableStateOf(prefs.wallpaperMoving) }
    val current = LockPreset.from(prefs.preset)
    val sliderColors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = .25f))
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(12.dp)
                    .heightIn(max = 560.dp)
                    .background(Color(0xF21C1C1E), RoundedCornerShape(28.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Lock Screen", color = Color.White, style = TextStyle(fontFamily = LockRoundedFont, fontSize = 20.sp))

                Text("Preset / tema", color = Color.White.copy(alpha = .85f), fontSize = 14.sp)
                LockPreset.values().forEach { p ->
                    val selected = p == current
                    Column(
                        Modifier.fillMaxWidth()
                            .background(if (selected) Color(0xFF0A84FF) else Color.White.copy(alpha = .10f), RoundedCornerShape(14.dp))
                            .clickable { LockScreenPreferences.update(context) { it.copy(preset = p.id) } }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(p.label, color = Color.White, fontSize = 15.sp)
                        Text(p.hint, color = Color.White.copy(alpha = .65f), fontSize = 11.sp)
                    }
                }

                Text("Tampilkan", color = Color.White.copy(alpha = .85f), fontSize = 14.sp)
                SheetSwitch("Widget (baterai, cuaca, hari)", prefs.showWidgets) { v -> LockScreenPreferences.update(context) { it.copy(showWidgets = v) } }
                SheetSwitch("Kartu musik", prefs.showMusic) { v -> LockScreenPreferences.update(context) { it.copy(showMusic = v) } }
                SheetSwitch("Notifikasi", prefs.showNotifications) { v -> LockScreenPreferences.update(context) { it.copy(showNotifications = v) } }

                if (current != LockPreset.IOS_GLASS) {
                    Text("Teks preset", color = Color.White.copy(alpha = .85f), fontSize = 14.sp)
                    OutlinedTextField(
                        value = owner,
                        onValueChange = { owner = it.take(MAX_LOCK_TEXT); LockScreenPreferences.update(context) { p -> p.copy(ownerName = owner) } },
                        label = { Text("Nama (kosong = nama HP)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = banner,
                        onValueChange = { banner = it.take(MAX_LOCK_TEXT); LockScreenPreferences.update(context) { p -> p.copy(bannerText = banner) } },
                        label = { Text("Teks banner (kosong = bawaan preset)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                }

                Text("Kecerahan jam", color = Color.White.copy(alpha = .85f), fontSize = 14.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Transparan", color = Color.White.copy(alpha = .55f), fontSize = 12.sp)
                    Slider(
                        value = brightness,
                        onValueChange = { brightness = it; LockScreenPreferences.update(context) { p -> p.copy(clockBrightness = it) } },
                        valueRange = MIN_CLOCK_BRIGHTNESS..MAX_CLOCK_BRIGHTNESS,
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        colors = sliderColors,
                    )
                    Text("Terang", color = Color.White.copy(alpha = .55f), fontSize = 12.sp)
                }
                Text("Tinggi jam", color = Color.White.copy(alpha = .85f), fontSize = 14.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Atas", color = Color.White.copy(alpha = .55f), fontSize = 12.sp)
                    Slider(
                        value = offsetY,
                        onValueChange = { offsetY = it; LockScreenPreferences.update(context) { p -> p.copy(clockOffsetY = it) } },
                        valueRange = MIN_CLOCK_OFFSET_Y..MAX_CLOCK_OFFSET_Y,
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        colors = sliderColors,
                    )
                    Text("Bawah", color = Color.White.copy(alpha = .55f), fontSize = 12.sp)
                }
                SheetButton("Pilih wallpaper dari galeri") { onDismiss(); onWallpaper() }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Moving wallpaper", color = Color.White, fontSize = 14.sp)
                        Text("Gerakan pelan seperti efek parallax", color = Color.White.copy(alpha = .55f), fontSize = 11.sp)
                    }
                    Switch(
                        checked = moving,
                        onCheckedChange = {
                            moving = it
                            LockScreenPreferences.update(context) { p -> p.copy(wallpaperMoving = it) }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF5577AA)),
                    )
                }
                Text("Blur wallpaper", color = Color.White.copy(alpha = .85f), fontSize = 14.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Slider(
                        value = blurPercent,
                        onValueChange = {
                            blurPercent = it
                            LockScreenPreferences.update(context) { p -> p.copy(wallpaperBlurPercent = it) }
                        },
                        valueRange = 0f..100f,
                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                        colors = sliderColors,
                    )
                    Text("${blurPercent.toInt()}%", color = Color.White, fontSize = 13.sp)
                }
                if (prefs.wallpaperUri.isNotBlank()) {
                    SheetButton("Pakai wallpaper sistem") { LockScreenPreferences.update(context) { it.copy(wallpaperUri = "") } }
                }
                SheetButton("Selesai", primary = true, onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun SheetSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF34C759), checkedThumbColor = Color.White),
        )
    }
}

@Composable
private fun SheetButton(label: String, primary: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().background(if (primary) Color(0xFF0A84FF) else Color.White.copy(alpha = .12f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White, fontSize = 15.sp) }
}
