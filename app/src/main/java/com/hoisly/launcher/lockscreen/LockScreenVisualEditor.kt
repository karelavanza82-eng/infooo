package com.hoisly.launcher.lockscreen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.drawBehind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import android.view.WindowManager
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class StudioPage { HOME, CLOCK, DATE, WALLPAPER, SHORTCUTS, WIDGETS, NOTIFICATIONS }

@Composable
internal fun LockScreenVisualEditor(
    prefs: LockScreenPreferences,
    onWallpaper: () -> Unit,
    onDismiss: () -> Unit,
    onToggleTorch: () -> Unit,
    onCamera: () -> Unit,
    /** Open straight on the widget picker (used by the settings search). */
    startOnWidgets: Boolean = false,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.toFloat()
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.toFloat()
    val density = LocalDensity.current.density
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window
        if (window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.setDimAmount(0.06f)
            window.attributes = window.attributes.apply { blurBehindRadius = 48 }
        }
    }
    val wallpaper by rememberLockWallpaper(prefs.wallpaperUri)
    val layerVersion by LockSubjectLayer.version.collectAsState()
    val hasLayer = remember(layerVersion) { LockSubjectLayer.exists(context) }
    val layerScope = rememberCoroutineScope()
    val pickLayer = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) layerScope.launch { LockSubjectLayer.import(context, uri) }
    }
    var pickingShortcut by remember { mutableStateOf(0) }
    if (pickingShortcut != 0) {
        ShortcutAppPickerDialog(
            title = if (pickingShortcut == 1) "Pintasan kiri (bawaan: Spotify)" else "Pintasan kanan (bawaan: TikTok)",
            onPick = { pkg ->
                LockScreenPreferences.update(context) { if (pickingShortcut == 1) it.copy(shortcutApp1 = pkg) else it.copy(shortcutApp2 = pkg) }
            },
            onDismiss = { pickingShortcut = 0 },
        )
    }
    LockWallpaperInstaller.init(context)
    val installBusy by LockWallpaperInstaller.busy.collectAsState()
    val installMessage by LockWallpaperInstaller.message.collectAsState()
    val pickWallpaper = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) LockWallpaperInstaller.installAsync(context, uri)
    }
    // Never reset a user's saved clock choices when opening the editor.
    var page by remember { mutableStateOf(if (startOnWidgets) StudioPage.WIDGETS else StudioPage.CLOCK) }
    var shortcutTab by remember { mutableStateOf("Kontrol") }
    var datePattern by remember { mutableStateOf(prefs.datePattern) }
    var customDateOrder by remember { mutableStateOf(listOf("Hari", "Tanggal", "Bulan", "Tahun")) }
    var clockText by remember { mutableStateOf("09:41") }
    var offsetY by remember { mutableFloatStateOf(prefs.clockOffsetY) }
    var width by remember { mutableFloatStateOf(prefs.clockWidthFraction) }
    var height by remember { mutableFloatStateOf(prefs.clockHeightFraction) }
    var brightness by remember { mutableFloatStateOf(prefs.clockBrightness) }

    LaunchedEffect(prefs.is24Hour) {
        while (true) {
            clockText = SimpleDateFormat(if (prefs.is24Hour) "HH:mm" else "hh:mm", Locale.getDefault()).format(Date())
            delay(1_000)
        }
    }
    LaunchedEffect(prefs.clockOffsetY, prefs.clockWidthFraction, prefs.clockHeightFraction, prefs.clockBrightness) {
        offsetY = prefs.clockOffsetY
        width = prefs.clockWidthFraction
        height = prefs.clockHeightFraction
        brightness = prefs.clockBrightness
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .02f))) {
            // Full-screen lock-screen canvas: the wallpaper remains the dominant surface.
            if (wallpaper != null) {
                Image(wallpaper!!, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Box(Modifier.fillMaxSize().background(
                    Brush.linearGradient(listOf(Color(0xFF123B72), Color(0xFF397DB2), Color(0xFF172B50)))
                ))
            }
            Box(Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = .12f), Color.Transparent, Color.Black.copy(alpha = .18f)))
            ))

            Column(
                Modifier.fillMaxWidth().align(Alignment.TopCenter).statusBarsPadding().padding(horizontal = 22.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("‹", color = Color.White, fontSize = 27.sp, modifier = Modifier
                        .clip(CircleShape).background(Color.Black.copy(alpha = .24f))
                        .clickable { if (page == StudioPage.CLOCK) onDismiss() else page = StudioPage.CLOCK }
                        .padding(horizontal = 12.dp, vertical = 3.dp))
                    Spacer(Modifier.weight(1f))
                    Text(pageTitle(page), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("✓", color = Color(0xFF303438), fontSize = 19.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = .94f))
                            .clickable(onClick = onDismiss).padding(horizontal = 10.dp, vertical = 5.dp))
                }
                Spacer(Modifier.height(24.dp))
                Text(SimpleDateFormat(datePattern, Locale("id", "ID")).format(Date()),
                    color = Color.White.copy(alpha = .92f), fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(Color.Black.copy(alpha = .20f))
                        .border(1.dp, Color.White.copy(alpha = .55f), RoundedCornerShape(18.dp))
                        .clickable { page = StudioPage.DATE }.padding(horizontal = 24.dp, vertical = 7.dp))
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.fillMaxWidth().height((screenHeightDp * .40f).dp)
                        .then(if (page == StudioPage.CLOCK) Modifier.border(1.dp, Color.White.copy(alpha = .40f), RoundedCornerShape(18.dp)) else Modifier)
                        .clickable { page = StudioPage.CLOCK },
                    contentAlignment = Alignment.Center,
                ) {
                    // The preview is a scaled viewport of the real lock screen: its clock uses
                    // the same screen-height fraction as LockScreenRoot, scaled only by viewport size.
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.fillMaxWidth(width.coerceIn(.45f, 1f))
                            .height((screenHeightDp * .40f * height).coerceIn(70f, screenHeightDp * .30f).dp)
                            .offset(y = (offsetY * .40f).dp)
                            .pointerInput(width, height, offsetY) {
                                detectTransformGestures { centroid, pan, zoom, _ ->
                                    val w = (width * zoom).coerceIn(.45f, 1f)
                                    val draggingStretchHandle = centroid.y > size.height * .78f
                                    val h = if (draggingStretchHandle)
                                        (height + pan.y / size.height.toFloat() * .55f).coerceIn(.18f, .75f)
                                    else height
                                    val y = if (draggingStretchHandle) offsetY else
                                        (offsetY + pan.y / density / .40f).coerceIn(MIN_CLOCK_OFFSET_Y, MAX_CLOCK_OFFSET_Y)
                                    width = w; height = h; offsetY = y
                                    LockScreenPreferences.update(context) { it.copy(clockWidthFraction = w, clockHeightFraction = h, clockOffsetY = y) }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        GlassClock(
                            text = clockText,
                            brightness = brightness,
                            modifier = Modifier.fillMaxSize(),
                            fontRes = R.font.hoisly_lock_clock,
                            tint = lockClockTint(prefs.clockTint),
                        )
                        if (page == StudioPage.CLOCK) {
                            // External corner handle: drag diagonally to change clock width and height.
                            // This deliberately replaces the old percentage/slider-style affordance.
                            Box(
                                Modifier.align(Alignment.BottomEnd)
                                    .offset(x = 22.dp, y = 22.dp)
                                    .size(52.dp)
                                    .drawBehind {
                                        val stroke = 5.dp.toPx()
                                        val inset = 12.dp.toPx() + stroke / 2f
                                        val radius = 27.dp.toPx()
                                        drawArc(
                                            color = Color.White.copy(alpha = .96f),
                                            startAngle = 0f,
                                            sweepAngle = 90f,
                                            useCenter = false,
                                            topLeft = Offset(size.width - inset - 2f * radius, size.height - inset - 2f * radius),
                                            size = androidx.compose.ui.geometry.Size(2f * radius, 2f * radius),
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                                width = stroke,
                                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                            ),
                                        )
                                    }
                                    .pointerInput(width, height) {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            val w = (width + drag.x / (screenWidthDp * density).coerceAtLeast(1f)).coerceIn(.45f, 1f)
                                            val h = (height + drag.y / (screenHeightDp * .40f * density).coerceAtLeast(1f)).coerceIn(.18f, .75f)
                                            width = w
                                            height = h
                                            LockScreenPreferences.update(context) {
                                                it.copy(clockWidthFraction = w, clockHeightFraction = h)
                                            }
                                        }
                                    },
                            )
                            Text("TARIK GARIS UNTUK UBAH UKURAN", color = Color.White.copy(alpha = .72f),
                                fontSize = 8.sp, letterSpacing = .7.sp,
                                modifier = Modifier.align(Alignment.BottomCenter).offset(y = 22.dp))
                        }
                    }
                    }
                }
                Spacer(Modifier.height(10.dp))
                // The same widget slot as the real lock screen (bottom right): tap the logos to change the widget.
                Row(
                    Modifier.clip(RoundedCornerShape(24.dp))
                        .background(Color.Black.copy(alpha = .18f))
                        .border(1.dp, Color.White.copy(alpha = if (page == StudioPage.WIDGETS) .85f else .35f), RoundedCornerShape(24.dp))
                        .clickable { page = StudioPage.WIDGETS }
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (prefs.showHello) LockHelloWidget(height = 38.dp)
                    else ShortcutLogos(prefs.shortcutApp1, prefs.shortcutApp2, 32.dp)
                }
                Text("KETUK LOGO UNTUK GANTI WIDGET", color = Color.White.copy(alpha = .6f), fontSize = 9.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.0.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(12.dp))
                Text(
                    if (page == StudioPage.HOME) "PILIH BAGIAN LAYAR KUNCI UNTUK DIATUR" else "KETUK JAM UNTUK KEMBALI KE PENGATURAN JAM",
                    color = Color.White.copy(alpha = .65f), fontSize = 10.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.0.sp,
                )
            }

            // iOS-style contextual bottom sheet, kept translucent so wallpaper remains visible through it.
            Column(
                Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .heightIn(min = 250.dp, max = 440.dp)
                    .glass(
                        shape = RoundedCornerShape(30.dp),
                        tint = Color(0x33131D24),
                        profile = GlassProfile.Panel,
                    )
                    .border(1.dp, Color.White.copy(alpha = .24f), RoundedCornerShape(30.dp))
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                Box(Modifier.width(36.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = .45f)).align(Alignment.CenterHorizontally))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(pageTitle(page), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    if (page != StudioPage.HOME) {
                        Text("Semua pengaturan", color = Color.White.copy(alpha = .88f), fontSize = 12.sp,
                            modifier = Modifier.clickable { page = StudioPage.HOME }.padding(6.dp))
                    }
                }
                when (page) {
                    StudioPage.HOME -> {
                        StudioDestination("Font & Warna", "Kostumisasi jam saja", "12") { page = StudioPage.CLOCK }
                        StudioDestination("Tanggal", "Kostumisasi tanggal secara terpisah", "31") { page = StudioPage.DATE }
                                                StudioDestination("Tombol Layar Kunci", "Kostumisasi pintasan secara terpisah", "⌘") { page = StudioPage.SHORTCUTS }
                        StudioDestination("Widget", "Kostumisasi widget secara terpisah", "▦") { page = StudioPage.WIDGETS }
                        StudioDestination("Notifikasi", "Kostumisasi notifikasi secara terpisah", "☷") { page = StudioPage.NOTIFICATIONS }
                    }
                    StudioPage.CLOCK -> {
                        EditorLabel("GAYA ANGKA")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            ChoiceBox("12⁴", prefs.clockFont == "original", Modifier.weight(1f), font = FontFamily(Font(R.font.hoisly_lock_clock))) { LockScreenPreferences.update(context) { it.copy(clockFont = "original") } }
                            ChoiceBox("12", prefs.clockFont == "sf", Modifier.weight(1f)) { LockScreenPreferences.update(context) { it.copy(clockFont = "sf") } }
                            ChoiceBox("12", prefs.clockFont == "rothe", Modifier.weight(1f)) { LockScreenPreferences.update(context) { it.copy(clockFont = "rothe") } }
                            ChoiceBox("12", prefs.clockFont == "disclaimer", Modifier.weight(1f)) { LockScreenPreferences.update(context) { it.copy(clockFont = "disclaimer") } }
                        }
                        Text("Sentuh lalu cubit atau renggangkan jam pada preview untuk mengubah ukurannya. Geser untuk memindahkan posisi.",
                            color = Color.White.copy(alpha = .70f), fontSize = 12.sp)
                        EditorLabel("POSISI JAM")
                        Text("Geser jam langsung pada preview untuk mengatur posisinya.", color = Color.White.copy(alpha = .70f), fontSize = 12.sp)
                        EditorLabel("WARNA")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            listOf("white" to Color.White, "black" to Color(0xFF08090B), "rainbow" to Color(0xFFBFA0FF), "ice" to Color(0xFFFFD85F),
                                "amber" to Color(0xFFF4B9A5), "violet" to Color(0xFFE991B9)).forEach { (id, color) ->
                                Box(Modifier.size(31.dp).clip(CircleShape).background(
                                    if (id == "rainbow") Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red))
                                    else Brush.linearGradient(listOf(color, color))
                                )
                                    .then(if (id == "black" || prefs.clockTint == id) Modifier.border(if (prefs.clockTint == id) 2.dp else 1.dp, Color.White.copy(alpha = if (prefs.clockTint == id) 1f else .55f), CircleShape) else Modifier)
                                    .clickable { LockScreenPreferences.update(context) { it.copy(clockTint = id) } })
                            }
                        }
                        Text("Geser jam untuk memindahkan. Cubit untuk mengubah lebar. Tarik pegangan di bawah jam untuk memanjangkan atau memendekkan jam.",
                            color = Color.White.copy(alpha = .72f), fontSize = 12.sp, lineHeight = 16.sp)
                        EditorLabel("TRANSPARANSI / CAHAYA")
                        Slider(value = brightness, onValueChange = {
                            brightness = it
                            LockScreenPreferences.update(context) { p -> p.copy(clockBrightness = it) }
                        }, valueRange = 0f..1f)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChoiceBox("Kaca", prefs.clockStyle != "minimal", Modifier.weight(1f)) { LockScreenPreferences.update(context) { it.copy(clockStyle = "glass") } }
                            ChoiceBox("Solid", prefs.clockStyle == "minimal", Modifier.weight(1f)) { LockScreenPreferences.update(context) { it.copy(clockStyle = "minimal") } }
                        }
                        EditorLabel("FORMAT WAKTU")
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ChoiceBox("12 jam", !prefs.is24Hour, Modifier.weight(1f)) {
                                LockScreenPreferences.update(context) { it.copy(is24Hour = false) }
                            }
                            ChoiceBox("24 jam", prefs.is24Hour, Modifier.weight(1f)) {
                                LockScreenPreferences.update(context) { it.copy(is24Hour = true) }
                            }
                        }
                        EditorLabel("DEPTH EFFECT: PNG TRANSPARAN (DI DEPAN JAM)")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChoiceBox(if (hasLayer) "Ganti PNG" else "Pilih PNG", hasLayer, Modifier.weight(1f)) { pickLayer.launch("image/*") }
                            if (hasLayer) ChoiceBox("Hapus", false, Modifier.weight(1f)) { LockSubjectLayer.remove(context) }
                        }
                        Text("Pilih PNG dengan latar transparan (objek hasil cutout dari wallpaper yang sama, proporsi sama). Layer ini tampil di depan jam dan langsung menghilang saat layar kunci di-swipe ke atas.",
                            color = Color.White.copy(alpha = .68f), fontSize = 12.sp)
                    }
                    StudioPage.DATE -> {
                        EditorLabel("FORMAT TANGGAL")
                        listOf("EEEE, d MMMM yyyy", "EEEE, d MMMM", "EEE, d MMM", "dd/MM/yyyy", "MMMM d, yyyy").forEach { pattern ->
                            ChoiceBox(SimpleDateFormat(pattern, Locale("id", "ID")).format(Date()), datePattern == pattern, Modifier.fillMaxWidth()) {
                                datePattern = pattern
                                LockScreenPreferences.update(context) { it.copy(datePattern = pattern) }
                            }
                        }
                        EditorLabel("SUSUNAN TANGGAL")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("Hari", "Tanggal", "Bulan", "Tahun").forEach { token ->
                                ChoiceBox(token, token in customDateOrder, Modifier.weight(1f)) {
                                    customDateOrder = if (token in customDateOrder) customDateOrder - token else customDateOrder + token
                                }
                            }
                        }
                        Text(customDateOrder.joinToString(" · "), color = Color.White.copy(alpha = .78f), fontSize = 11.sp)
                    }
                    StudioPage.SHORTCUTS -> {
                        EditorLabel("TOMBOL LAYAR KUNCI")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Kontrol", "Pintasan", "Aplikasi").forEach { tab ->
                                ChoiceBox(tab, shortcutTab == tab, Modifier.weight(1f)) { shortcutTab = tab }
                            }
                        }
                        val controls = when (shortcutTab) {
                            "Kontrol" -> listOf("Senter", "Kamera", "Timer", "Kalkulator", "Telepon", "Pesan", "Musik", "Kalender", "Browser", "Pengaturan")
                            "Pintasan" -> listOf("Senter", "Kamera", "Timer", "Kalender")
                            else -> emptyList()
                        }
                        if (shortcutTab == "Aplikasi") {
                            Text("Aplikasi terpasang dapat dipilih dari daftar aplikasi Android.", color = Color.White.copy(alpha = .75f), fontSize = 12.sp)
                            Text("Pintasan di kanan bawah layar kunci (muncul saat widget hello mati).", color = Color.White.copy(alpha = .75f), fontSize = 12.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChoiceBox(if (prefs.shortcutApp1.isBlank()) "Kiri: Spotify" else "Kiri: " + (loadShortcutLabel(context, prefs.shortcutApp1) ?: "?"), false, Modifier.weight(1f)) { pickingShortcut = 1 }
                                ChoiceBox(if (prefs.shortcutApp2.isBlank()) "Kanan: TikTok" else "Kanan: " + (loadShortcutLabel(context, prefs.shortcutApp2) ?: "?"), false, Modifier.weight(1f)) { pickingShortcut = 2 }
                            }
                        } else {
                            controls.chunked(4).forEach { items ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    items.forEach { item ->
                                        StudioTarget(item, false, Modifier.weight(1f)) {
                                            when (item) {
                                                "Senter" -> onToggleTorch()
                                                "Kamera" -> onCamera()
                                                "Timer" -> runCatching { context.startActivity(android.content.Intent(android.provider.AlarmClock.ACTION_SET_TIMER)) }
                                                "Kalkulator" -> runCatching { context.startActivity(android.content.Intent("android.intent.action.MAIN").addCategory("android.intent.category.APP_CALCULATOR")) }
                                                "Telepon" -> runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL)) }
                                                "Pesan" -> runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_APP_MESSAGING)) }
                                                "Musik" -> runCatching { context.startActivity(android.content.Intent.makeMainSelectorActivity(android.content.Intent.ACTION_MAIN, android.content.Intent.CATEGORY_APP_MUSIC)) }
                                                "Kalender" -> runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.provider.CalendarContract.CONTENT_URI)) }
                                                "Browser" -> runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com"))) }
                                                "Pengaturan" -> runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_SETTINGS)) }
                                            }
                                        }
                                    }
                                    repeat(4 - items.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                    StudioPage.WIDGETS -> {
                        // Opened by tapping the logos under the clock: pick the widget right here, with a picture of each.
                        EditorLabel("WIDGET DI KANAN BAWAH")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WidgetPickCard("Hello", prefs.showHello, Modifier.weight(1f), onClick = {
                                LockScreenPreferences.update(context) { it.copy(showHello = true) }
                            }) { LockHelloWidget(height = 34.dp) }
                            WidgetPickCard("Spotify & TikTok", !prefs.showHello, Modifier.weight(1f), onClick = {
                                LockScreenPreferences.update(context) { it.copy(showHello = false) }
                            }) { ShortcutLogos(prefs.shortcutApp1, prefs.shortcutApp2, 30.dp) }
                        }
                        if (!prefs.showHello) {
                            Text("Ketuk untuk mengganti aplikasi pintasan:", color = Color.White.copy(alpha = .75f), fontSize = 12.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChoiceBox(if (prefs.shortcutApp1.isBlank()) "Kiri: Spotify" else "Kiri: " + (loadShortcutLabel(context, prefs.shortcutApp1) ?: "?"), false, Modifier.weight(1f)) { pickingShortcut = 1 }
                                ChoiceBox(if (prefs.shortcutApp2.isBlank()) "Kanan: TikTok" else "Kanan: " + (loadShortcutLabel(context, prefs.shortcutApp2) ?: "?"), false, Modifier.weight(1f)) { pickingShortcut = 2 }
                            }
                        }
                        EditorLabel("WIDGET TAMBAHAN")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WidgetPickCard("Baterai", prefs.showWidgets, Modifier.weight(1f), onClick = {
                                LockScreenPreferences.update(context) { it.copy(showWidgets = !prefs.showWidgets) }
                            }) { BatteryPreview() }
                            WidgetPickCard("Pemutar musik", prefs.showMusic, Modifier.weight(1f), onClick = {
                                LockScreenPreferences.update(context) { it.copy(showMusic = !prefs.showMusic) }
                            }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(30.dp))
                                    Icon(Icons.Rounded.FastForward, null, tint = Color.White, modifier = Modifier.size(26.dp))
                                }
                            }
                        }
                        Text("Widget ditampilkan jika data perangkat tersedia. Musik memakai sesi media aktif.",
                            color = Color.White.copy(alpha = .68f), fontSize = 12.sp)
                    }
                    StudioPage.NOTIFICATIONS -> {
                        EditorLabel("NOTIFIKASI LOCK SCREEN")
                        SwitchCustomizerRow("Tampilkan notifikasi", prefs.showNotifications) { v ->
                            LockScreenPreferences.update(context) { it.copy(showNotifications = v) }
                        }
                        EditorLabel("GAYA KARTU")
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ChoiceBox("Glass", prefs.notificationStyle == "glass", Modifier.weight(1f)) {
                                LockScreenPreferences.update(context) { it.copy(notificationStyle = "glass") }
                            }
                            ChoiceBox("Ringkas", prefs.notificationStyle == "compact", Modifier.weight(1f)) {
                                LockScreenPreferences.update(context) { it.copy(notificationStyle = "compact") }
                            }
                        }
                    }
                    StudioPage.WALLPAPER -> {
                        Text("Wallpaper dipasang ke Home Screen dan Lock Screen sekaligus dengan ukuran yang sama persis.", color = Color.White.copy(alpha = .78f), fontSize = 13.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChoiceBox(if (installBusy) "Memproses…" else "Pasang wallpaper", false, Modifier.weight(1f)) { if (!installBusy) pickWallpaper.launch("image/*") }
                        }
                        if (installMessage.isNotEmpty()) Text(installMessage, color = Color.White.copy(alpha = .68f), fontSize = 12.sp)
                        Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                            if (wallpaper != null) Image(wallpaper!!, null, Modifier.fillMaxHeight().aspectRatio(.56f).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                            else Text("Wallpaper Home Screen tidak dapat dibaca", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun ShortcutLogos(app1: String, app2: String, height: androidx.compose.ui.unit.Dp) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(app1 to R.drawable.lock_ic_spotify, app2 to R.drawable.lock_ic_tiktok).forEach { (pkg, res) ->
            val icon = remember(pkg) { if (pkg.isBlank()) null else loadShortcutIcon(context, pkg) }
            if (icon != null) Image(icon, null, Modifier.size(height).clip(CircleShape))
            else Image(painterResource(res), null, Modifier.height(height), contentScale = ContentScale.Fit)
        }
    }
}

/** A widget choice with a picture of the widget, not only its name. */
@Composable
private fun WidgetPickCard(title: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit, preview: @Composable () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = if (selected) .20f else .08f))
            .then(if (selected) Modifier.border(1.5.dp, Color.White, RoundedCornerShape(16.dp)) else Modifier)
            .clickable(onClick = onClick).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) { preview() }
        Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun BatteryPreview() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(32.dp, 15.dp).border(1.5.dp, Color.White, RoundedCornerShape(4.dp)).padding(2.dp)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(.8f).clip(RoundedCornerShape(2.dp)).background(Color.White))
        }
        Text("80%", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StudioDestination(title: String, description: String, glyph: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Color.White.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Text(glyph, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(description, color = Color.White.copy(alpha = 0.68f), fontSize = 10.sp, lineHeight = 13.sp)
        }
        Text("›", color = Color.White.copy(alpha = 0.8f), fontSize = 25.sp)
    }
}

@Composable
private fun StudioTarget(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(13.dp))
        .background(if (selected) Color.White.copy(alpha = .24f) else Color.Black.copy(alpha = .16f))
        .border(1.dp, Color.White.copy(alpha = if (selected) .68f else .18f), RoundedCornerShape(13.dp))
        .clickable(onClick = onClick).padding(vertical = 11.dp),
        contentAlignment = Alignment.Center) {
        Text(label, color = Color.White, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun ChoiceBox(text: String, selected: Boolean, modifier: Modifier = Modifier,
                      font: FontFamily = FontFamily.Default, onClick: () -> Unit) {
    Box(modifier.height(54.dp).clip(RoundedCornerShape(15.dp))
        .background(Color.White.copy(alpha = if (selected) .20f else .08f))
        .then(if (selected) Modifier.border(1.5.dp, Color.White, RoundedCornerShape(15.dp)) else Modifier)
        .clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, fontSize = 20.sp, maxLines = 1,
            style = TextStyle(fontFamily = font, fontWeight = FontWeight.Medium), textAlign = TextAlign.Center)
    }
}

@Composable
private fun SwitchCustomizerRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .background(Color.White.copy(alpha = .08f)).clickable { onChange(!checked) }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Box(Modifier.size(42.dp, 25.dp).clip(CircleShape)
            .background(if (checked) Color.White.copy(alpha = .86f) else Color.White.copy(alpha = .20f))
            .padding(3.dp), contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(19.dp).clip(CircleShape).background(if (checked) Color(0xFF33423C) else Color.White))
        }
    }
}

@Composable
private fun StudioAction(text: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.White.copy(alpha = .10f), shape = RoundedCornerShape(14.dp)) {
        Text(text, Modifier.fillMaxWidth().padding(16.dp), color = Color.White, fontSize = 14.sp)
    }
}

@Composable
private fun EditorLabel(text: String) {
    Text(text, color = Color.White.copy(alpha = .67f), fontSize = 10.sp,
        fontWeight = FontWeight.Bold, letterSpacing = 1.15.sp)
}

private fun pageTitle(page: StudioPage) = when (page) {
    StudioPage.HOME -> "Studio Layar Kunci"
    StudioPage.CLOCK -> "Font & Warna"
    StudioPage.DATE -> "Tanggal"
    StudioPage.SHORTCUTS -> "Tombol Layar Kunci"
    StudioPage.WIDGETS -> "Widget"
    StudioPage.NOTIFICATIONS -> "Notifikasi"
    StudioPage.WALLPAPER -> "Wallpaper"
}
