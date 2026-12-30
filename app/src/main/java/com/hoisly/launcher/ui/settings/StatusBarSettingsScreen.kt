package com.hoisly.launcher.ui.settings

import com.hoisly.launcher.ui.shape.iosCorner
import com.hoisly.launcher.ui.theme.rememberIosFling
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akira.island.ui.Perms
import com.hoisly.launcher.R
import com.hoisly.launcher.statusbar.StatusBarColorMode
import com.hoisly.launcher.statusbar.StatusBarPreferences
import com.hoisly.launcher.statusbar.StatusBarState
import com.hoisly.launcher.statusbar.StatusBarStore
import com.hoisly.launcher.statusbar.StatusBarView
import com.hoisly.launcher.statusbar.SystemIconHider
import kotlin.math.roundToInt

private val PreviewState = StatusBarState(time = "1:55", silent = true, signalLevel = 3, networkLabel = "5G", cellularData = true, wifiConnected = true, wifiLevel = 3, batteryPercent = 69, charging = true, bluetooth = true, alarm = true, headphones = true, bluetoothAudio = true, headsetBattery = 78, vpn = true, location = true)
private const val GRANT_COMMAND = "adb shell pm grant com.hoisly.launcher android.permission.WRITE_SECURE_SETTINGS"

/** Status bar settings: switch, live preview, colour mode, visible elements, size and spacing. */
@Composable
fun StatusBarSettingsScreen(onBack: () -> Unit, onOpenHideStatusBar: () -> Unit) {
    val context = LocalContext.current
    remember { StatusBarStore.init(context) }
    val prefs by StatusBarStore.state.collectAsStateWithLifecycle()
    var accessibility by remember { mutableStateOf(Perms.accessibility(context)) }
    var secureGranted by remember { mutableStateOf(SystemIconHider.canWrite(context)) }
    LifecycleResumeEffect(Unit) {
        accessibility = Perms.accessibility(context)
        secureGranted = SystemIconHider.canWrite(context)
        onPauseOrDispose { }
    }
    fun save(change: (StatusBarPreferences) -> StatusBarPreferences) = StatusBarStore.update(change)

    // Sliders keep the dragged values in a draft (so the preview follows the finger) and save once released.
    var draft by remember(prefs) { mutableStateOf(prefs) }
    // The preview shows the set being edited: dragging a Duo slider previews Duo, a Normal slider previews the normal row.
    var previewDuo by remember { mutableStateOf<Boolean?>(null) }

    val status = when {
        !prefs.enabled -> R.string.statusbar_off
        !accessibility -> R.string.statusbar_need_service
        else -> R.string.statusbar_ready
    }

    SettingsPage(stringResource(R.string.statusbar_title), onBack) {
        item { StatusBarPreview(draft.copy(duoMode = previewDuo ?: prefs.duoMode)) }
        item { SectionGap() }
        item {
            SettingsCard {
                SwitchRow(stringResource(R.string.statusbar_enable), prefs.enabled, { value -> save { it.copy(enabled = value) } })
                NavRow(
                    Icons.Rounded.Accessibility,
                    stringResource(R.string.statusbar_service),
                    onClick = { Perms.openAccessibility(context) },
                    value = stringResource(if (accessibility) R.string.statusbar_allowed else R.string.statusbar_allow),
                    tileColor = SettingsStyle.Tile.Purple,
                )
                var forceKeep by remember { mutableStateOf(com.hoisly.launcher.controlcenter.A11yKeeper.forceKeep(context)) }
                SwitchRow("Paksa tetap aktif", forceKeep, { v ->
                    forceKeep = v
                    com.hoisly.launcher.controlcenter.A11yKeeper.setForceKeep(context, v)
                })
            }
            SectionFooter(stringResource(status))
            SectionFooter("Paksa tetap aktif: kalau Clear all di Recent mematikan layanan Hoisly, status bar, Control Center, dan island dipulihkan otomatis dalam ±3 detik. Butuh Shizuku aktif (atau izin WRITE_SECURE_SETTINGS). Selama menyala, mematikan aksesibilitas dari Setelan HP juga akan dibatalkan; matikan saklar ini dulu.")
        }
        // Every group below is a collapsed card: tap the arrow to open it, tap again to hide it (no long scrolling).
        item { CardGap() }
        item {
            ExpandCard(stringResource(R.string.statusbar_section_color)) {
                Column(Modifier.padding(horizontal = SettingsStyle.RowPadding, vertical = 12.dp)) {
                    SegmentedControl(
                        options = listOf(
                            stringResource(R.string.statusbar_color_auto),
                            stringResource(R.string.statusbar_color_black),
                            stringResource(R.string.statusbar_color_white),
                        ),
                        selectedIndex = prefs.colorMode.ordinal,
                        onSelect = { index -> save { it.copy(colorMode = StatusBarColorMode.entries[index]) } },
                    )
                }
            }
            SectionFooter(stringResource(R.string.statusbar_color_footer))
        }

        // ---- Mode iOS Duo: the switch, and right under it its own settings (hidden until the arrow is tapped).
        item { SectionHeader("Mode") }
        item {
            SettingsCard {
                SwitchRow("Mode iOS Duo", prefs.duoMode, { v -> previewDuo = null; save { it.copy(duoMode = v, iosOld = it.iosOld && !v) } })
                SwitchRow("Mode iOS Old", prefs.iosOld, { v -> previewDuo = null; save { it.copy(iosOld = v, duoMode = it.duoMode && !v) } })
                SubExpand("Pengaturan iOS Duo") {
                    LayoutSliders(
                        scale = prefs.duoScale, padding = prefs.duoPadding, offset = prefs.duoVerticalOffset,
                        onLive = { sc, pd, of -> previewDuo = true; draft = draft.copy(duoScale = sc, duoPadding = pd, duoVerticalOffset = of) },
                        onSave = { sc, pd, of -> save { it.copy(duoScale = sc, duoPadding = pd, duoVerticalOffset = of) } },
                    )
                }
            }
            SectionFooter("Wi-Fi di tengah, baterai melingkar di sekelilingnya, sinyal jadi titik-titik di bawah Wi-Fi. Di kanan hanya jam dan cincin; semua indikator lain pindah ke kiri.")
        }

        // ---- Clock: one card, normal and Duo each with their own settings.
        item { CardGap() }
        item {
            ExpandCard("Jam") {
                SubExpand("Mode normal") {
                    ClockWeightRow(prefs.clockWeight) { w -> previewDuo = false; save { it.copy(clockWeight = w) } }
                    LayoutSliders(
                        scale = prefs.clockScale, padding = prefs.clockPadding, offset = prefs.clockVerticalOffset,
                        onLive = { sc, pd, of -> previewDuo = false; draft = draft.copy(clockScale = sc, clockPadding = pd, clockVerticalOffset = of) },
                        onSave = { sc, pd, of -> save { it.copy(clockScale = sc, clockPadding = pd, clockVerticalOffset = of) } },
                    )
                }
                SubExpand("Mode iOS Duo") {
                    ClockWeightRow(prefs.clockDuoWeight) { w -> previewDuo = true; save { it.copy(clockDuoWeight = w) } }
                    LayoutSliders(
                        scale = prefs.clockDuoScale, padding = prefs.clockDuoPadding, offset = prefs.clockDuoVerticalOffset,
                        paddingTitle = "Jarak ke ikon",
                        onLive = { sc, pd, of -> previewDuo = true; draft = draft.copy(clockDuoScale = sc, clockDuoPadding = pd, clockDuoVerticalOffset = of) },
                        onSave = { sc, pd, of -> save { it.copy(clockDuoScale = sc, clockDuoPadding = pd, clockDuoVerticalOffset = of) } },
                    )
                }
            }
            SectionFooter("Mode normal: jam di pojok kiri. Mode iOS Duo: jam di samping cincin. Keduanya terpisah.")
        }

        // ---- One card per icon. Each has its own switch, and (hidden) its own size / sideways / vertical for Normal and Duo.
        item { SectionHeader("Ikon") }
        for ((key, title) in ELEMENT_ORDER) {
            item(key = "el_$key") {
                ElementCard(key, title, prefs) { duo -> previewDuo = duo }
                Spacer(Modifier.height(12.dp))
            }
        }
        item {
            SectionFooter("Tombol di kanan judul = tampil / sembunyi. Ketuk panahnya untuk membuka ukuran, geser samping, dan geser vertikal, terpisah untuk Mode normal dan Mode iOS Duo. Mode normal: di kanan hanya baterai, sinyal, Wi-Fi; lokasi dan indikator lain di kiri setelah jam.")
        }

        // ---- Whole right-hand group, normal mode (move/resize all right-hand icons together).
        item { CardGap() }
        item {
            ExpandCard("Posisi semua ikon kanan · Mode normal") {
                LayoutSliders(
                    scale = prefs.scale, padding = prefs.sidePadding, offset = prefs.verticalOffset,
                    onLive = { sc, pd, of -> previewDuo = false; draft = draft.copy(scale = sc, sidePadding = pd, verticalOffset = of) },
                    onSave = { sc, pd, of -> save { it.copy(scale = sc, sidePadding = pd, verticalOffset = of) } },
                )
            }
            SectionFooter(stringResource(R.string.statusbar_normal_footer))
        }
        item { SectionHeader(stringResource(R.string.statusbar_section_system)) }
        item {
            SettingsCard {
                NavRow(
                    Icons.Rounded.VisibilityOff,
                    "Hide Status Bar",
                    onClick = onOpenHideStatusBar,
                    value = "Shizuku",
                    tileColor = SettingsStyle.Tile.Indigo,
                )
                SwitchRow(
                    stringResource(R.string.statusbar_hide_system),
                    prefs.hideSystemIcons && secureGranted,
                    { v -> if (secureGranted) save { it.copy(hideSystemIcons = v) } },
                )
            }
            SectionFooter("Pengaturan Hide Status Bar memakai mesin CleanBar di dalam Hoisly. Izin Shizuku diberikan kepada Hoisly, bukan aplikasi CleanBar terpisah.")
            SectionFooter(
                if (secureGranted) stringResource(R.string.statusbar_hide_system_footer)
                else stringResource(R.string.statusbar_hide_system_grant, GRANT_COMMAND),
            )
        }
        item { SectionGap() }
        item {
            SettingsCard {
                NavRow(
                    Icons.Rounded.RestartAlt,
                    stringResource(R.string.statusbar_reset),
                    onClick = { save { StatusBarPreferences(enabled = it.enabled, hideSystemIcons = it.hideSystemIcons) } },
                    tileColor = SettingsStyle.Tile.Red,
                    showChevron = false,
                )
            }
        }
    }
}

/** Order of the per-icon cards: the three right-hand icons first, then the small indicators. */
private val ELEMENT_ORDER = listOf(
    "signal" to "Sinyal",
    "wifi" to "Wi-Fi",
    "battery" to "Baterai",
    "location" to "Lokasi",
    "bluetooth" to "Bluetooth",
    "alarm" to "Alarm",
    "headphones" to "Headphone",
    "vpn" to "VPN",
    "bell" to "Lonceng senyap / Jangan Ganggu",
    "label" to "Jenis jaringan (5G, 4G)",
    "plane" to "Mode pesawat",
    "rotation" to "Kunci rotasi",
    "service" to "Service status (kamera, mikrofon, telepon, rekam, navigasi)",
)

private fun savePrefs(change: (StatusBarPreferences) -> StatusBarPreferences) = StatusBarStore.update(change)

/** On/off of one element; null when the element has no switch (airplane mode follows the system). */
private fun shownOf(key: String, p: StatusBarPreferences): Boolean? = when (key) {
    "bell" -> p.showSilent
    "label" -> p.showNetworkLabel
    "bluetooth" -> p.showBluetooth
    "vpn" -> p.showVpn
    "alarm" -> p.showAlarm
    "location" -> p.showLocation
    "headphones" -> p.showHeadphones
    "rotation" -> p.showRotationLock
    "service" -> p.showService
    "signal" -> p.showSignal
    "wifi" -> p.showWifi
    "battery" -> p.showBattery
    else -> null
}

private fun withShown(key: String, p: StatusBarPreferences, v: Boolean): StatusBarPreferences = when (key) {
    "bell" -> p.copy(showSilent = v)
    "label" -> p.copy(showNetworkLabel = v)
    "bluetooth" -> p.copy(showBluetooth = v)
    "vpn" -> p.copy(showVpn = v)
    "alarm" -> p.copy(showAlarm = v)
    "location" -> p.copy(showLocation = v)
    "headphones" -> p.copy(showHeadphones = v)
    "rotation" -> p.copy(showRotationLock = v)
    "service" -> p.copy(showService = v)
    "signal" -> p.copy(showSignal = v)
    "wifi" -> p.copy(showWifi = v)
    "battery" -> p.copy(showBattery = v)
    else -> p
}

@Composable
private fun CardGap() { Spacer(Modifier.height(14.dp)) }

/** Header row of a collapsible block: title, optional trailing control (a switch), and an arrow that turns when open. */
@Composable
private fun ExpandHeader(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    big: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, tween(280), label = "sbArrow")
    Row(
        Modifier.fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onToggle() }
            .padding(horizontal = SettingsStyle.RowPadding, vertical = if (big) 16.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title, color = Color.Black,
            fontSize = if (big) 19.sp else 16.sp,
            fontWeight = if (big) FontWeight.Bold else FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) { trailing(); Spacer(Modifier.width(10.dp)) }
        Icon(
            Icons.Rounded.KeyboardArrowDown, contentDescription = null,
            tint = Color.Black,
            modifier = Modifier.size(if (big) 28.dp else 24.dp).rotate(rotation),
        )
    }
}

@Composable
private fun ExpandBody(visible: Boolean, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(300)) + fadeIn(tween(300)),
        exit = shrinkVertically(tween(240)) + fadeOut(tween(160)),
    ) { Column(Modifier.fillMaxWidth(), content = content) }
}

/** A card that is closed by default (same arrow behaviour as the "Traktir kopi" card in Settings). */
@Composable
private fun ExpandCard(title: String, trailing: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    SettingsCard {
        ExpandHeader(title, open, { open = !open }, big = true, trailing = trailing)
        ExpandBody(open, content)
    }
}

/** A smaller collapsible block inside a card (for example "Mode normal" / "Mode iOS Duo"). */
@Composable
private fun SubExpand(title: String, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    ExpandHeader(title, open, { open = !open }, big = false)
    ExpandBody(open, content)
}

/** One slider that keeps the dragged value locally and saves it (snapped) when released. */
@Composable
private fun PrefSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    format: (Float) -> String,
    snap: (Float) -> Float,
    onSave: (Float) -> Unit,
) {
    var v by remember(value) { mutableFloatStateOf(value) }
    SliderRow(
        title = title,
        value = v,
        valueText = format(v),
        onValueChange = { v = it },
        onValueChangeFinished = { v = snap(v); onSave(v) },
        valueRange = range,
    )
}

/** Size, sideways and vertical position of ONE icon in ONE mode. Nothing here touches any other icon or mode. */
@Composable
private fun ElementSliders(key: String, duo: Boolean, prefs: StatusBarPreferences, onPreview: (Boolean) -> Unit) {
    PrefSlider(
        "Ukuran", prefs.elementScale(key, duo), StatusBarPreferences.ELEMENT_SCALE_RANGE,
        { "${(it * 100).roundToInt()}%" }, { (it * 20).roundToInt() / 20f },
    ) { v -> onPreview(duo); savePrefs { it.withElementScale(key, duo, v) } }
    PrefSlider(
        "Geser samping", prefs.elementOffsetX(key, duo), StatusBarPreferences.ELEMENT_OFFSET_X_RANGE,
        { "${it.roundToInt()} dp" }, { it.roundToInt().toFloat() },
    ) { v -> onPreview(duo); savePrefs { it.withElementOffsetX(key, duo, v) } }
    PrefSlider(
        "Geser vertikal", prefs.elementOffsetY(key, duo), StatusBarPreferences.ELEMENT_OFFSET_Y_RANGE,
        { "${it.roundToInt()} dp" }, { it.roundToInt().toFloat() },
    ) { v -> onPreview(duo); savePrefs { it.withElementOffsetY(key, duo, v) } }
}

/** The card of one icon: switch on the header, then (hidden) design choice and the two settings sets. */
@Composable
private fun ElementCard(key: String, title: String, prefs: StatusBarPreferences, onPreview: (Boolean) -> Unit) {
    val shown = shownOf(key, prefs)
    ExpandCard(
        title,
        trailing = if (shown != null) ({ IosSwitch(shown, { v -> savePrefs { withShown(key, it, v) } }) }) else null,
    ) {
        when (key) {
            "signal" -> StyleChoiceRow(IconKind.Signal, stringResource(R.string.statusbar_signal_style), prefs.signalStyle) { v -> savePrefs { it.copy(signalStyle = v) } }
            "location" -> StyleChoiceRow(IconKind.Location, stringResource(R.string.statusbar_location_style), prefs.locationStyle) { v -> savePrefs { it.copy(locationStyle = v) } }
            "alarm" -> StyleChoiceRow(IconKind.Alarm, stringResource(R.string.statusbar_alarm_style), prefs.alarmStyle) { v -> savePrefs { it.copy(alarmStyle = v) } }
            "headphones" -> StyleChoiceRow(IconKind.Headphones, stringResource(R.string.statusbar_headphone_style), prefs.headphoneStyle) { v -> savePrefs { it.copy(headphoneStyle = v) } }
            "bell" -> StyleChoiceRow(IconKind.Moon, stringResource(R.string.statusbar_moon_style), prefs.moonStyle) { v -> savePrefs { it.copy(moonStyle = v) } }
            "plane" -> StyleChoiceRow(IconKind.Airplane, stringResource(R.string.statusbar_airplane_design), prefs.airplaneStyle) { v -> savePrefs { it.copy(airplaneStyle = v) } }
            "wifi" -> StyleChoiceRow(IconKind.Wifi, stringResource(R.string.statusbar_wifi_style), prefs.wifiStyle) { v -> savePrefs { it.copy(wifiStyle = v) } }
            "battery" -> StyleChoiceRow(IconKind.Battery, stringResource(R.string.statusbar_battery_style), prefs.batteryStyle) { v -> savePrefs { it.copy(batteryStyle = v) } }
        }
        SubExpand("Mode normal") { ElementSliders(key, false, prefs, onPreview) }
        SubExpand("Mode iOS Duo") { ElementSliders(key, true, prefs, onPreview) }
    }
}

/** Weight picker of one clock set (regular / medium / semibold / bold). */
@Composable
private fun ClockWeightRow(weight: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = SettingsStyle.RowPadding, vertical = 12.dp)) {
        RowTitle(stringResource(R.string.statusbar_clock_weight))
        Box(Modifier.height(8.dp))
        SegmentedControl(
            options = listOf(
                stringResource(R.string.statusbar_weight_regular),
                stringResource(R.string.statusbar_weight_medium),
                stringResource(R.string.statusbar_weight_semibold),
                stringResource(R.string.statusbar_weight_bold),
            ),
            selectedIndex = StatusBarPreferences.CLOCK_WEIGHTS.indexOf(weight).coerceAtLeast(0),
            onSelect = { index -> onSelect(StatusBarPreferences.CLOCK_WEIGHTS[index]) },
        )
    }
}

/** Size, side margin and vertical position of ONE layout set. Each set (clock / normal / duo) gets its own instance. */
@Composable
private fun LayoutSliders(
    scale: Float,
    padding: Float,
    offset: Float,
    onLive: (Float, Float, Float) -> Unit,
    onSave: (Float, Float, Float) -> Unit,
    paddingTitle: String? = null,
) {
    var sc by remember(scale) { mutableFloatStateOf(scale) }
    var pd by remember(padding) { mutableFloatStateOf(padding) }
    var of by remember(offset) { mutableFloatStateOf(offset) }
    fun commit() {
        sc = (sc * 20).roundToInt() / 20f
        pd = pd.roundToInt().toFloat()
        of = of.roundToInt().toFloat()
        onSave(sc, pd, of)
    }
    SliderRow(
        title = stringResource(R.string.statusbar_size),
        value = sc,
        valueText = "${(sc * 100).roundToInt()}%",
        onValueChange = { sc = it; onLive(sc, pd, of) },
        onValueChangeFinished = { commit() },
        valueRange = StatusBarPreferences.SCALE_RANGE,
    )
    SliderRow(
        title = paddingTitle ?: stringResource(R.string.statusbar_side_padding),
        value = pd,
        valueText = "${pd.roundToInt()} dp",
        onValueChange = { pd = it; onLive(sc, pd, of) },
        onValueChangeFinished = { commit() },
        valueRange = StatusBarPreferences.SIDE_PADDING_RANGE,
    )
    SliderRow(
        title = stringResource(R.string.statusbar_vertical_offset),
        value = of,
        valueText = "${of.roundToInt()} dp",
        onValueChange = { of = it; onLive(sc, pd, of) },
        onValueChangeFinished = { commit() },
        valueRange = StatusBarPreferences.VERTICAL_OFFSET_RANGE,
    )
}

/** Light and dark sample of the bar with the current options applied, so changes are visible at once. */
@Composable
private fun StatusBarPreview(prefs: StatusBarPreferences) {
    Column(Modifier.fillMaxWidth().clip(iosCorner(16.dp))) {
        PreviewStrip(prefs, background = Color(0xFFE3DAD0), black = true)
        PreviewStrip(prefs, background = Color(0xFF0B0B0F), black = false)
    }
}

@Composable
private fun PreviewStrip(prefs: StatusBarPreferences, background: Color, black: Boolean) {
    Box(Modifier.fillMaxWidth().height(44.dp).background(background)) {
        AndroidView(
            modifier = Modifier.fillMaxWidth().height(44.dp),
            factory = { StatusBarView(it).also { view -> view.state = PreviewState } },
            update = { view ->
                view.applyPrefs(prefs)
                view.setBlackIcons(black, animate = false)
            },
        )
    }
}

private enum class IconKind { Signal, Wifi, Battery, Airplane, Location, Alarm, Headphones, Moon }

/** Icon designs directly under an element's switch: "Bawaan" keeps the original glyph, "iOS" is the reference design. */
@Composable
private fun StyleChoiceRow(kind: IconKind, title: String, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = SettingsStyle.RowPadding, vertical = 10.dp)) {
        Text(title, color = Color(0xFF111111).copy(alpha = 0.6f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Box(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState(), flingBehavior = rememberIosFling()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            (0..(when (kind) { IconKind.Battery -> 5; IconKind.Location, IconKind.Airplane, IconKind.Wifi -> 2; else -> 1 })).map { "Hiosly ${it + 1}" to it }.forEach { (label, style) ->
                val on = selected == style
                Column(
                    Modifier.width(96.dp)
                        .clip(iosCorner(14.dp))
                        .background(Color.Black.copy(alpha = 0.28f))
                        .border(BorderStroke(if (on) 2.dp else 1.dp, if (on) Color(0xFF30D158) else Color.White.copy(alpha = 0.16f)), RoundedCornerShape(14.dp))
                        .clickable { onSelect(style) }
                        .padding(bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AndroidView(
                        modifier = Modifier.width(96.dp).height(34.dp),
                        factory = { StatusBarView(it) },
                        update = { view ->
                            val pad = when (kind) { IconKind.Battery -> 34f; else -> 38f }
                            view.state = PreviewState.copy(time = "", silent = false, charging = kind == IconKind.Battery && style in 2..4, bluetooth = false, alarm = kind == IconKind.Alarm, headphones = kind == IconKind.Headphones, vpn = false, airplane = kind == IconKind.Airplane, location = kind == IconKind.Location, doNotDisturb = kind == IconKind.Moon, wifiConnected = true)
                            view.applyPrefs(
                                StatusBarPreferences(
                                    showSilent = false, showNetworkLabel = false, showBluetooth = false, showAlarm = kind == IconKind.Alarm, showHeadphones = kind == IconKind.Headphones, showVpn = false, showLocation = kind == IconKind.Location,
                                    showSignal = kind == IconKind.Signal, showWifi = kind == IconKind.Wifi, showBattery = kind == IconKind.Battery,
                                    signalStyle = if (kind == IconKind.Signal) style else 0,
                                    airplaneStyle = if (kind == IconKind.Airplane) style else 0,
                                    locationStyle = if (kind == IconKind.Location) style else 0,
                                    alarmStyle = if (kind == IconKind.Alarm) style else 0,
                                    headphoneStyle = if (kind == IconKind.Headphones) style else 0,
                                    moonStyle = if (kind == IconKind.Moon) style else 0,
                                    wifiStyle = if (kind == IconKind.Wifi) style else 0,
                                    batteryStyle = if (kind == IconKind.Battery) style else 0,
                                    sidePadding = pad,
                                ),
                            )
                            view.setBlackIcons(false, animate = false)
                        },
                    )
                    Text(label, color = Color(0xFF111111).copy(alpha = if (on) 1f else 0.6f), fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
    }
}
