package com.hoisly.launcher.controlcenter

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
    private var pkg by mutableStateOf<String?>(null)
    private var seenAt = 0L
    var open by mutableStateOf(false)

    private fun granted(ctx: Context, p: String) =
        ctx.packageManager.checkPermission(Manifest.permission.ACCESS_COARSE_LOCATION, p) == PackageManager.PERMISSION_GRANTED

    fun onApp(ctx: Context, p: String) {
        if (p == ctx.packageName || ctx.packageManager.getLaunchIntentForPackage(p) == null || !granted(ctx, p)) return
        pkg = p
        seenAt = SystemClock.elapsedRealtime()
    }

    fun current(ctx: Context): String? {
        val p = pkg ?: return null
        val lm = ctx.getSystemService(LocationManager::class.java) ?: return null
        val fresh = SystemClock.elapsedRealtime() - seenAt < KEEP_MS
        return p.takeIf { fresh && LocationManagerCompat.isLocationEnabled(lm) && granted(ctx, p) }
    }
}

private fun label(ctx: Context, p: String): String = runCatching {
    ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(p, 0)).toString()
}.getOrDefault(p)

@Composable
private fun LocationDot() {
    Box(Modifier.size(20.u).clip(CircleShape).background(Color(0xFF0A84FF)), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.NearMe, null, tint = Color.White, modifier = Modifier.size(13.u))
    }
}

/** Tanpa kotak, tanpa latar, tanpa efek sentuh: hanya titik biru, nama aplikasi, dan panah. */
@Composable
internal fun LocationPillChip(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val p = LocationPill.current(ctx) ?: return
    val name = remember(p) { label(ctx, p) }
    Row(
        modifier.size(200.u, 24.u)
            .clickable(remember { MutableInteractionSource() }, indication = null) { LocationPill.open = true },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LocationDot()
        Text(name, color = Color.White, fontSize = 14.us, fontFamily = Op.Body, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 7.u).widthIn(max = 140.u))
        Icon(Icons.Rounded.KeyboardArrowRight, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(18.u))
    }
}

@Composable
internal fun LocationPrivacyOverlay(host: ShadeService) {
    if (!LocationPill.open) return
    val ctx = LocalContext.current
    val p = LocationPill.current(ctx)
    if (p == null) {
        LaunchedEffect(Unit) { LocationPill.open = false }
        return
    }
    val icon = remember(p) { runCatching { ctx.packageManager.getApplicationIcon(p).toBitmap(96, 96).asImageBitmap() }.getOrNull() }
    fun go(intent: Intent) {
        LocationPill.open = false
        host.launch(intent)
    }
    Box(
        Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null) { LocationPill.open = false },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.width(300.u), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Privasi", color = Color.White, fontSize = 17.us, fontFamily = Op.Body, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(14.u))
            Row(
                Modifier.fillMaxWidth().glass(RoundedCornerShape(26.u))
                    .clickable { go(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", p, null))) }
                    .padding(16.u),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) Image(icon, null, Modifier.size(38.u))
                Column(Modifier.weight(1f).padding(horizontal = 12.u)) {
                    Text(label(ctx, p), color = Color.White, fontSize = 15.us, fontFamily = Op.Body, maxLines = 1)
                    Text("Punya izin lokasi, baru dibuka", color = Color.White.copy(alpha = 0.7f), fontSize = 12.us, fontFamily = Op.Body)
                }
                Icon(Icons.Rounded.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(20.u))
            }
            Spacer(Modifier.height(10.u))
            Box(
                Modifier.fillMaxWidth().glass(RoundedCornerShape(26.u))
                    .clickable { go(Intent(Settings.ACTION_PRIVACY_SETTINGS)) }.padding(14.u),
                contentAlignment = Alignment.Center,
            ) { Text("Pengaturan privasi", color = Color.White, fontSize = 14.us, fontFamily = Op.Body) }
        }
    }
}
