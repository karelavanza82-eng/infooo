package com.hoisly.launcher.lockscreen

import android.app.KeyguardManager
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.blur
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.hoisly.launcher.R
import com.hoisly.launcher.controlcenter.MediaRepo
import com.hoisly.launcher.controlcenter.NotifListener
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.GlassStyle
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.WallpaperBlur
import com.hoisly.launcher.ui.glass.glass
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Hoisly's KLCK-inspired lock-screen surface.
 * Android Keyguard remains the security authority: this Activity never unlocks the device itself.
 */
class HoislyLockScreenActivity : ComponentActivity() {
    private var torchEnabled = false
    private val wallpaperPicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            LockScreenPreferences.update(this) { it.copy(wallpaperUri = uri.toString()) }
        }
    }
    private val cameraPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) setTorch() else Toast.makeText(this, "Izin kamera diperlukan untuk senter", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        // Status bar sistem disembunyikan: Hiosly menggambar status bar-nya sendiri di atas layar ini.
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        LockScreenPreferences.init(this)
        // Setelah Android berhasil membuka kunci, layar Hiosly ditutup.
        registerReceiver(unlockReceiver, android.content.IntentFilter(android.content.Intent.ACTION_USER_PRESENT))
        setContent {
            HoislyLockScreen(
                onUnlock = ::requestSystemUnlock,
                onTorch = ::toggleTorch,
                onCamera = {
                    val capture = android.content.Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
                    val cameraApp = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory("android.intent.category.APP_CAMERA")
                    runCatching {
                        if (capture.resolveActivity(packageManager) != null) startActivity(capture)
                        else if (cameraApp.resolveActivity(packageManager) != null) startActivity(cameraApp)
                        else error("Kamera tidak tersedia")
                    }.onFailure {
                        Toast.makeText(this, "Kamera tidak tersedia", Toast.LENGTH_SHORT).show()
                    }
                },
                onPickWallpaper = {
                    wallpaperPicker.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                },
            )
        }
    }

    private val unlockReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: android.content.Intent) { finish() }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(unlockReceiver) }
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        LockScreenPreferences.visible = true
        LockScreenPreferences.lastLaunch.value = "Layar Hiosly tampil"
    }

    override fun onStop() {
        LockScreenPreferences.visible = false
        if (torchEnabled && checkSelfPermission(android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            runCatching {
                val manager = getSystemService(CameraManager::class.java)
                val cameraId = manager.cameraIdList.firstOrNull { id ->
                    manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                }
                if (cameraId != null) manager.setTorchMode(cameraId, false)
            }
            torchEnabled = false
        }
        super.onStop()
    }

    private fun toggleTorch() {
        if (checkSelfPermission(android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            cameraPermission.launch(android.Manifest.permission.CAMERA)
        } else {
            setTorch()
        }
    }

    private fun setTorch() {
        runCatching {
            val manager = getSystemService(CameraManager::class.java)
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: error("Flash tidak tersedia")
            torchEnabled = !torchEnabled
            manager.setTorchMode(cameraId, torchEnabled)
        }.onFailure {
            torchEnabled = false
            Toast.makeText(this, "Senter tidak dapat diaktifkan", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestSystemUnlock() {
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard?.isKeyguardLocked != true) {
            finish()
            return
        }
        keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() {
                finish()
            }

            override fun onDismissCancelled() {
                // Keep the Hoisly surface visible; Android keeps the device protected.
            }

            override fun onDismissError() {
                Toast.makeText(this@HoislyLockScreenActivity, "Gunakan keamanan layar Android untuk membuka", Toast.LENGTH_SHORT).show()
            }
        })
    }
}

private fun decodeLockWallpaper(context: android.content.Context, uriString: String): android.graphics.Bitmap? {
    val uri = android.net.Uri.parse(uriString)
    val resolver = context.contentResolver
    return runCatching {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
        val metrics = context.resources.displayMetrics
        val targetW = (metrics.widthPixels * 1.5f).toInt().coerceAtLeast(720)
        val targetH = (metrics.heightPixels * 1.5f).toInt().coerceAtLeast(1280)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetW && bounds.outHeight / (sample * 2) >= targetH) sample *= 2
        val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1); inPreferredConfig = android.graphics.Bitmap.Config.RGB_565 }
        resolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, options) }
    }.getOrNull()
}

private val IosRegular = FontFamily(Font(R.font.ios_sf_regular, FontWeight.Normal))
private val IosMedium = FontFamily(Font(R.font.ios_sf_medium, FontWeight.Medium))
private val IosBold = FontFamily(Font(R.font.ios_sf_bold, FontWeight.Bold))

@Composable
private fun HoislyLockScreen(
    onUnlock: () -> Unit,
    onTorch: () -> Unit,
    onCamera: () -> Unit,
    onPickWallpaper: () -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs by LockScreenPreferences.state.collectAsState()
    var now by remember { mutableStateOf(Date()) }
    var dragDistance by remember { mutableFloatStateOf(0f) }
    var editorOpen by remember { mutableStateOf(false) }
    var clockEditorOpen by remember { mutableStateOf(false) }
    var notificationsExpanded by remember { mutableStateOf(false) }
    var dragStartY by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1_000)
        }
    }
    val loc = Locale("id", "ID")
    val clock = remember(now, prefs.clock24Hour) { SimpleDateFormat(if (prefs.clock24Hour) "HH:mm" else "h:mm", loc).format(now) }
    val date = remember(now) { SimpleDateFormat("EEE, d", loc).format(now).replaceFirstChar { it.titlecase(loc) } }
    val pull by animateFloatAsState(
        targetValue = (dragDistance / 180f).coerceIn(0f, 1f),
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "unlockPull",
    )
    // Decode wallpaper off the main thread and sample it to the screen size to avoid bitmap OOM.
    val customState = produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, prefs.wallpaperUri) {
        value = if (prefs.wallpaperUri.isBlank()) null else withContext(Dispatchers.IO) {
            decodeLockWallpaper(ctx, prefs.wallpaperUri)?.asImageBitmap()
        }
    }
    // Read delegated Compose state through its State.value into a stable local snapshot.
    val customBitmap = customState.value
    val battery = remember(now) {
        val i = ctx.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val l = i?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val sc = i?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100) ?: 100
        if (l < 0) 0 else l * 100 / sc
    }
    val media by MediaRepo.items.collectAsState()
    val notifications by NotifListener.items.collectAsState()
    // Reuse HOISLY's shared wallpaper glass renderer (Frosted fallback on unsupported devices).
    val wallpaperVersion = com.hoisly.launcher.ui.glass.rememberWallpaperVersion()
    val glassState = produceState<com.hoisly.launcher.ui.glass.GlassSource?>(null, wallpaperVersion) {
        value = withContext(Dispatchers.IO) { runCatching { WallpaperBlur.load(ctx) }.getOrNull() }
    }
    val lockGlass = glassState.value

    CompositionLocalProvider(
        LocalGlassSource provides lockGlass,
        LocalGlassStyle provides GlassStyle(mode = GlassMode.Liquid),
    ) {
    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(Unit) {
            detectVerticalDragGestures(
                onDragStart = { start -> dragStartY = start.y },
                onVerticalDrag = { _, amount ->
                    // Gesture unlock hanya aktif dari area bawah agar scroll notifikasi tidak tertangkap.
                    if (dragStartY > size.height * 0.72f) dragDistance = (dragDistance - amount).coerceIn(0f, 220f)
                },
                onDragEnd = {
                    if (dragStartY > size.height * 0.72f && dragDistance > 72f) onUnlock()
                    dragDistance = 0f
                },
                onDragCancel = { dragDistance = 0f },
            )
        }.pointerInput(Unit) {
            detectTapGestures(onLongPress = { editorOpen = true })
        },
    ) {
        // Responsif: semua ukuran mengikuti lebar dan tinggi layar, orientasi, dan area aman (notch, navigasi).
        // Capture BoxWithConstraints dimensions before entering nested Compose DSL scopes.
        val lockScreenMaxHeight = maxHeight
        val landscape = maxWidth > lockScreenMaxHeight
        val s = (minOf(maxWidth.value, lockScreenMaxHeight.value * if (landscape) 1.8f else 0.56f) / 360f).coerceIn(0.75f, 1.4f)
        val clockSize = (minOf(maxWidth.value * 0.47f, lockScreenMaxHeight.value * if (landscape) 0.5f else 0.3f) * prefs.clockScale).dp
        val topPad = if (landscape) 24.dp else maxOf(48.dp, lockScreenMaxHeight * 0.07f)
        if (customBitmap != null) {
            Image(customBitmap, null, modifier = Modifier.fillMaxSize().scale(1.04f).blur(prefs.wallpaperBlur.dp), contentScale = ContentScale.Crop)
        } else {
            Image(
                painter = painterResource(R.drawable.ios26_lock_wallpaper),
                contentDescription = "Wallpaper Hiosly",
                modifier = Modifier.fillMaxSize().scale(1.04f).blur(prefs.wallpaperBlur.dp),
                contentScale = ContentScale.Crop,
            )
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = prefs.dim)))

        Column(
            Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = (20 * s).dp)
                .padding(top = topPad, bottom = (22 * s).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (prefs.showDate) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(date, color = Color.White, fontFamily = IosBold, fontSize = (18 * s).sp)
                    Spacer(Modifier.size(10.dp))
                    Icon(Icons.Rounded.CalendarMonth, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Tidak Ada Acara", color = Color.White, fontFamily = IosBold, fontSize = (18 * s).sp)
                }
            }
            Spacer(Modifier.height(4.dp))
            LiquidClock(
                clock, prefs.liquidClock, clockSize,
                Modifier.scale(1f - pull * 0.06f),
                Color(prefs.clockColor),
                prefs.clockVerticalScale,
                prefs.clockFont,
                prefs.clockLayout,
                prefs.clockArrangement,
            )
            if (notifications.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .height(lockScreenMaxHeight * (if (notificationsExpanded) 0.46f else 0.20f))
                        .background(Color.Black.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().clickable { notificationsExpanded = !notificationsExpanded }
                            .pointerInput(notificationsExpanded) {
                                var total = 0f
                                detectVerticalDragGestures(
                                    onVerticalDrag = { _, dy -> total += dy },
                                    onDragEnd = {
                                        if (!notificationsExpanded && total < -28f) notificationsExpanded = true
                                        else if (notificationsExpanded && total > 28f) notificationsExpanded = false
                                        total = 0f
                                    },
                                    onDragCancel = { total = 0f },
                                )
                            }.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Notifikasi", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Text("${notifications.size} · ${if (notificationsExpanded) "Tutup" else "Geser ke atas"}", color = Color.White.copy(.72f), fontSize = 10.sp)
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = true),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(if (notificationsExpanded) notifications else notifications.take(2), key = { it.key }) { n ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { runCatching { n.contentIntent?.send() } },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0x99303030)),
                        ) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 9.dp)) {
                                Text(n.header, color = Color.White.copy(.7f), fontSize = 10.sp, maxLines = 1)
                                Text(n.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (n.text.isNotBlank()) Text(n.text, color = Color.White.copy(.86f), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                }
            }
            Spacer(Modifier.weight(1f))
            if (prefs.showWidgets && !landscape) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PhoneAndroid, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("$battery%", color = Color.White, fontFamily = IosBold, fontSize = 17.sp)
                        }
                        Text(android.os.Build.MODEL, color = Color.White, fontFamily = IosBold, fontSize = 15.sp)
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth(0.8f).height(6.dp).background(Color.White.copy(alpha = 0.3f), CircleShape)) {
                            Box(Modifier.fillMaxWidth(battery / 100f).height(6.dp).background(Color.White, CircleShape))
                        }
                    }
                    val item = media.firstOrNull()
                    if (item != null) {
                        Column(
                            Modifier.weight(1.65f).padding(start = 10.dp)
                                .background(Color.Black.copy(alpha = 0.34f), androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                                .padding(9.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(52.dp).background(Color.White.copy(alpha = 0.16f), androidx.compose.foundation.shape.RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                    if (item.art != null) Image(item.art, contentDescription = "Cover ${item.title}", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    else Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(26.dp))
                                }
                                Column(Modifier.weight(1f).padding(horizontal = 9.dp)) {
                                    Text(item.title, color = Color.White, fontFamily = IosBold, fontSize = 12.sp, maxLines = 1)
                                    Text(item.artist, color = Color.White.copy(alpha = 0.76f), fontFamily = IosRegular, fontSize = 10.sp, maxLines = 1)
                                    Spacer(Modifier.height(6.dp))
                                    val progress = if (item.duration > 0) (item.positionAt(android.os.SystemClock.elapsedRealtime()).toFloat() / item.duration).coerceIn(0f, 1f) else 0f
                                    Box(Modifier.fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.3f), CircleShape)) {
                                        Box(Modifier.fillMaxWidth(progress).height(3.dp).background(Color.White, CircleShape))
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Rounded.SkipPrevious, "Sebelumnya", tint = Color.White, modifier = Modifier.size(22.dp).clickable { MediaRepo.command(item.token, MediaRepo.Cmd.PREV) })
                                    Icon(if (item.playing) Icons.Rounded.Pause else Icons.Rounded.MusicNote, "Putar atau jeda", tint = Color.White, modifier = Modifier.size(24.dp).clickable { MediaRepo.command(item.token, if (item.playing) MediaRepo.Cmd.PAUSE else MediaRepo.Cmd.PLAY) })
                                    Icon(Icons.Rounded.SkipNext, "Berikutnya", tint = Color.White, modifier = Modifier.size(22.dp).clickable { MediaRepo.command(item.token, MediaRepo.Cmd.NEXT) })
                                }
                            }
                        }
                    } else {
                        Box(Modifier.size((58 * s).dp).background(Color.White.copy(alpha = 0.22f), CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.MusicNote, "Tidak ada musik", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(Modifier.weight(0.2f))
                }
                Spacer(Modifier.height(14.dp))
            }
            if (prefs.showShortcuts) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    LockCircle(onClick = onTorch, size = (58 * s).dp) {
                        Icon(Icons.Rounded.FlashlightOn, contentDescription = "Senter", tint = Color.White, modifier = Modifier.size(25.dp))
                    }
                    Text("Pribadi", color = Color.White, fontFamily = IosBold, fontSize = 14.sp)
                    LockCircle(onClick = onCamera, size = (58 * s).dp) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = "Kamera", tint = Color.White, modifier = Modifier.size(25.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.size(width = 120.dp, height = 5.dp).background(Color.White.copy(alpha = 0.95f), CircleShape))
        }
        if (editorOpen) {
            LockScreenInlineEditor(
                prefs = prefs,
                onUpdate = { change -> LockScreenPreferences.update(ctx, change) },
                onClose = { editorOpen = false; clockEditorOpen = false },
                clockEditorOpen = clockEditorOpen,
                onOpenClock = { clockEditorOpen = true },
                onBack = { clockEditorOpen = false },
                onPickWallpaper = onPickWallpaper,
            )
        }
    }
    }
}

@Composable
private fun LockScreenInlineEditor(
    prefs: LockScreenPreferences,
    onUpdate: ((LockScreenPreferences) -> LockScreenPreferences) -> Unit,
    onClose: () -> Unit,
    clockEditorOpen: Boolean,
    onOpenClock: () -> Unit,
    onBack: () -> Unit,
    onPickWallpaper: () -> Unit,
) {
    var tab by remember { mutableStateOf("Time") }
    var selectedElement by remember { mutableStateOf("Clock") }
    val colors = listOf(
        0xFFFFFFFF, 0xFFF4F1E8, 0xFFFFD54F, 0xFFFF8A80, 0xFFFFB74D,
        0xFF80D8FF, 0xFF80CBC4, 0xFFB9F6CA, 0xFFE1BEE7, 0xFF212121,
    )
    val fontChoices = listOf(
        "REGULAR" to "12 12", "MEDIUM" to "12 12", "BOLD" to "12 12",
        "INTER" to "12 12", "INTER_MEDIUM" to "12 12", "INTER_BOLD" to "12 12",
    )
    Box(Modifier.fillMaxSize().background(Color(0x30000000))) {
        // Editing chrome follows the reference video: complete/customize at top and live selection frame.
        Row(
            Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onClose) { Text("Complete", color = Color(0xFF8AB4FF), fontWeight = FontWeight.SemiBold) }
            Text("Customize", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            TextButton(onClick = onPickWallpaper) { Text("Wallpaper", color = Color.White) }
        }

        // Selectable preview targets. Tap an element to switch the inline editor tab.
        Column(
            Modifier.align(Alignment.TopCenter).padding(top = 66.dp).fillMaxWidth(0.88f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().border(1.dp, Color.White.copy(.72f), RoundedCornerShape(16.dp)).clickable { tab = "Date" }.padding(8.dp), contentAlignment = Alignment.Center) {
                Text("Sunday, November 29", color = Color.White.copy(.88f), fontSize = 13.sp)
            }
            Spacer(Modifier.height(5.dp))
            Box(Modifier.fillMaxWidth().border(1.dp, Color.White, RoundedCornerShape(16.dp)).clickable { tab = "Time" }.padding(vertical = 3.dp), contentAlignment = Alignment.Center) {
                Text("10:05", color = Color.White, fontSize = 62.sp, fontFamily = IosRegular, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(7.dp))
            Row(Modifier.fillMaxWidth().border(1.dp, Color.White.copy(.65f), RoundedCornerShape(14.dp)).clickable { tab = "Utilities" }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PhoneAndroid, null, tint = Color.White, modifier = Modifier.size(15.dp))
                Spacer(Modifier.size(6.dp))
                Text("63%  ·  Battery and widgets", color = Color.White, fontSize = 11.sp)
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .glass(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), tint = Color(0x66E9EAF0), profile = GlassProfile.Panel)
                .background(Color(0x3DE8EAF0), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .padding(start = 17.dp, end = 17.dp, top = 10.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(width = 38.dp, height = 4.dp).background(Color.White.copy(.75f), CircleShape))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                listOf("Date", "Time", "Utilities").forEach { item ->
                    TextButton(onClick = { tab = item; selectedElement = item }) {
                        Text(item, color = if (tab == item) Color(0xFF1769D2) else Color(0xFF34343A), fontWeight = if (tab == item) FontWeight.Bold else FontWeight.Medium)
                    }
                }
                TextButton(onClick = onClose) { Text("×", color = Color.DarkGray, fontSize = 20.sp) }
            }
            when (tab) {
                "Date" -> {
                    Text("Date style", color = Color(0xFF25252B), fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = prefs.showDate, onClick = { onUpdate { it.copy(showDate = true) } }, label = { Text("Show date") })
                        FilterChip(selected = !prefs.showDate, onClick = { onUpdate { it.copy(showDate = false) } }, label = { Text("Hide date") })
                    }
                    Text("Date appears above the clock in the live lockscreen.", color = Color(0xFF55555D), fontSize = 11.sp)
                }
                "Time" -> {
                    Text("Font", color = Color(0xFF25252B), fontWeight = FontWeight.SemiBold)
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(fontChoices, key = { it.first }) { (key, preview) ->
                            val selected = prefs.clockFont == key
                            Card(
                                Modifier.size(width = 76.dp, height = 58.dp).clickable { onUpdate { it.copy(clockFont = key) } },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFFD8E8FF) else Color(0x55FFFFFF)),
                            ) {
                                Text(preview, Modifier.fillMaxSize().padding(5.dp), textAlign = TextAlign.Center, color = Color(0xFF22232A), fontSize = 19.sp,
                                    fontWeight = when (key) { "BOLD", "INTER_BOLD" -> FontWeight.Bold; "MEDIUM", "INTER_MEDIUM" -> FontWeight.Medium; else -> FontWeight.Normal })
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Appearance", color = Color(0xFF25252B), fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            FilterChip(selected = !prefs.liquidClock, onClick = { onUpdate { it.copy(liquidClock = false, clockStyle = "NORMAL") } }, label = { Text("Normal") })
                            FilterChip(selected = prefs.liquidClock, onClick = { onUpdate { it.copy(liquidClock = true, clockStyle = "LIQUID") } }, label = { Text("Glass") })
                        }
                    }
                    Text("Layout", color = Color(0xFF25252B), fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("HORIZONTAL" to "10:05", "MINUTES_BOTTOM" to "10\n05", "MINUTES_TOP" to "05\n10").forEach { (key, label) ->
                            FilterChip(selected = prefs.clockArrangement == key, onClick = { onUpdate { it.copy(clockArrangement = key) } }, label = { Text(label) })
                        }
                    }
                    Text("Size  ${(prefs.clockScale * 100).toInt()}%", color = Color(0xFF25252B), fontSize = 12.sp)
                    Slider(value = prefs.clockScale, onValueChange = { v -> onUpdate { it.copy(clockScale = v) } }, valueRange = 0.7f..2f)
                    Text("Height  ${(prefs.clockVerticalScale * 100).toInt()}%", color = Color(0xFF25252B), fontSize = 12.sp)
                    Slider(value = prefs.clockVerticalScale, onValueChange = { v -> onUpdate { it.copy(clockVerticalScale = v) } }, valueRange = 1f..4f)
                    Text("Color", color = Color(0xFF25252B), fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                        colors.forEach { color ->
                            Box(Modifier.size(23.dp).background(Color(color), CircleShape).border(if (prefs.clockColor == color) 2.dp else 0.dp, Color(0xFF3478D4), CircleShape).clickable { onUpdate { it.copy(clockColor = color) } })
                        }
                    }
                }
                else -> {
                    Text("Widgets & shortcuts", color = Color(0xFF25252B), fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        FilterChip(selected = prefs.showWidgets, onClick = { onUpdate { it.copy(showWidgets = !it.showWidgets) } }, label = { Text("Battery / Media") })
                        FilterChip(selected = prefs.showShortcuts, onClick = { onUpdate { it.copy(showShortcuts = !it.showShortcuts) } }, label = { Text("Camera / Flash") })
                    }
                    Text("System PIN, pattern and biometrics stay protected by Android Keyguard.", color = Color(0xFF55555D), fontSize = 11.sp)
                }
            }
        }
    }
}

/** Jam liquid glass: huruf tinggi dan sempit, isi kaca bening dengan tepi terang dan bayangan lembut. */
@Composable
private fun LiquidClock(
    text: String, liquid: Boolean, sizeDp: androidx.compose.ui.unit.Dp, modifier: Modifier, tint: Color,
    verticalScale: Float, fontStyle: String, layout: String, arrangement: String,
) {
    val size = with(androidx.compose.ui.platform.LocalDensity.current) { sizeDp.toSp() }
    val parts = text.split(":", limit = 2)
    val top = if (parts.size == 2) parts[0] else text
    val bottom = if (parts.size == 2) parts[1] else ""
    val alignment = when (layout) { "TOP" -> Alignment.TopCenter; "BOTTOM" -> Alignment.BottomCenter; else -> Alignment.Center }
    Box(
        modifier.fillMaxWidth().height(sizeDp * (if (arrangement == "HORIZONTAL") 1.12f else 1.9f) * verticalScale),
        contentAlignment = alignment,
    ) {
        if (arrangement == "HORIZONTAL") {
            ClockFaceText(text, liquid, size, tint, fontStyle, Modifier.graphicsLayer { scaleY = verticalScale })
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (arrangement == "MINUTES_TOP") {
                    ClockFaceText(bottom, liquid, size * 0.92f, tint, fontStyle, Modifier.graphicsLayer { scaleY = verticalScale })
                    ClockFaceText(top, liquid, size * 0.92f, tint, fontStyle, Modifier.graphicsLayer { scaleY = verticalScale })
                } else {
                    ClockFaceText(top, liquid, size * 0.92f, tint, fontStyle, Modifier.graphicsLayer { scaleY = verticalScale })
                    ClockFaceText(bottom, liquid, size * 0.92f, tint, fontStyle, Modifier.graphicsLayer { scaleY = verticalScale })
                }
            }
        }
    }
}

@Composable
private fun ClockFaceText(text: String, liquid: Boolean, size: androidx.compose.ui.unit.TextUnit, tint: Color, fontStyle: String, modifier: Modifier) {
    val base = androidx.compose.ui.text.TextStyle(
        fontFamily = when (fontStyle) {
            "MEDIUM" -> IosMedium; "BOLD" -> IosBold;
            "INTER" -> FontFamily(Font(R.font.inter_regular, FontWeight.Normal));
            "INTER_MEDIUM" -> FontFamily(Font(R.font.inter_medium, FontWeight.Medium));
            "INTER_BOLD" -> FontFamily(Font(R.font.inter_bold, FontWeight.Bold));
            else -> IosRegular
        },
        fontSize = size, lineHeight = size * 0.92f, letterSpacing = 1.sp, textAlign = TextAlign.Center,
    )
    if (!liquid) {
        Text(text, style = base.copy(color = tint), maxLines = 1, softWrap = false, modifier = modifier)
    } else {
        Text(
            text, maxLines = 1, softWrap = false, modifier = modifier,
            style = base.copy(color = Color.Transparent, shadow = androidx.compose.ui.graphics.Shadow(Color(0x66000000), androidx.compose.ui.geometry.Offset(0f, 5f), 18f)),
        )
        Text(
            text, maxLines = 1, softWrap = false, modifier = modifier,
            style = base.copy(brush = Brush.verticalGradient(listOf(tint.copy(alpha = 0.72f), tint.copy(alpha = 0.3f), tint.copy(alpha = 0.62f)))),
        )
        Text(
            text, maxLines = 1, softWrap = false, modifier = modifier,
            style = base.copy(
                brush = Brush.verticalGradient(listOf(tint.copy(alpha = 0.95f), tint.copy(alpha = 0.35f), tint.copy(alpha = 0.8f))),
                drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.4f),
            ),
        )
    }
}

@Composable
private fun LockCircle(onClick: () -> Unit, size: androidx.compose.ui.unit.Dp = 58.dp, content: @Composable () -> Unit) {
    Box(
        Modifier.size(size)
            .clickable(onClick = onClick)
            .background(Color.Black.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { content() }
}
