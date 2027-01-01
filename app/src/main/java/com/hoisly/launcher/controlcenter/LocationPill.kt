package com.hoisly.launcher.controlcenter

import com.hoisly.launcher.statusbar.usesRealMic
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.PanTool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

    /** Hasil baca AppOps lewat Shizuku; null = tidak tersedia, pakai perkiraan. */
    var scanned by mutableStateOf<List<PrivacyUse>?>(null)

    /** Semua aplikasi beserta SEMUA tipe yang dipakainya. Yang sedang berjalan paling atas. */
    fun uses(ctx: Context): List<PrivacyUse> {
        val locationOn = ctx.getSystemService(LocationManager::class.java)
            ?.let { LocationManagerCompat.isLocationEnabled(it) } == true
        val map = LinkedHashMap<String, PrivacyUse>()
        fun add(u: PrivacyUse) {
            // Paket tanpa ikon launcher digabung jadi "Layanan Sistem".
            val pkg = if (u.pkg.isNotEmpty() && ctx.packageManager.getLaunchIntentForPackage(u.pkg) != null) u.pkg else ""
            val old = map[pkg]
            map[pkg] = if (old == null) u.copy(pkg = pkg) else PrivacyUse(
                pkg, merge(old.camera, u.camera), merge(old.mic, u.mic), merge(old.location, u.location))
        }
        val real = scanned
        // Ikon mikrofon hanya kalau mikrofon fisik benar-benar sedang dipakai (bukan riwayat / suara internal).
        if (real != null) real.forEach { add((if (locationOn) it else it.copy(location = null)).copy(mic = if (mic) it.mic else null)) }
        else recent(ctx).forEach { add(PrivacyUse(it, location = false)) }
        // Sensor aktif tapi pemiliknya belum diketahui: anggap aplikasi terakhir di depan.
        if (camera && map.values.none { it.camera == true }) add(PrivacyUse(lastApp.orEmpty(), camera = true))
        if (mic && map.values.none { it.mic == true }) add(PrivacyUse(lastApp.orEmpty(), mic = true))
        return map.values.filter { it.camera != null || it.mic != null || it.location != null }
            .sortedByDescending { it.camera == true || it.mic == true || it.location == true }
    }

    private fun merge(a: Boolean?, b: Boolean?): Boolean? = if (a == null) b else if (b == null) a else a || b
}

/** Tiap tipe: true = sedang berjalan, false = baru saja, null = tidak dipakai. */
internal data class PrivacyUse(val pkg: String, val camera: Boolean? = null, val mic: Boolean? = null, val location: Boolean? = null)

private val PKG_LINE = Regex("""^\s*Package (\S+):\s*$""")
private val OP_LINE = Regex("""^\s*([A-Z0-9_]+) \(""")
private val AGO = Regex("""\(-((?:\d+d)?(?:\d+h)?(?:(\d+)m(?!s))?(?:\d+s)?(?:\d+ms)?)\)""")

/** Membaca keluaran `dumpsys appops`. Akses lebih dari 5 menit lalu diabaikan. */
internal fun parseAppOps(out: String): List<PrivacyUse> {
    val map = LinkedHashMap<String, PrivacyUse>()
    var pkg: String? = null
    var op: String? = null
    fun mark(running: Boolean) {
        val name = pkg ?: return
        val u = map[name] ?: PrivacyUse(name)
        fun v(old: Boolean?) = old == true || running
        map[name] = when (op) {
            "CAMERA" -> u.copy(camera = v(u.camera))
            "RECORD_AUDIO" -> u.copy(mic = v(u.mic))
            "FINE_LOCATION", "COARSE_LOCATION" -> u.copy(location = v(u.location))
            else -> return
        }
    }
    for (line in out.lineSequence()) {
        val head = PKG_LINE.find(line)
        if (head != null) { pkg = head.groupValues[1]; op = null; continue }
        if (line.trimStart().startsWith("Uid ")) { pkg = null; op = null; continue }
        val o = OP_LINE.find(line)
        if (o != null) { op = o.groupValues[1]; continue }
        if (op == null) continue
        if ("Running start at" in line) mark(true)
        else if ("Access:" in line) {
            val ago = AGO.find(line) ?: continue
            val span = ago.groupValues[1]
            val old = 'd' in span || 'h' in span || (ago.groupValues[2].toIntOrNull() ?: 0) >= 5
            if (!old) mark(false)
        }
    }
    return map.values.toList()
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
                mic = configs.any { it.usesRealMic() }
            }
        }
        runCatching { cm.registerAvailabilityCallback(cameraCallback, main) }
        runCatching {
            mic = am.activeRecordingConfigurations.any { it.usesRealMic() }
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

/** Tanpa kotak: semua ikon tipe yang aktif, nama aplikasi "dan N lainnya", dan panah. */
@Composable
internal fun LocationPillChip(modifier: Modifier = Modifier, shown: () -> Boolean = { true }) {
    val ctx = LocalContext.current
    sensorsInUse()
    // Hanya membaca saat Control Center terlihat, supaya tidak boros baterai.
    LaunchedEffect(Unit) {
        while (true) {
            if (shown()) {
                val out = Shell.output("dumpsys appops")
                LocationPill.scanned = out?.let { withContext(Dispatchers.Default) { parseAppOps(it) } }
            }
            delay(2000L)
        }
    }
    val uses = LocationPill.uses(ctx)
    if (uses.isEmpty()) return
    val first = uses.first().pkg
    val name = if (first.isEmpty()) "Layanan Sistem" else label(ctx, first)
    Row(
        modifier.size(250.u, 24.u)
            .clickable(remember { MutableInteractionSource() }, indication = null) { LocationPill.open = true },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.u)) {
            if (uses.any { it.camera != null }) PrivacyDot(Icons.Rounded.Videocam, Color(0xFF34C759))
            if (uses.any { it.mic != null }) PrivacyDot(Icons.Rounded.Mic, Color(0xFFFF9500))
            if (uses.any { it.location != null }) PrivacyDot(Icons.Rounded.NearMe, Color(0xFF0A84FF))
        }
        Text(name, color = Color.White, fontSize = 14.us, fontFamily = Op.Body, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 7.u).weight(1f, fill = false))
        if (uses.size > 1) Text(" dan ${uses.size - 1} lainnya", color = Color.White, fontSize = 14.us,
            fontFamily = Op.Body, fontWeight = FontWeight.Medium, maxLines = 1)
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
    val uses = LocationPill.uses(ctx)
    if (uses.isEmpty()) {
        LaunchedEffect(Unit) { LocationPill.open = false }
        return
    }
    fun go(intent: Intent) {
        LocationPill.open = false
        host.launch(intent)
    }
    val line = Color.White.copy(alpha = 0.18f)
    Box(
        Modifier.fillMaxSize()
            .drawBehind { drawRect(Color.Black.copy(alpha = 0.45f * scrim.value)) }
            .clickable(remember { MutableInteractionSource() }, indication = null) { LocationPill.open = false },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.padding(top = 90.u).width(320.u).verticalScroll(rememberScrollState())) {
            Row(Modifier.rise(0).padding(bottom = 12.u), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PanTool, null, tint = Color.White, modifier = Modifier.size(18.u))
                Text("Privasi", color = Color.White, fontSize = 17.us, fontFamily = Op.Body, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 10.u))
            }
            uses.forEachIndexed { i, use ->
                key(use.pkg) {
                    val p = use.pkg
                    val icon = remember(p) {
                        runCatching { ctx.packageManager.getApplicationIcon(p.ifEmpty { "com.android.settings" }).toBitmap(96, 96).asImageBitmap() }.getOrNull()
                    }
                    Column(Modifier.fillMaxWidth().rise(i + 1)) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(line))
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    go(if (p.isEmpty()) Intent(Settings.ACTION_PRIVACY_SETTINGS)
                                    else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", p, null)))
                                }
                                .padding(vertical = 14.u),
                        ) {
                            Row(Modifier.width(150.u), verticalAlignment = Alignment.CenterVertically) {
                                if (icon != null) Image(icon, null, Modifier.size(28.u).clip(RoundedCornerShape(7.u)))
                                Text(if (p.isEmpty()) "Layanan Sistem" else label(ctx, p), color = Color.White, fontSize = 15.us,
                                    fontFamily = Op.Body, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 10.u))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.u)) {
                                use.camera?.let { PrivacyLine(Icons.Rounded.Videocam, Color(0xFF34C759), "Kamera", it) }
                                use.mic?.let { PrivacyLine(Icons.Rounded.Mic, Color(0xFFFF9500), "Mikrofon", it) }
                                use.location?.let { PrivacyLine(Icons.Rounded.NearMe, Color(0xFF0A84FF), "Lokasi", it) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyLine(icon: ImageVector, color: Color, title: String, running: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PrivacyDot(icon, color)
        Text(if (running) title else "$title, baru saja", color = Color.White.copy(alpha = 0.65f), fontSize = 13.us,
            fontFamily = Op.Body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.u))
    }
}
