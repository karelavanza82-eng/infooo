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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Hoisly's KLCK-inspired lock-screen surface.
 * Android Keyguard remains the security authority: this Activity never unlocks the device itself.
 */
class HoislyLockScreenActivity : ComponentActivity() {
    private var torchEnabled = false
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
                    runCatching {
                        startActivity(android.content.Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE))
                    }.onFailure {
                        Toast.makeText(this, "Kamera tidak tersedia", Toast.LENGTH_SHORT).show()
                    }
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

    override fun onStop() {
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

private val IosRegular = FontFamily(Font(R.font.ios_sf_regular, FontWeight.Normal))
private val IosMedium = FontFamily(Font(R.font.ios_sf_medium, FontWeight.Medium))
private val IosBold = FontFamily(Font(R.font.ios_sf_bold, FontWeight.Bold))

@Composable
private fun HoislyLockScreen(onUnlock: () -> Unit, onTorch: () -> Unit, onCamera: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs by LockScreenPreferences.state.collectAsState()
    var now by remember { mutableStateOf(Date()) }
    var dragDistance by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1_000)
        }
    }
    val loc = Locale("id", "ID")
    val clock = remember(now) { SimpleDateFormat("HH:mm", loc).format(now) }
    val date = remember(now) { SimpleDateFormat("EEE, d", loc).format(now).replaceFirstChar { it.titlecase(loc) } }
    val pull by animateFloatAsState(
        targetValue = (dragDistance / 180f).coerceIn(0f, 1f),
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "unlockPull",
    )
    val custom = remember(prefs.wallpaperUri) {
        if (prefs.wallpaperUri.isBlank()) null else runCatching {
            ctx.contentResolver.openInputStream(android.net.Uri.parse(prefs.wallpaperUri))?.use {
                android.graphics.BitmapFactory.decodeStream(it)?.asImageBitmap()
            }
        }.getOrNull()
    }
    val battery = remember(now) {
        val i = ctx.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val l = i?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val sc = i?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100) ?: 100
        if (l < 0) 0 else l * 100 / sc
    }
    val media by MediaRepo.items.collectAsState()

    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(Unit) {
            detectVerticalDragGestures(
                onVerticalDrag = { _, amount -> dragDistance = (dragDistance - amount).coerceIn(0f, 220f) },
                onDragEnd = {
                    // Hanya meminta Android membuka kunci; keamanan tetap di tangan Keyguard sistem.
                    if (dragDistance > 72f) onUnlock()
                    dragDistance = 0f
                },
                onDragCancel = { dragDistance = 0f },
            )
        },
    ) {
        // Responsif: semua ukuran mengikuti lebar dan tinggi layar, orientasi, dan area aman (notch, navigasi).
        val landscape = maxWidth > maxHeight
        val s = (minOf(maxWidth.value, maxHeight.value * if (landscape) 1.8f else 0.56f) / 360f).coerceIn(0.75f, 1.4f)
        val clockSize = (minOf(maxWidth.value * 0.47f, maxHeight.value * if (landscape) 0.5f else 0.3f) * prefs.clockScale).dp
        val topPad = if (landscape) 24.dp else maxOf(48.dp, maxHeight * 0.07f)
        if (custom != null) {
            Image(custom, null, modifier = Modifier.fillMaxSize().scale(1.04f), contentScale = ContentScale.Crop)
        } else {
            Image(
                painter = painterResource(R.drawable.ios26_lock_wallpaper),
                contentDescription = "Wallpaper Hiosly",
                modifier = Modifier.fillMaxSize().scale(1.04f),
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
            LiquidClock(clock, prefs.liquidClock, clockSize, Modifier.scale(1f - pull * 0.06f))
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
                    Box(
                        Modifier.size((76 * s).dp).background(Color.White, CircleShape).clickable(enabled = item != null) {
                            item?.let { MediaRepo.command(it.token, if (it.playing) MediaRepo.Cmd.PAUSE else MediaRepo.Cmd.PLAY) }
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (item?.playing == true) Icons.Rounded.Pause else Icons.Rounded.MusicNote, "Musik",
                            tint = Color.Black, modifier = Modifier.size(38.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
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
    }
}

/** Jam liquid glass: huruf tinggi dan sempit, isi kaca bening dengan tepi terang dan bayangan lembut. */
@Composable
private fun LiquidClock(text: String, liquid: Boolean, sizeDp: androidx.compose.ui.unit.Dp, modifier: Modifier) {
    // Ukuran dari dp (bukan sp) supaya jam tidak melebar ketika font sistem diperbesar.
    val size = with(androidx.compose.ui.platform.LocalDensity.current) { sizeDp.toSp() }
    val base = androidx.compose.ui.text.TextStyle(
        fontFamily = IosRegular, fontSize = size, lineHeight = size, letterSpacing = 2.sp, textAlign = TextAlign.Center,
    )
    Box(
        modifier.fillMaxWidth().height(sizeDp * 0.98f).graphicsLayer { scaleX = 0.7f },
        contentAlignment = Alignment.Center,
    ) {
        if (!liquid) {
            Text(text, style = base.copy(color = Color.White.copy(alpha = 0.95f)), maxLines = 1, softWrap = false, modifier = Modifier.wrapContentWidth(unbounded = true))
        } else {
            // Bayangan lembut di bawah kaca.
            Text(
                text, maxLines = 1, softWrap = false, modifier = Modifier.wrapContentWidth(unbounded = true),
                style = base.copy(color = Color.Transparent, shadow = androidx.compose.ui.graphics.Shadow(Color(0x66000000), androidx.compose.ui.geometry.Offset(0f, 6f), 24f)),
            )
            // Isi kaca: gradien bening, lebih terang di atas dan bawah.
            Text(
                text, maxLines = 1, softWrap = false, modifier = Modifier.wrapContentWidth(unbounded = true),
                style = base.copy(
                    brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.62f), Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.5f))),
                ),
            )
            // Tepi terang (rim light).
            Text(
                text, maxLines = 1, softWrap = false, modifier = Modifier.wrapContentWidth(unbounded = true),
                style = base.copy(
                    brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.8f))),
                    drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f),
                ),
            )
        }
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
