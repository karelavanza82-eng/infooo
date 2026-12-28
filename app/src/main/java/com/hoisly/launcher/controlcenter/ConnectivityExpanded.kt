package com.hoisly.launcher.controlcenter

import com.hoisly.launcher.ui.shape.IosShape
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow

/** Whether the expanded connectivity view (the big tile of the connectivity block) is open. */
class ConnectivityExpandState {
    var open by mutableStateOf(false)
    fun show() { open = true }
    fun close() { open = false }
}

val LocalConnectivityExpand = staticCompositionLocalOf<ConnectivityExpandState?> { null }

private fun vpnConnected(ctx: Context): Boolean = runCatching {
    val cm = ctx.getSystemService(ConnectivityManager::class.java)
    val caps = cm.getNetworkCapabilities(cm.activeNetwork)
    caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
}.getOrDefault(false)

/**
 * The big connectivity tile of the reference video (long-press the connectivity block): Airplane Mode as a wide pill,
 * Wi-Fi + Quick Share and Mobile Data + Bluetooth as big squares, then Personal Hotspot, VPN and NFC as wide pills.
 * Every control is the real tile (same state, same switch); long-press still opens that tile's own zoom.
 */
@Composable
fun ConnectivityExpandedOverlay(state: ConnectivityExpandState, states: Map<String, TileUi>, tiles: TileRepository, host: ShadeService) {
    if (!state.open) return
    val ctx = LocalContext.current
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, spring(dampingRatio = 0.84f, stiffness = 400f)) }
    val click: (String) -> Unit = { id -> tiles.byId(id)?.let { tiles.click(it, host) } }
    val long: (String) -> Unit = { id -> tiles.byId(id)?.longClick(host) }

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
            .background(Color.Black.copy(alpha = 0.32f))
            .pointerInput(Unit) { detectTapGestures { state.close() } },
    ) {
        ConnectivityBigColumn(
            states, tiles, host,
            Modifier.align(Alignment.TopCenter).padding(top = 92.u).width(CC_CONTENT_W.u)
                .graphicsLayer {
                    val s = 0.95f + 0.05f * progress.value
                    scaleX = s; scaleY = s
                },
        )
    }
}

/**
 * The connectivity layout of the reference photo: Airplane Mode pill, Wi-Fi + Quick Share squares, Cellular Data +
 * Bluetooth squares, then Personal Hotspot, VPN and NFC pills. Used by the connectivity PAGE and by the long-press view.
 */
@Composable
internal fun ConnectivityBigColumn(states: Map<String, TileUi>, tiles: TileRepository, host: ShadeService, modifier: Modifier) {
    val ctx = LocalContext.current
    val click: (String) -> Unit = { id -> tiles.byId(id)?.let { tiles.click(it, host) } }
    val long: (String) -> Unit = { id -> tiles.byId(id)?.longClick(host) }
    run {
        Column(
            modifier,
            verticalArrangement = Arrangement.spacedBy(12.u),
        ) {
            states["airplane"]?.let { IosPill(it, { click("airplane") }, { long("airplane") }, Modifier.width(CC_CONTENT_W.u).height(56.u), keepBox = true) }
            Row(horizontalArrangement = Arrangement.spacedBy(15.u)) {
                BigConnTile(states["wifi"], "Wi-Fi", Icons.Rounded.Wifi, { click("wifi") }, { long("wifi") })
                BigConnTile(states["quickshare"], "Quick Share", Icons.Rounded.Share, { click("quickshare") }, { long("quickshare") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(15.u)) {
                BigConnTile(states["cell"], "Mobile Data", Icons.Rounded.SignalCellularAlt, { click("cell") }, { long("cell") })
                BigConnTile(states["bt"], "Bluetooth", Icons.Rounded.Bluetooth, { click("bt") }, { long("bt") })
            }
            states["hotspot"]?.let { IosPill(it, { click("hotspot") }, { long("hotspot") }, Modifier.width(CC_CONTENT_W.u).height(56.u), keepBox = true) }
            val vpn = vpnConnected(ctx)
            val openVpn = { host.launch(settingsIntent(Settings.ACTION_VPN_SETTINGS)) }
            IosPill(TileUi("vpn", "VPN", Icons.Rounded.VpnKey, vpn, detail = if (vpn) "Connected" else "Not Connected"), openVpn, openVpn, Modifier.width(CC_CONTENT_W.u).height(56.u), keepBox = true)
            val nfc = states["nfc"]
            Box(Modifier.graphicsLayer { alpha = if (nfc == null) 0.5f else 1f }) {
                IosPill(
                    nfc ?: TileUi("nfc", "NFC", Icons.Rounded.Nfc, false, detail = "Unavailable"),
                    { if (nfc != null) click("nfc") }, { if (nfc != null) long("nfc") }, Modifier.width(CC_CONTENT_W.u).height(56.u), keepBox = true,
                )
            }
        }
    }
}

/** 138 x 120 square of the expanded view: round badge top-left, name and state bottom-left. Only the badge is coloured when on. */
@Composable
private fun BigConnTile(ui: TileUi?, fallbackLabel: String, fallbackIcon: ImageVector, onClick: () -> Unit, onLong: () -> Unit) {
    val on = ui != null && ui.active && !ui.stateless
    val ink = Color.White
    GlassButton(
        Modifier.width(138.u).height(120.u), IosShape(30.u), G.fill, onClick, onLong,
        zoom = ui?.let { TileZoomSpec(it, onClick, onLong) },
    ) {
        Box(Modifier.fillMaxSize().padding(14.u)) {
            Box(
                Modifier.align(Alignment.TopStart).size(40.u).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (ui != null) tileIcon(ui) else fallbackIcon, null,
                    tint = if (on && ui != null) connAccent(ui.id) else Color.White, modifier = Modifier.size(22.u),
                )
            }
            Column(Modifier.align(Alignment.BottomStart)) {
                Text(ui?.label ?: fallbackLabel, color = ink, fontSize = 14.us, fontFamily = Op.Body, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    ui?.detail ?: if (ui == null) "Unavailable" else if (on) "On" else "Off",
                    color = ink.copy(alpha = 0.6f), fontSize = 12.us, fontFamily = Op.Body, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
