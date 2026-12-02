package com.hoisly.launcher.ui.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.lockscreen.*
import kotlin.math.roundToInt

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  LOCK SCREEN SETTINGS — entry point
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
fun LockScreenSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    LockScreenPreferences.init(context)
    val prefs by LockScreenPreferences.state.collectAsState()
    val status by LockScreenPreferences.lastLaunch.collectAsState()

    // Local draft state for sliders (smooth drag)
    var brightness by remember { mutableFloatStateOf(prefs.clockBrightness) }
    var clockOffset by remember { mutableFloatStateOf(prefs.clockOffsetY) }
    LaunchedEffect(prefs.clockBrightness) { brightness = prefs.clockBrightness }
    LaunchedEffect(prefs.clockOffsetY) { clockOffset = prefs.clockOffsetY }

    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            LockScreenPreferences.update(context) { it.copy(wallpaperUri = uri.toString()) }
        }
    }

    // Sub-page navigation
    var subPage by remember { mutableStateOf<LockSubPage?>(null) }

    when (subPage) {
        LockSubPage.CLOCK_FONT   -> ClockFontPage(prefs, context) { subPage = null }
        LockSubPage.CLOCK_RENDER -> ClockRenderPage(prefs, context) { subPage = null }
        LockSubPage.CLOCK_COLOR  -> ClockColorPage(prefs, context) { subPage = null }
        LockSubPage.WIDGETS      -> WidgetManagePage(prefs, context) { subPage = null }
        LockSubPage.FINGERPRINT  -> FingerprintStylePage(prefs, context) { subPage = null }
        null -> {
            SettingsPage(title = "Lock Screen", onBack = onBack) {

                // ── MASTER SWITCH ─────────────────────────────────────────────
                item {
                    SettingsCard {
                        SwitchRow(
                            title = "Aktifkan Lock Screen Hoisly",
                            description = "Tampil otomatis saat layar menyala. PIN, pola, dan sidik jari tetap Android.",
                            checked = prefs.enabled,
                            onCheckedChange = { v -> LockScreenPreferences.update(context) { it.copy(enabled = v) } },
                        )
                    }
                    SectionFooter("Geser ke atas atau ketuk cincin sidik jari untuk membuka kunci.")
                }

                // ── SECTION: JAM ─────────────────────────────────────────────
                item { SectionHeader("Jam") }
                item {
                    SettingsCard {
                        // Font model
                        NavRow(
                            icon = Icons.Rounded.FontDownload,
                            title = "Gaya Font Jam",
                            subtitle = ClockFontModel.from(prefs.clockFontModel).label +
                                " · " + ClockFontModel.from(prefs.clockFontModel).category,
                            onClick = { subPage = LockSubPage.CLOCK_FONT },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                        // Render style
                        NavRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Gaya Efek Jam",
                            subtitle = ClockRenderStyle.from(prefs.clockRenderStyle).label +
                                " — " + ClockRenderStyle.from(prefs.clockRenderStyle).hint,
                            onClick = { subPage = LockSubPage.CLOCK_RENDER },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                        // Color preset
                        NavRow(
                            icon = Icons.Rounded.Palette,
                            title = "Warna Jam",
                            subtitle = ClockColorPreset.from(prefs.clockColorPreset).label,
                            onClick = { subPage = LockSubPage.CLOCK_COLOR },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                        // Brightness slider
                        SliderRow(
                            title = "Kecerahan / Opasitas Jam",
                            value = brightness,
                            valueText = if (brightness < 0.05f) "Transparan" else "${(brightness * 100).roundToInt()}%",
                            onValueChange = { brightness = it },
                            onValueChangeFinished = { LockScreenPreferences.update(context) { it.copy(clockBrightness = brightness) } },
                            valueRange = MIN_CLOCK_BRIGHTNESS..MAX_CLOCK_BRIGHTNESS,
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                        // Offset Y slider
                        SliderRow(
                            title = "Posisi Vertikal Jam",
                            value = clockOffset,
                            valueText = if (clockOffset < 1f) "Paling atas" else "Turun ${clockOffset.roundToInt()} dp",
                            onValueChange = { clockOffset = it },
                            onValueChangeFinished = { LockScreenPreferences.update(context) { it.copy(clockOffsetY = clockOffset) } },
                            valueRange = MIN_CLOCK_OFFSET_Y..MAX_CLOCK_OFFSET_Y,
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                        // Format 12/24
                        val use24 = prefs.use24Hour
                        NavRow(
                            icon = Icons.Rounded.Schedule,
                            title = "Format Waktu",
                            subtitle = when (use24) { true -> "24 jam"; false -> "12 jam (AM/PM)"; null -> "Ikuti sistem" },
                            onClick = {
                                val next = when (use24) { null -> false; false -> true; true -> null }
                                LockScreenPreferences.update(context) { it.copy(use24Hour = next) }
                            },
                        )
                    }
                    SectionFooter("Ketuk Format Waktu untuk berganti antar 12 jam, 24 jam, atau ikuti sistem. Naikkan posisi vertikal jika Dynamic Island menutupi jam.")
                }

                // ── SECTION: FINGERPRINT ─────────────────────────────────────
                item { SectionHeader("Sidik Jari") }
                item {
                    SettingsCard {
                        NavRow(
                            icon = Icons.Rounded.Fingerprint,
                            title = "Gaya & Warna Sidik Jari",
                            subtitle = "${prefs.fingerprintIcon} · ${String.format("#%06X", 0xFFFFFF and prefs.fingerprintColor)}",
                            onClick = { subPage = LockSubPage.FINGERPRINT },
                        )
                    }
                    SectionFooter("Warna awal putih polos. Pengaturan ini hanya mengubah tampilan indikator; autentikasi tetap memakai sistem keamanan Android.")
                }

                // ── SECTION: WIDGET ───────────────────────────────────────────
                item { SectionHeader("Widget Lock Screen") }
                item {
                    SettingsCard {
                        SwitchRow(
                            title = "Tampilkan Widget",
                            description = "Baterai, alarm, cuaca, dan widget pilihan lainnya.",
                            checked = prefs.showWidgetSlots,
                            onCheckedChange = { v -> LockScreenPreferences.update(context) { it.copy(showWidgetSlots = v) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                        NavRow(
                            icon = Icons.Rounded.Widgets,
                            title = "Kelola Widget",
                            subtitle = "${prefs.resolvedWidgetSlots().count { it.enabled }} aktif · drag & resize bebas",
                            onClick = { subPage = LockSubPage.WIDGETS },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                        SwitchRow(
                            title = "Edit Mode di Lock Screen",
                            description = "Aktifkan untuk drag & resize widget langsung di lock screen.",
                            checked = prefs.widgetEditMode,
                            onCheckedChange = { v -> LockScreenPreferences.update(context) { it.copy(widgetEditMode = v) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                        SwitchRow(
                            title = "Tampilkan Musik",
                            description = "Card musik muncul jika ada audio yang diputar.",
                            checked = prefs.showMusic,
                            onCheckedChange = { v -> LockScreenPreferences.update(context) { it.copy(showMusic = v) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                        SwitchRow(
                            title = "Tampilkan Notifikasi",
                            description = "Tumpukan notifikasi di bawah widget.",
                            checked = prefs.showNotifications,
                            onCheckedChange = { v -> LockScreenPreferences.update(context) { it.copy(showNotifications = v) } },
                        )
                    }
                }

                // ── SECTION: PRESET & TEKS ────────────────────────────────────
                item { SectionHeader("Preset & Teks") }
                item {
                    SettingsCard {
                        // Preset selector
                        Column(Modifier.padding(16.dp)) {
                            Text("Preset Tampilan", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium))
                            Spacer(Modifier.height(10.dp))
                            LockPreset.values().forEach { preset ->
                                val selected = prefs.preset == preset.id
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) Color(0x1A007AFF) else Color.Transparent)
                                        .clickable { LockScreenPreferences.update(context) { it.copy(preset = preset.id) } }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(selected, onClick = { LockScreenPreferences.update(context) { it.copy(preset = preset.id) } })
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(preset.label, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                                        Text(preset.hint, style = TextStyle(fontSize = 12.sp, color = Color.Gray))
                                    }
                                }
                            }
                        }
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                        TextFieldRow(
                            title = "Nama Owner",
                            value = prefs.ownerName,
                            placeholder = "Nama di lock screen",
                            maxLength = MAX_LOCK_TEXT,
                            onValueChange = { LockScreenPreferences.update(context) { p -> p.copy(ownerName = it) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                        TextFieldRow(
                            title = "Teks Banner",
                            value = prefs.bannerText,
                            placeholder = "Teks atas preset (maks $MAX_LOCK_TEXT karakter)",
                            maxLength = MAX_LOCK_TEXT,
                            onValueChange = { LockScreenPreferences.update(context) { p -> p.copy(bannerText = it) } },
                        )
                    }
                }

                // ── SECTION: WALLPAPER & PRATINJAU ───────────────────────────
                item { SectionHeader("Wallpaper & Pratinjau") }
                item {
                    SettingsCard {
                        NavRow(Icons.Rounded.Image, "Ganti Wallpaper Lock Screen",
                            onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) })
                        if (prefs.wallpaperUri.isNotBlank()) {
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                            NavRow(Icons.Rounded.Wallpaper, "Pakai Wallpaper Sistem",
                                onClick = { LockScreenPreferences.update(context) { it.copy(wallpaperUri = "") } })
                        }
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                        NavRow(Icons.Rounded.Lock, "Pratinjau Lock Screen",
                            onClick = { launchLockScreenPreview(context, edit = false) })
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                        NavRow(Icons.Rounded.Refresh, "Atur Ulang Semua Tampilan",
                            onClick = { LockScreenPreferences.reset(context) })
                    }
                    SectionFooter("Status terakhir: $status")
                }
            }
        }
    }
}

private enum class LockSubPage { CLOCK_FONT, CLOCK_RENDER, CLOCK_COLOR, WIDGETS, FINGERPRINT }

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  SUB-PAGE: CLOCK FONT MODEL
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
private fun ClockFontPage(prefs: LockScreenPreferences, context: Context, onBack: () -> Unit) {
    // Group by category
    val grouped = ClockFontModel.values().groupBy { it.category }
    SettingsPage(title = "Gaya Font Jam", onBack = onBack) {
        grouped.forEach { (category, models) ->
            item { SectionHeader(category) }
            item {
                SettingsCard {
                    models.forEach { model ->
                        val selected = prefs.clockFontModel == model.id
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { LockScreenPreferences.update(context) { it.copy(clockFontModel = model.id) } }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected, onClick = {
                                LockScreenPreferences.update(context) { it.copy(clockFontModel = model.id) }
                            })
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(model.label, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium))
                            }
                            if (model.fontRes == null) {
                                Text(
                                    "Butuh font",
                                    style = TextStyle(fontSize = 11.sp, color = Color(0xFFFF9500)),
                                )
                            }
                        }
                        if (models.last() != model) HorizontalDivider(Modifier.padding(start = 56.dp), thickness = 0.5.dp)
                    }
                }
            }
        }
        item {
            SectionFooter(
                "Font bertanda \"Butuh font\" memerlukan file .ttf/.otf yang ditempatkan di " +
                    "app/src/main/res/font/ sesuai instruksi komentar di LockClockStyle.kt. " +
                    "Font bebas OFL bisa diunduh dari Google Fonts."
            )
        }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  SUB-PAGE: CLOCK RENDER STYLE
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
private fun ClockRenderPage(prefs: LockScreenPreferences, context: Context, onBack: () -> Unit) {
    SettingsPage(title = "Gaya Efek Jam", onBack = onBack) {
        item {
            SettingsCard {
                ClockRenderStyle.values().forEach { style ->
                    val selected = prefs.clockRenderStyle == style.id
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { LockScreenPreferences.update(context) { it.copy(clockRenderStyle = style.id) } }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected, onClick = {
                            LockScreenPreferences.update(context) { it.copy(clockRenderStyle = style.id) }
                        })
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(style.label, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium))
                            Text(style.hint, style = TextStyle(fontSize = 12.sp, color = Color.Gray))
                        }
                    }
                    if (ClockRenderStyle.values().last() != style) HorizontalDivider(Modifier.padding(start = 56.dp), thickness = 0.5.dp)
                }
            }
        }
        item { SectionFooter("Gaya efek dikombinasikan dengan warna dan font. Neon paling cocok dengan background gelap.") }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  SUB-PAGE: CLOCK COLOR
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
private fun ClockColorPage(prefs: LockScreenPreferences, context: Context, onBack: () -> Unit) {
    SettingsPage(title = "Warna Jam", onBack = onBack) {
        item { SectionHeader("Preset Warna") }
        item {
            SettingsCard {
                // Grid 3 kolom warna
                val presets = ClockColorPreset.values().filter { it != ClockColorPreset.CUSTOM }
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { cp ->
                                val selected = prefs.clockColorPreset == cp.id
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) Color(0x1A007AFF) else Color.Transparent)
                                        .clickable { LockScreenPreferences.update(context) { it.copy(clockColorPreset = cp.id) } }
                                        .padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    // Color swatch
                                    Box(
                                        Modifier.size(42.dp).clip(CircleShape)
                                            .background(cp.primary)
                                            .then(if (selected) Modifier.border(2.5.dp, Color(0xFF007AFF), CircleShape) else Modifier),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(cp.label, style = TextStyle(fontSize = 10.sp), maxLines = 1)
                                }
                            }
                            // Pad row jika < 3
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        item { SectionHeader("Warna Custom") }
        item {
            SettingsCard {
                // Custom color — pakai hex input sederhana (bisa upgrade ke color picker)
                val customSelected = prefs.clockColorPreset == ClockColorPreset.CUSTOM.id
                Row(
                    Modifier.fillMaxWidth()
                        .clickable { LockScreenPreferences.update(context) { it.copy(clockColorPreset = ClockColorPreset.CUSTOM.id) } }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(customSelected, onClick = {
                        LockScreenPreferences.update(context) { it.copy(clockColorPreset = ClockColorPreset.CUSTOM.id) }
                    })
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Warna Custom", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium))
                        Text("Pilih warna primer dan sekunder bebas", style = TextStyle(fontSize = 12.sp, color = Color.Gray))
                    }
                }
                if (customSelected) {
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                    HexColorRow(
                        label = "Warna Primer",
                        colorInt = prefs.clockCustomColorPrimary,
                        onChange = { LockScreenPreferences.update(context) { p -> p.copy(clockCustomColorPrimary = it) } },
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                    HexColorRow(
                        label = "Warna Sekunder (gradient)",
                        colorInt = prefs.clockCustomColorSecondary,
                        onChange = { LockScreenPreferences.update(context) { p -> p.copy(clockCustomColorSecondary = it) } },
                    )
                }
            }
            SectionFooter("Warna sekunder dipakai untuk Gradient dan Bevel 3D.")
        }
    }
}

@Composable
private fun HexColorRow(label: String, colorInt: Int, onChange: (Int) -> Unit) {
    var hex by remember(colorInt) { mutableStateOf(String.format("#%06X", 0xFFFFFF and colorInt)) }
    var error by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Swatch
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(8.dp))
                .background(Color(colorInt)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = TextStyle(fontSize = 13.sp, color = Color.Gray))
            OutlinedTextField(
                value = hex,
                onValueChange = { v ->
                    hex = v
                    // Parse #RRGGBB
                    val cleaned = v.trimStart('#')
                    if (cleaned.length == 6) {
                        runCatching { onChange(0xFF000000.toInt() or cleaned.toInt(16)) }
                            .onSuccess { error = false }
                            .onFailure { error = true }
                    } else error = true
                },
                singleLine = true,
                isError = error,
                label = { Text("#RRGGBB") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  SUB-PAGE: FINGERPRINT APPEARANCE
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
private fun FingerprintStylePage(prefs: LockScreenPreferences, context: Context, onBack: () -> Unit) {
    val choices = listOf(
        "fingerprint" to Icons.Rounded.Fingerprint,
        "lock" to Icons.Rounded.Lock,
        "touch" to Icons.Rounded.TouchApp,
        "shield" to Icons.Rounded.Shield,
        "radio" to Icons.Rounded.RadioButtonUnchecked,
        "blur" to Icons.Rounded.BlurOn,
        "lens" to Icons.Rounded.Lens,
        "waves" to Icons.Rounded.Waves,
    )
    val colors = listOf(
        0xFFFFFFFF.toInt(), 0xFFBDBDBD.toInt(), 0xFF000000.toInt(),
        0xFF64B5F6.toInt(), 0xFF4DD0E1.toInt(), 0xFF81C784.toInt(),
        0xFFFFD54F.toInt(), 0xFFFF8A65.toInt(), 0xFFF06292.toInt(),
        0xFFBA68C8.toInt(), 0xFF9575CD.toInt(), 0xFF90A4AE.toInt(),
    )
    SettingsPage(title = "Sidik Jari", onBack = onBack) {
        item { SectionHeader("Bentuk Ikon") }
        item {
            SettingsCard {
                choices.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (id, icon) ->
                            val selected = prefs.fingerprintIcon == id
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) Color(0x1A007AFF) else Color.Transparent)
                                    .clickable { LockScreenPreferences.update(context) { it.copy(fingerprintIcon = id) } }
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(icon, contentDescription = id, tint = Color(prefs.fingerprintColor), modifier = Modifier.size(28.dp))
                                Text(id.replaceFirstChar { it.uppercase() }, style = TextStyle(fontSize = 11.sp))
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        item { SectionHeader("Warna Ikon & Lingkaran") }
        item {
            SettingsCard {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    colors.chunked(6).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { color ->
                                val selected = prefs.fingerprintColor == color
                                Box(
                                    Modifier.weight(1f).size(36.dp).clip(CircleShape)
                                        .background(Color(color)).border(if (selected) 3.dp else 1.dp, if (selected) Color(0xFF007AFF) else Color.Gray.copy(alpha = 0.5f), CircleShape)
                                        .clickable { LockScreenPreferences.update(context) { it.copy(fingerprintColor = color) } }
                                )
                            }
                            repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                HexColorRow("Warna custom sidik jari", prefs.fingerprintColor) { color ->
                    LockScreenPreferences.update(context) { it.copy(fingerprintColor = color) }
                }
                TextButton(onClick = { LockScreenPreferences.update(context) { it.copy(fingerprintColor = Color.White.toArgb(), fingerprintIcon = "fingerprint") } }, modifier = Modifier.padding(start = 8.dp)) {
                    Text("Reset ke putih polos")
                }
            }
        }
        item { SectionFooter("Warna ikon dan lingkaran mengikuti satu warna pilihan. Default: putih polos. Ini hanya tampilan tombol; verifikasi sidik jari asli tetap dikelola Android.") }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  SUB-PAGE: WIDGET MANAGE
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
private fun WidgetManagePage(prefs: LockScreenPreferences, context: Context, onBack: () -> Unit) {
    var slots by remember(prefs.widgetSlots) {
        mutableStateOf(prefs.resolvedWidgetSlots())
    }

    fun save(newSlots: List<LockWidgetSlot>) {
        slots = newSlots
        LockScreenPreferences.update(context) { it.copy(widgetSlots = newSlots.serialize()) }
    }

    // Tambah widget dialog
    var showAddDialog by remember { mutableStateOf(false) }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Tambah Widget") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(LockWidgetKind.values()) { kind ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val newSlot = LockWidgetSlot(
                                        kind = kind,
                                        xFraction = 0.04f,
                                        yFraction = 0.60f + slots.size * 0.08f,
                                        widthFraction = 0.44f,
                                        heightFraction = 0.075f,
                                    )
                                    save(slots + newSlot)
                                    showAddDialog = false
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(kind.icon, null, modifier = Modifier.size(20.dp))
                            Text(kind.label)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Batal") }
            },
        )
    }

    SettingsPage(title = "Kelola Widget", onBack = onBack) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${slots.count { it.enabled }} dari ${slots.size} widget aktif",
                    style = TextStyle(fontSize = 13.sp, color = Color.Gray))
                TextButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tambah")
                }
            }
        }

        item {
            SectionFooter(
                "Posisi dan ukuran widget bisa diatur langsung di lock screen jika Edit Mode " +
                    "diaktifkan. Aktifkan dulu dari halaman utama Lock Screen Settings."
            )
        }

        items(slots.size) { idx ->
            val slot = slots[idx]
            SettingsCard(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(slot.kind.icon, null, modifier = Modifier.size(22.dp), tint = Color.Gray)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(slot.kind.label, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium))
                        Text(
                            "X: ${(slot.xFraction * 100).roundToInt()}% " +
                            "Y: ${(slot.yFraction * 100).roundToInt()}% " +
                            "W: ${(slot.widthFraction * 100).roundToInt()}% " +
                            "H: ${(slot.heightFraction * 100).roundToInt()}%",
                            style = TextStyle(fontSize = 11.sp, color = Color.Gray),
                        )
                    }
                    Switch(
                        checked = slot.enabled,
                        onCheckedChange = { v ->
                            save(slots.toMutableList().also { it[idx] = slot.copy(enabled = v) })
                        },
                    )
                    Spacer(Modifier.width(4.dp))
                    // Hapus
                    IconButton(
                        onClick = { save(slots.toMutableList().also { it.removeAt(idx) }) },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(Icons.Rounded.Delete, null, modifier = Modifier.size(18.dp), tint = Color(0xFFFF3B30))
                    }
                }

                // Reset posisi ke default untuk slot ini
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = {
                            // Reset ukuran ke 45% x 7.5%
                            save(slots.toMutableList().also {
                                it[idx] = slot.copy(widthFraction = 0.44f, heightFraction = 0.075f)
                            })
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Reset Ukuran", style = TextStyle(fontSize = 11.sp)) }
                    TextButton(
                        onClick = {
                            save(slots.toMutableList().also {
                                it[idx] = slot.copy(xFraction = 0.04f, yFraction = 0.60f + idx * 0.08f)
                            })
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Reset Posisi", style = TextStyle(fontSize = 11.sp)) }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        item {
            Spacer(Modifier.height(8.dp))
            SettingsCard {
                NavRow(
                    icon = Icons.Rounded.RestartAlt,
                    title = "Reset ke Widget Default",
                    subtitle = "Kembali ke set widget bawaan (Baterai, Alarm, Tanggal, Cuaca)",
                    onClick = {
                        save(DEFAULT_LOCK_WIDGETS)
                    },
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  Helpers (some already exist in the settings DSL, repeated here for self-containment)
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
private fun NavRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, modifier = Modifier.size(20.dp), tint = Color(0xFF007AFF))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = TextStyle(fontSize = 15.sp))
            if (subtitle != null) Text(subtitle, style = TextStyle(fontSize = 12.sp, color = Color.Gray))
        }
        Icon(Icons.Rounded.ChevronRight, null, modifier = Modifier.size(16.dp), tint = Color.Gray)
    }
}

@Composable
private fun TextFieldRow(
    title: String,
    value: String,
    placeholder: String,
    maxLength: Int,
    onValueChange: (String) -> Unit,
) {
    var draft by remember(value) { mutableStateOf(value) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(title, style = TextStyle(fontSize = 13.sp, color = Color.Gray))
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = draft,
            onValueChange = { if (it.length <= maxLength) { draft = it; onValueChange(it) } },
            singleLine = true,
            placeholder = { Text(placeholder, style = TextStyle(fontSize = 14.sp)) },
            supportingText = { Text("${draft.length}/$maxLength") },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun launchLockScreenPreview(context: Context, edit: Boolean) {
    context.startActivity(
        Intent(context, com.hoisly.launcher.lockscreen.LockScreenActivity::class.java)
            .putExtra(com.hoisly.launcher.lockscreen.LockScreenActivity.EXTRA_EDIT, edit)
            .putExtra(com.hoisly.launcher.lockscreen.LockScreenActivity.EXTRA_PREVIEW, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS),
    )
}
