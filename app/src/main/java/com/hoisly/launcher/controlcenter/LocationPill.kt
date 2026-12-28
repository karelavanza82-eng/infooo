package com.hoisly.launcher.controlcenter

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.os.Handler
import android.os.Looper
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.ui.graphics.vector.ImageVector
import android.location.LocationManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.graphics.drawable.toBitmap
import androidx.core.location.LocationManagerCompat

/**
 * Perkiraan pemakai lokasi: aplikasi terakhir yang dibuka DAN sudah diberi izin lokasi. Android tidak memberi tahu aplikasi
 * biasa siapa yang benar-benar sedang membaca GPS, jadi teksnya tidak mengklaim "sedang dipakai".
 */
internal object LocationPill {
    private const val KEEP_MS = 10 * 60 * 1000L
    private const val MAX = 4
    private val seen = mutableStateListOf<Pair<String, Long>>()
    var open by mutableStateOf(false)
    var camera by mutableStateOf(false)
    var mic by mutableStateOf(false)
    /** Aplikasi terakhir di depan: nama yang ditampilkan saat hanya kamera / mikrofon yang aktif. */
    var lastApp by mutableStateOf<String?>(null)
        private set

    private fun granted(ctx: Context, p: String) =
        ctx.packageManager.checkPermission(Manifest.permission.ACCESS_COARSE_LOCATION, p) == PackageManager.PERMISSION_GRANTED

    fun onApp(ctx: Context, p: String) {
        if (p == ctx.packageName || ctx.packageManager.getLaunchIntentForPackage(p) == null) return
        lastApp = p
        if (!granted(ctx, p)) return
        seen.removeAll { it.first == p }
        seen.add(0, p to SystemClock.elapsedRealtime())
        while (seen.size > MAX) seen.removeAt(seen.lastIndex)
    }

    /** Terbaru paling atas. */
    fun recent(ctx: Context): List<String> {
        val lm = ctx.getSystemService(LocationManager::class.java) ?: return emptyList()
        if (!LocationManagerCompat.isLocationEnabled(lm)) return emptyList()
        val now = SystemClock.elapsedRealtime()
        return seen.filter { now - it.second < KEEP_MS && granted(ctx, it.first) }.map { it.first }
    }

    fun current(ctx: Context): String? = recent(ctx).firstOrNull()
}

private fun label(ctx: Context, p: String): String = runCatching {
    ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(p, 0)).toString()
}.getOrDefault(p)

@Composable
private fun PrivacyDot(icon: ImageVector, color: Color) {
    Box(Modifier.size(20.u).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(13.u))
    }
}

/** Kamera dan mikrofon yang sedang dipakai (aplikasi mana pun). */
@Composable
private fun sensorsInUse(): Pair<Boolean, Boolean> {
    val ctx = LocalContext.current
    var camera by remember { mutableStateOf(false) }
    var mic by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val main = Handler(Looper.getMainLooper())
        val cm = ctx.getSystemService(CameraManager::class.java)
        val am = ctx.getSystemService(AudioManager::class.java)
        val busy = mutableSetOf<String>()
        val cameraCallback = object : CameraManager.AvailabilityCallback() {
            override fun onCameraUnavailable(cameraId: String) { busy.add(cameraId); camera = true }
            override fun onCameraAvailable(cameraId: String) { busy.remove(cameraId); camera = busy.isNotEmpty() }
        }
        val micCallback = object : AudioManager.AudioRecordingCallback() {
            override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>) {
                mic = configs.any { !it.isClientSilenced }
            }
        }
        runCatching { cm.registerAvailabilityCallback(cameraCallback, main) }
        runCatching {
            mic = am.activeRecordingConfigurations.any { !it.isClientSilenced }
            am.registerAudioRecordingCallback(micCallback, main)
        }
        onDispose {
            runCatching { cm.unregisterAvailabilityCallback(cameraCallback) }
            runCatching { am.unregisterAudioRecordingCallback(micCallback) }
        }
    }
    SideEffect { LocationPill.camera = camera; LocationPill.mic = mic }
    return camera to mic
}

/** Tanpa kotak, tanpa latar, tanpa efek sentuh: hanya ikon kamera / mikrofon / lokasi yang aktif, nama aplikasi, dan panah. */
@Composable
internal fun LocationPillChip(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val (camera, mic) = sensorsInUse()
    val location = LocationPill.current(ctx)
    if (!camera && !mic && location == null) return
    val p = location ?: LocationPill.lastApp
    val name = remember(p) { p?.let { label(ctx, it) } }
    Row(
        modifier.size(230.u, 24.u)
            .clickable(remember { MutableInteractionSource() }, indication = null) { LocationPill.open = true },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.u)) {
            if (camera) PrivacyDot(Icons.Rounded.Videocam, Color(0xFF34C759))
            if (mic) PrivacyDot(Icons.Rounded.Mic, Color(0xFFFF9500))
            if (location != null) PrivacyDot(Icons.Rounded.NearMe, Color(0xFF0A84FF))
        }
        val active = listOfNotNull(if (camera) "Kamera" else null, if (mic) "Mikrofon" else null, if (location != null) "Lokasi" else null)
        val title = if (active.size > 1) "${active[0]} & ${active.size - 1} lainnya" else name ?: active.firstOrNull()
        if (title != null) Text(title, color = Color.White, fontSize = 14.us, fontFamily = Op.Body, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 7.u).widthIn(max = 150.u))
        Icon(Icons.Rounded.KeyboardArrowRight, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(18.u))
    }
}

/** Tiap kartu meluncur dari arah pil dengan pegas, berurutan; saat ditutup balik lagi. */
@Composable
private fun Modifier.rise(index: Int): Modifier {
    val a = remember { Animatable(0f) }
    LaunchedEffect(LocationPill.open) {
        if (LocationPill.open) {
            delay(index * 45L)
            a.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 300f))
        } else a.animateTo(0f, tween(200, easing = FastOutSlowInEasing))
    }
    return graphicsLayer {
        val v = a.value
        alpha = v.coerceIn(0f, 1f)
        translationY = -(1f - v) * (90 + index * 48).dp.toPx()
        scaleX = 0.6f + 0.4f * v
        scaleY = 0.6f + 0.4f * v
        transformOrigin = TransformOrigin(0.5f, 0f)
    }
}

@Composable
internal fun LocationPrivacyOverlay(host: ShadeService) {
    val ctx = LocalContext.current
    var visible by remember { mutableStateOf(false) }
    val scrim = remember { Animatable(0f) }
    LaunchedEffect(LocationPill.open) {
        if (LocationPill.open) {
            visible = true
            scrim.animateTo(1f, tween(280))
        } else {
            scrim.animateTo(0f, tween(240))
            visible = false
        }
    }
    if (!visible && !LocationPill.open) return
    val apps = LocationPill.recent(ctx)
    val sensors = listOfNotNull(if (LocationPill.camera) "Kamera" to Settings.ACTION_PRIVACY_SETTINGS else null,
        if (LocationPill.mic) "Mikrofon" to Settings.ACTION_PRIVACY_SETTINGS else null)
    if (apps.isEmpty() && sensors.isEmpty()) {
        LaunchedEffect(Unit) { LocationPill.open = false }
        return
    }
    fun go(intent: Intent) {
        LocationPill.open = false
        host.launch(intent)
    }
    Box(
        Modifier.fillMaxSize()
            .drawBehind { drawRect(Color.Black.copy(alpha = 0.25f * scrim.value)) }
            .clickable(remember { MutableInteractionSource() }, indication = null) { LocationPill.open = false },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.width(300.u), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Privasi", color = Color.White, fontSize = 17.us, fontFamily = Op.Body, fontWeight = FontWeight.Medium,
                modifier = Modifier.rise(0))
            Spacer(Modifier.height(14.u))
            sensors.forEach { (title, action) ->
                Row(Modifier.fillMaxWidth().rise(1).glass(RoundedCornerShape(26.u)).clickable { go(Intent(action)) }
                    .padding(horizontal = 16.u, vertical = 12.u), verticalAlignment = Alignment.CenterVertically) {
                    PrivacyDot(if (title == "Kamera") Icons.Rounded.Videocam else Icons.Rounded.Mic,
                        if (title == "Kamera") Color(0xFF34C759) else Color(0xFFFF9500))
                    Text("$title sedang dipakai", color = Color.White, fontSize = 15.us, fontFamily = Op.Body,
                        modifier = Modifier.padding(start = 12.u))
                }
                Spacer(Modifier.height(10.u))
            }
            apps.forEachIndexed { i, p ->
                key(p) {
                    val icon = remember(p) { runCatching { ctx.packageManager.getApplicationIcon(p).toBitmap(96, 96).asImageBitmap() }.getOrNull() }
                    Row(
                        Modifier.fillMaxWidth().rise(i + 1).glass(RoundedCornerShape(26.u))
                            .clickable { go(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", p, null))) }
                            .padding(horizontal = 16.u, vertical = 12.u),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (icon != null) Image(icon, null, Modifier.size(38.u))
                        Column(Modifier.weight(1f).padding(horizontal = 12.u)) {
                            Text(label(ctx, p), color = Color.White, fontSize = 15.us, fontFamily = Op.Body, maxLines = 1)
                            Text("Punya izin lokasi, baru dibuka", color = Color.White.copy(alpha = 0.7f), fontSize = 12.us, fontFamily = Op.Body, maxLines = 1)
                        }
                        Icon(Icons.Rounded.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(20.u))
                    }
                    Spacer(Modifier.height(10.u))
                }
            }
            Box(
                Modifier.fillMaxWidth().rise(apps.size + 1).glass(RoundedCornerShape(26.u))
                    .clickable { go(Intent(Settings.ACTION_PRIVACY_SETTINGS)) }.padding(14.u),
                contentAlignment = Alignment.Center,
            ) { Text("Pengaturan privasi", color = Color.White, fontSize = 14.us, fontFamily = Op.Body) }
        }
    }
}
