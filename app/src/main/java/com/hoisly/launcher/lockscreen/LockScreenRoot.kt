package com.hoisly.launcher.lockscreen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.hoisly.launcher.ui.home.UnlockMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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

@Composable
fun HoislyLockScreen(
    actions: LockActions,
    torchOn: Boolean,
    settingsSignal: Int,
    exit: UnlockExit? = null,
    onExitDone: () -> Unit = {},
) {
    val base = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val scale = minOf(maxWidth.value / REF_WIDTH_DP, maxHeight.value / REF_HEIGHT_DP).coerceIn(MIN_SCALE, MAX_SCALE)
        val scaled = Density(base.density * scale, fontScale = base.fontScale.coerceIn(0.85f, 1.15f))
        CompositionLocalProvider(LocalDensity provides scaled) {
            LockScreenContent(actions, torchOn, settingsSignal, exit, onExitDone)
        }
    }
}

private const val REF_WIDTH_DP = 390f
private const val REF_HEIGHT_DP = 844f
private const val MIN_SCALE = 0.72f
private const val MAX_SCALE = 1.35f

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LockScreenContent(actions: LockActions, torchOn: Boolean, settingsSignal: Int, exit: UnlockExit?, onExitDone: () -> Unit) {
    val context = LocalContext.current
    val prefs by LockScreenPreferences.state.collectAsState()
    val mediaList by MediaRepo.items.collectAsState()
    val notifications by NotifListener.items.collectAsState()
    val wallpaper by rememberLockWallpaper(prefs.wallpaperUri)
    val battery = rememberBattery(context)
    val preset = LockPreset.from(prefs.preset)
    val weather = rememberLockWeather()
    val backdrop = remember { LockBackdropState() }
    var dragDistance by remember { mutableFloatStateOf(0f) }
    val settle = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var currentTime by remember { mutableStateOf(LocalDateTime.now()) }
    var expanded by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(settingsSignal > 0) }
    val requestUnlock = { actions.unlock() }
    val exiting = exit != null
    val exitProgress = remember { Animatable(0f) }
    val exitFx = remember(exiting) { derivedStateOf { if (exiting) UnlockMotion.lockFx(exitProgress.value) else null } }
    val exitDone by rememberUpdatedState(onExitDone)

    LaunchedEffect(exit) {
        val request = exit ?: return@LaunchedEffect
        UnlockMotion.playLock(exitProgress, request.speedPercent)
        exitDone()
    }
    LaunchedEffect(settingsSignal) { if (settingsSignal > 0) showSettings = true }
    LaunchedEffect(Unit) {
        while (true) { currentTime = LocalDateTime.now(); delay(1_000L) }
    }
    LaunchedEffect(wallpaper) {
        val source = wallpaper
        backdrop.blurred = if (source == null) null else withContext(Dispatchers.Default) { blurForGlass(source) }
    }
    LaunchedEffect(notifications.size) { if (notifications.size <= 1) expanded = false }

    // ── Time / date ──────────────────────────────────────────────────────────
    val is24 = prefs.use24Hour ?: android.text.format.DateFormat.is24HourFormat(context)
    val clock = remember(currentTime.hour, currentTime.minute, is24) {
        clockParts(currentTime.hour, currentTime.minute, is24Hour = is24)
    }
    val datePattern = prefs.dateFormat.ifBlank { "EEEE, d MMM" }
    val dateText = remember(currentTime.toLocalDate(), datePattern) {
        val locale = Locale.getDefault()
        SimpleDateFormat(datePattern, locale).format(Date()).replaceFirstChar { it.titlecase(locale) }
    }
    val presetDate = remember(currentTime.toLocalDate()) { SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date()) }
    val dayName = remember(currentTime.toLocalDate()) {
        SimpleDateFormat("EEEE", Locale.getDefault()).format(Date()).replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }
    val media = mediaList.firstOrNull { it.playing } ?: mediaList.firstOrNull()
    val unlockThresholdPx = with(LocalDensity.current) { 115.dp.toPx() }
    val clockShare by animateFloatAsState(if (expanded) 0.24f else 0.36f, spring(dampingRatio = 0.82f, stiffness = 380f), label = "clockShare")

    // ── Clock style (dari prefs baru) ─────────────────────────────────────────
    val clockFontModel = prefs.resolvedFontModel()
    val clockRenderStyle = prefs.resolvedRenderStyle()
    val clockPrimary = prefs.resolvedPrimaryColor()
    val clockSecondary = prefs.resolvedSecondaryColor()

    // ── Widget slots ──────────────────────────────────────────────────────────
    val widgetSlots = remember(prefs.widgetSlots) { prefs.resolvedWidgetSlots() }

    CompositionLocalProvider(LocalLockBackdrop provides backdrop) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(Color.Black)
                .onSizeChanged { backdrop.rootSize = it }
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                    onLongClick = { showSettings = true },
                )
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragDistance > unlockThresholdPx) { requestUnlock(); dragDistance = 0f }
                            else scope.launch {
                                settle.snapTo(dragDistance); dragDistance = 0f
                                settle.animateTo(0f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 420f))
                            }
                        },
                        onDragCancel = { scope.launch { settle.snapTo(dragDistance); dragDistance = 0f; settle.animateTo(0f, spring(stiffness = 420f)) } },
                        onVerticalDrag = { _, delta ->
                            scope.launch { settle.snapTo(0f) }
                            dragDistance = (dragDistance - delta).coerceAtLeast(0f)
                        },
                    )
                },
        ) {
            val screenHeight = maxHeight
            val current = wallpaper
            val lift = maxOf(dragDistance, settle.value)
            val rimRadiusPx = with(LocalDensity.current) { 46.dp.toPx() }
            val cornerPx = rimRadiusPx * (lift / 40f).coerceIn(0f, 1f)

            Box(Modifier.fillMaxSize().background(Color.Black)) {
                if (current != null) Image(current, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        translationY = -lift
                        shape = RoundedCornerShape(bottomStart = cornerPx.toDp(), bottomEnd = cornerPx.toDp())
                        clip = true
                        val sh = if (cornerPx > 1f) 28.dp.toPx() * (lift / 60f).coerceIn(0f, 1f) else 0f
                        shadowElevation = sh
                        ambientShadowColor = androidx.compose.ui.graphics.Color.Black
                        spotShadowColor = androidx.compose.ui.graphics.Color.Black
                    }
                    .drawWithContent {
                        drawContent()
                        if (cornerPx > 1f) {
                            val w = size.width; val h = size.height; val r = cornerPx
                            val path = androidx.compose.ui.graphics.Path().apply {
                                moveTo(0f, h - r)
                                arcTo(androidx.compose.ui.geometry.Rect(0f, h - 2 * r, 2 * r, h), 180f, -90f, false)
                                lineTo(w - r, h)
                                arcTo(androidx.compose.ui.geometry.Rect(w - 2 * r, h - 2 * r, w, h), 90f, -90f, false)
                                lineTo(w, h - r)
                            }
                            drawPath(path, Color.White.copy(alpha = 0.45f), style = Stroke(width = 1.2.dp.toPx()))
                        }
                    },
            ) {
                if (current != null) Image(
                    current, null,
                    Modifier.fillMaxSize().graphicsLayer {
                        val fx = exitFx.value
                        if (fx != null) {
                            scaleX = fx.wallpaperScale; scaleY = fx.wallpaperScale
                            val blur = fx.wallpaperBlurDp * density
                            if (blur > 0.5f) renderEffect = BlurEffect(blur, blur, TileMode.Clamp)
                        }
                    },
                    contentScale = ContentScale.Crop,
                )
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = .16f),
                    .30f to Color.Transparent,
                    .72f to Color.Transparent,
                    1f to Color.Black.copy(alpha = .30f),
                )))

                // ── Main content column ───────────────────────────────────────
                Column(
                    Modifier.fillMaxSize()
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .graphicsLayer {
                            alpha = (1f - lift / (unlockThresholdPx * 3.2f)).coerceIn(.45f, 1f)
                            val fx = exitFx.value
                            if (fx != null) { scaleX = fx.contentScale; scaleY = fx.contentScale; alpha *= fx.contentAlpha }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(8.dp + prefs.clockOffsetY.dp))

                    if (preset == LockPreset.IOS_GLASS) {
                        Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.height(6.dp))
                        LockDate(dateText)
                        Spacer(Modifier.height(4.dp))

                        // ── STYLED CLOCK (baru) ───────────────────────────────
                        StyledClock(
                            text = clock.text,
                            fontModel = clockFontModel,
                            renderStyle = clockRenderStyle,
                            primaryColor = clockPrimary,
                            secondaryColor = clockSecondary,
                            brightness = prefs.clockBrightness,
                            modifier = Modifier.fillMaxWidth(0.9f).height(screenHeight * clockShare),
                        )

                        Spacer(Modifier.height(14.dp))

                        // ── WIDGET LAYER (baru) ───────────────────────────────
                        if (prefs.showWidgetSlots) {
                            // Widget layer overlay — tidak inside Column; pakai Box di bawah
                        } else if (prefs.showWidgets) {
                            DeviceBatteryWidget(battery.first, battery.second)
                        }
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
                            fingerprintColor = Color(prefs.fingerprintColor),
                            fingerprintIcon = prefs.fingerprintIcon,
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

                // ── Widget layer overlay (di luar Column, bebas posisi) ───────
                if (preset == LockPreset.IOS_GLASS && prefs.showWidgetSlots) {
                    LockWidgetLayer(
                        slots = widgetSlots,
                        weather = weather,
                        editMode = prefs.widgetEditMode,
                        torchOn = torchOn,
                        onTorch = actions.toggleTorch,
                        onCamera = actions.openCamera,
                        onSlotMoved = { id, xF, yF ->
                            val newSlots = widgetSlots.map { if (it.id == id) it.copy(xFraction = xF, yFraction = yF) else it }
                            LockScreenPreferences.update(context) { it.copy(widgetSlots = newSlots.serialize()) }
                        },
                        onSlotResized = { id, wF, hF ->
                            val newSlots = widgetSlots.map { if (it.id == id) it.copy(widthFraction = wF, heightFraction = hF) else it }
                            LockScreenPreferences.update(context) { it.copy(widgetSlots = newSlots.serialize()) }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            if (showSettings) LockQuickSettings(
                prefs,
                clockFontModel, clockRenderStyle, clockPrimary,
                onWallpaper = actions.pickWallpaper,
                onDismiss = { showSettings = false },
            )
        }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  QUICK SETTINGS (long-press) — ditambah pilihan gaya jam
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
private fun LockQuickSettings(
    prefs: LockScreenPreferences,
    fontModel: ClockFontModel,
    renderStyle: ClockRenderStyle,
    primaryColor: Color,
    onWallpaper: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var brightness by remember { mutableFloatStateOf(prefs.clockBrightness) }
    var offsetY by remember { mutableFloatStateOf(prefs.clockOffsetY) }
    var owner by remember { mutableStateOf(prefs.ownerName) }
    var banner by remember { mutableStateOf(prefs.bannerText) }
    val current = LockPreset.from(prefs.preset)
    val sliderColors = SliderDefaults.colors(
        thumbColor = Color.White,
        activeTrackColor = Color.White,
        inactiveTrackColor = Color.White.copy(alpha = .25f),
    )
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(12.dp)
                    .heightIn(max = 580.dp)
                    .background(Color(0xF21C1C1E), RoundedCornerShape(28.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Lock Screen", color = Color.White, style = TextStyle(fontFamily = LockRoundedFont, fontSize = 20.sp))

                // ── Preset ────────────────────────────────────────────────────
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

                // ── Font model ────────────────────────────────────────────────
                Text("Gaya Font Jam", color = Color.White.copy(alpha = .85f), fontSize = 14.sp)
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ClockFontModel.values()) { model ->
                        val sel = prefs.clockFontModel == model.id
                        Box(
                            Modifier
                                .background(
                                    if (sel) Color(0xFF0A84FF) else Color.White.copy(alpha = .10f),
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { LockScreenPreferences.update(context) { it.copy(clockFontModel = model.id) } }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(model.label, color = Color.White, fontSize = 12.sp)
                        }
                    }
                }

                // ── Render style ──────────────────────────────────────────────
                Text("Gaya Efek Jam", color = Color.White.copy(alpha = .85f), fontSize = 14.sp)
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ClockRenderStyle.values()) { style ->
                        val sel = prefs.clockRenderStyle == style.id
                        Box(
                            Modifier
                                .background(
                                    if (sel) Color(0xFF0A84FF) else Color.White.copy(alpha = .10f),
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { LockScreenPreferences.update(context) { it.copy(clockRenderStyle = style.id) } }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(style.label, color = Color.White, fontSize = 12.sp)
                        }
                    }
                }

                // ── Color preset ──────────────────────────────────────────────
                Text("Warna Jam", color = Color.White.copy(alpha = .85f), fontSize = 14.sp)
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ClockColorPreset.values().filter { it != ClockColorPreset.CUSTOM }) { cp ->
                        val sel = prefs.clockColorPreset == cp.id
                        Box(
                            Modifier.size(36.dp)
                                .background(cp.primary, CircleShape)
                                .then(if (sel) Modifier.border(2.5.dp, Color.White, CircleShape) else Modifier)
                                .clickable { LockScreenPreferences.update(context) { it.copy(clockColorPreset = cp.id) } },
                        )
                    }
                }

                // ── Tampilkan ─────────────────────────────────────────────────
                Text("Tampilkan", color = Color.White.copy(alpha = .85f), fontSize = 14.sp)
                SheetSwitch("Widget (iOS style)", prefs.showWidgetSlots) { v -> LockScreenPreferences.update(context) { it.copy(showWidgetSlots = v) } }
                SheetSwitch("Kartu musik", prefs.showMusic) { v -> LockScreenPreferences.update(context) { it.copy(showMusic = v) } }
                SheetSwitch("Notifikasi", prefs.showNotifications) { v -> LockScreenPreferences.update(context) { it.copy(showNotifications = v) } }
                SheetSwitch("Edit mode widget", prefs.widgetEditMode) { v -> LockScreenPreferences.update(context) { it.copy(widgetEditMode = v) } }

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
                        label = { Text("Teks banner") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                }

                // ── Brightness ────────────────────────────────────────────────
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

                // ── Offset Y ──────────────────────────────────────────────────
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

                // ── Wallpaper ─────────────────────────────────────────────────
                SheetButton("Ganti wallpaper") { onDismiss(); onWallpaper() }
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
        Modifier.fillMaxWidth()
            .background(if (primary) Color(0xFF0A84FF) else Color.White.copy(alpha = .12f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White, fontSize = 15.sp) }
}

// LazyRow items helper (alias untuk menghindari import konflik)
private fun <T> androidx.compose.foundation.lazy.LazyListScope.items(
    items: Array<T>,
    itemContent: @Composable androidx.compose.foundation.lazy.LazyItemScope.(item: T) -> Unit,
) = items(items.toList(), itemContent = itemContent)

private fun <T> androidx.compose.foundation.lazy.LazyListScope.items(
    items: List<T>,
    itemContent: @Composable androidx.compose.foundation.lazy.LazyItemScope.(item: T) -> Unit,
) {
    items.forEach { item ->
        item { itemContent(item) }
    }
}
