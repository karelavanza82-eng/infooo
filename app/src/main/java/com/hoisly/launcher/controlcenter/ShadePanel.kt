package com.hoisly.launcher.controlcenter

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Date
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.glass.WallpaperBlur

private fun frac(v: Float, start: Float, end: Float) = ((v - start) / (end - start)).coerceIn(0f, 1f)

/** Content margins taken from the reference: 34 on the left, the page rail on the right. */
private const val LEFT = 34f
private const val CONTENT_W = 291f

/** Height of the portrait main page in reference dp: media, connectivity, 5 wide tiles, 4 rows of round ones. */
private const val MAIN_DESIGN_HEIGHT = 830f

/** Height of the iOS layout in reference dp (tiles end at 663). */
private const val IOS_DESIGN_HEIGHT = 690f

/**
 * The whole shade, laid out like the reference control center. One stage: pulling the shade
 * down opens it fully. Three pages, switched from the rail on the right edge:
 * heart = the main layout, music = players, antenna = connectivity.
 */
@Composable
fun ShadePanel(controller: ShadeController, tiles: TileRepository, host: ShadeService, blurEnabled: Boolean) {
    val ctx = LocalContext.current
    val config = LocalConfiguration.current
    val palette = remember(config.uiMode, config.hashCode()) { ShadePalette.from(ctx) }
    val states by tiles.state.collectAsState()
    val placed by tiles.placed.collectAsState()
    val tileSizes by TileLayoutStore.sizes(ctx).collectAsState()
    val media by MediaRepo.items.collectAsState()
    ControlCenterPreferences.init(ctx)
    val ccPrefs by ControlCenterPreferences.state.collectAsState()
    var page by remember { mutableIntStateOf(0) }
    val sidePager = rememberPagerState(initialPage = 1, pageCount = { 2 })
    val shadeScope = rememberCoroutineScope()
    val closed by remember(controller) { derivedStateOf { controller.expansion.value == 0f } }
    LaunchedEffect(closed) {
        if (closed) {
            page = 0
            sidePager.scrollToPage(1)
        }
    }

    // Only used when the system cannot blur the live content behind the shade: then the blurred wallpaper stands in.
    val glassSource by produceState<GlassSource?>(initialValue = null, ctx, blurEnabled) {
        value = if (blurEnabled) null else try {
            val sharp = WallpaperBlur.loadPreview(ctx)
            WallpaperBlur.load(ctx, sharp)
        } catch (_: Throwable) {
            null
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        // The original 360dp reference is based on portrait width. In landscape, using maxWidth
        // makes every fixed control several times too large; scale from the short screen edge.
        val unit = if (landscape) {
            minOf(maxWidth.value / 568f, maxHeight.value / 360f)
        } else {
            // Five wide tiles + sixteen round slots need ~830 reference dp: shrink on short screens.
            minOf(maxWidth.value / 360f, maxHeight.value / (if (ccPrefs.layout == CcLayout.Ios) IOS_DESIGN_HEIGHT else MAIN_DESIGN_HEIGHT))
        }
        val panelMaxStage = if (landscape) 2f else 1f
        CompositionLocalProvider(
            LocalUnit provides unit,
            LocalPalette provides palette,
            // The shade is frosted glass over the live blur of whatever is behind it: no Liquid lens here.
            LocalCcFrost provides true,
            LocalGlassSource provides null,
            LocalTileSizes provides tileSizes,
        ) {
            val pxPerU = with(LocalDensity.current) { 1.u.toPx() }
            // Darkness of the backdrop, set by the user (0 = clear .. 85% = dark). The glass on top
            // stays see-through at every value: only the dim behind it changes.
            val scrimAlpha = ccPrefs.backgroundDim

            // Page 0 is the notification shade; a rightward swipe from Control Center reveals it.
            HorizontalPager(
                state = sidePager,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = true,
                key = { it },
            ) { side ->
                if (side == 0) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B0C).copy(alpha = scrimAlpha))) {
                        NotificationPage(host, onClose = { shadeScope.launch { sidePager.animateScrollToPage(1) } }, modifier = Modifier.fillMaxSize())
                    }
                } else {
                    Box(Modifier.fillMaxSize()) {
                        val backdrop = glassSource
                        if (!blurEnabled && backdrop != null) {
                            Image(
                                backdrop.image, null, contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().graphicsLayer {
                                    val expansion = controller.expansion.value.coerceIn(0f, 2f)
                                    alpha = if (landscape) frac(expansion, 1.0f, 1.45f) else frac(expansion, 0f, 0.4f)
                                },
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val expansion = controller.expansion.value.coerceIn(0f, 2f)
                                    val scrimProgress = if (landscape) frac(expansion, 1.0f, 1.45f) else frac(expansion, 0f, 0.4f)
                                    alpha = scrimProgress * scrimAlpha
                                }
                                .background(Color(0xFF0B0B0C))
                                .panelDrag(controller, panelMaxStage)
                                .tapToClose(controller),
                        )

                        Box(
                            Modifier
                                .fillMaxSize()
                                .panelDrag(controller, panelMaxStage)
                                .tapToClose(controller)
                                .graphicsLayer {
                                    val o = controller.expansion.value.coerceIn(0f, 2f)
                                    val landscapeStage = config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                                    val progress = if (landscapeStage) frac(o, 1f, 2f) else frac(o, 0f, 1f)
                                    alpha = if (landscapeStage) progress else frac(progress, 0.05f, 0.6f)
                                    translationY = -(1f - progress) * 48f * pxPerU + ccPrefs.offsetY * pxPerU
                                    translationX = ccPrefs.offsetX * pxPerU
                                    scaleX = (0.94f + 0.06f * progress) * ccPrefs.scale
                                    scaleY = (0.94f + 0.06f * progress) * ccPrefs.scale
                                    transformOrigin = TransformOrigin(0.5f, 0f)
                                },
                        ) {
                            Box(
                                if (landscape) Modifier.fillMaxSize()
                                else Modifier.align(Alignment.TopCenter).width(360.u).fillMaxHeight(),
                            ) {
                                Crossfade(targetState = page, label = "page") { pg ->
                                    when (pg) {
                                        0 -> MainPage(states, placed, media, tiles, host, ccPrefs.layout)
                                        1 -> MusicPage(media, host)
                                        2 -> ConnectivityPage(states, tiles, host)
                                        else -> ControlCenterSettingsPage(ccPrefs, ctx)
                                    }
                                }
                                PageRail(page) { page = it }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Notification side of the shade, matching the iOS rightward-swipe interaction. */
@Composable
private fun NotificationPage(host: ShadeService, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val notifications by NotifListener.items.collectAsState()
    var openMenuKey by remember { mutableStateOf<String?>(null) }
    Column(modifier.padding(start = 18.u, end = 18.u, top = 36.u, bottom = 24.u)) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 14.u).pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(onVerticalDrag = { change, drag ->
                    total += drag
                    if (total < -64.dp.toPx()) { change.consume(); onClose(); total = 0f }
                }, onDragEnd = { total = 0f }, onDragCancel = { total = 0f })
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Notifications", color = Color.White, fontSize = 24.us, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                "Clear all",
                color = Color.White.copy(alpha = if (notifications.isEmpty()) 0.35f else 0.85f),
                fontSize = 13.us,
                modifier = Modifier.clickable(enabled = notifications.isNotEmpty()) {
                    NotifListener.instance?.dismissAll()
                    openMenuKey = null
                },
            )
        }
        if (notifications.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No notifications", color = Color.White.copy(alpha = 0.65f), fontSize = 15.us)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.u),
            ) {
                items(notifications, key = { it.key }) { item ->
                    NotificationCard(
                        item = item,
                        onOpen = { host.sendPendingIntent(it.contentIntent) },
                        onDismiss = { NotifListener.instance?.dismiss(it) },
                        onAction = { n, index ->
                            val action = n.actions.getOrNull(index)
                            if (action?.remoteInputs?.isNotEmpty() == true) host.openReply(n.key, index)
                            else host.sendPendingIntent(action?.actionIntent)
                        },
                        onSnooze = { NotifListener.instance?.snooze(it, 60L * 60L * 1000L) },
                        onSettings = {
                            host.launch(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, it.pkg),
                            )
                        },
                        menuOpen = openMenuKey == item.key,
                        onMenuOpenChange = { openMenuKey = if (it) item.key else null },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Live layout and translucency controls. Values persist immediately. */
@Composable
private fun ControlCenterSettingsPage(value: ControlCenterPreferences, context: android.content.Context) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 38.u, end = 38.u, top = 56.u, bottom = 24.u),
        verticalArrangement = Arrangement.spacedBy(10.u),
    ) {
        Text("Control Center", color = Color.White, fontSize = 22.us, fontWeight = FontWeight.SemiBold)
        Text("Size · ${(value.scale * 100).toInt()}%", color = Color.White.copy(alpha = 0.85f), fontSize = 13.us)
        Slider(value.scale, { v -> ControlCenterPreferences.update(context) { it.copy(scale = v) } }, valueRange = 0.75f..1.2f)
        Text("Horizontal position · ${value.offsetX.toInt()} dp", color = Color.White.copy(alpha = 0.85f), fontSize = 13.us)
        Slider(value.offsetX, { v -> ControlCenterPreferences.update(context) { it.copy(offsetX = v) } }, valueRange = -48f..48f)
        Text("Vertical position · ${value.offsetY.toInt()} dp", color = Color.White.copy(alpha = 0.85f), fontSize = 13.us)
        Slider(value.offsetY, { v -> ControlCenterPreferences.update(context) { it.copy(offsetY = v) } }, valueRange = -48f..48f)
        Text("Gelap latar · ${(value.backgroundDim * 100).toInt()}% (kaca tetap transparan)", color = Color.White.copy(alpha = 0.85f), fontSize = 13.us)
        Slider(
            value.backgroundDim,
            { v -> ControlCenterPreferences.update(context) { it.copy(backgroundDim = v) } },
            valueRange = 0f..ControlCenterPreferences.MAX_DIM,
        )
        Text("Layout (iOS, atau musik di atas / tengah / bawah)", color = Color.White.copy(alpha = 0.85f), fontSize = 13.us)
        Row(horizontalArrangement = Arrangement.spacedBy(8.u)) {
            listOf(CcLayout.Ios to "iOS", CcLayout.MusicTop to "Atas", CcLayout.MusicMiddle to "Tengah", CcLayout.MusicBottom to "Bawah").forEach { (option, label) ->
                val selected = value.layout == option
                Text(
                    label,
                    color = if (selected) G.ink else Color.White,
                    fontSize = 13.us,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) Color.White.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.18f))
                        .clickable { ControlCenterPreferences.update(context) { it.copy(layout = option) } }
                        .padding(horizontal = 16.u, vertical = 8.u),
                )
            }
        }
        Text("Mulai swipe dari ${value.triggerTop.toInt()} dp di bawah tepi atas", color = Color.White.copy(alpha = 0.85f), fontSize = 13.us)
        Slider(value.triggerTop, { v -> ControlCenterPreferences.update(context) { it.copy(triggerTop = v) } }, valueRange = 0f..300f)
        Text("Changes are saved automatically", color = Color.White.copy(alpha = 0.55f), fontSize = 11.us)
        Text(
            "Reset",
            color = Color.White,
            fontSize = 14.us,
            modifier = Modifier.clip(RoundedCornerShape(50)).clickable { ControlCenterPreferences.reset(context) }.padding(horizontal = 16.u, vertical = 9.u),
        )
    }
}

// region pages

@Composable
private fun MainPage(
    states: Map<String, TileUi>,
    placed: PlacedTiles,
    media: List<MediaItem>,
    tiles: TileRepository,
    host: ShadeService,
    layout: CcLayout,
) {
    if (LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
        LandscapeMainPage(states, placed, media, tiles, host)
        return
    }
    if (layout == CcLayout.Ios) {
        IosMainPage(states, media, tiles, host)
        return
    }
    Box(Modifier.fillMaxSize()) {
        // Status indicators (carrier, signal and battery) belong to the dedicated status-bar
        // overlay, never inside Control Center. This avoids duplicated Indosat/battery labels.

        val wide = placed.highlight.take(TileLayoutStore.MAX_HIGHLIGHT)
        val wideHeight = if (wide.isEmpty()) 0f else ((wide.size + 1) / 2) * 60f + 6f
        val gridCount = placed.grid.size.coerceAtMost(TileLayoutStore.MAX_GRID)
        val gridHeight = (gridCount / 4 + 1) * 68f

        // Blocks are stacked top to bottom in the order the chosen layout asks for. MusicTop gives
        // exactly the original positions (music 47, controls 200, wide tiles 353).
        val order = when (layout) {
            CcLayout.MusicTop, CcLayout.Ios -> listOf(Block.Music, Block.Controls, Block.Wide, Block.Grid)
            CcLayout.MusicMiddle -> listOf(Block.Controls, Block.Wide, Block.Music, Block.Grid)
            CcLayout.MusicBottom -> listOf(Block.Controls, Block.Wide, Block.Grid, Block.Music)
        }
        var y = 47f
        order.forEach { block ->
            when (block) {
                Block.Music -> {
                    // Music card (swipe sideways when more than one player is active).
                    if (media.size > 1) {
                        val pager = rememberPagerState { media.size }
                        HorizontalPager(
                            state = pager, modifier = Modifier.at(LEFT, y, CONTENT_W, 139f), pageSpacing = 10.u,
                            key = { media[it].token.hashCode() },
                        ) { i -> IosMediaCard(media[i], host, Modifier.fillMaxSize()) }
                    } else {
                        IosMediaCard(media.firstOrNull(), host, Modifier.at(LEFT, y, CONTENT_W, 139f))
                    }
                    y += 139f + 14f
                }
                Block.Controls -> {
                    ConnectivityBlock(states, tiles, host, Modifier.at(LEFT, y, 138f, 138f))
                    Sliders(brightnessModifier = Modifier.at(187f, y, 62f, 138f), volumeModifier = Modifier.at(263f, y, 62f, 138f))
                    y += 138f + 15f
                }
                Block.Wide -> {
                    // Up to five wide tiles: two per row, a lone last one spans the full width.
                    val top = y
                    wide.forEachIndexed { i, t ->
                        val s = states[t.id] ?: return@forEachIndexed
                        val full = i == wide.lastIndex && i % 2 == 0
                        val x = if (full || i % 2 == 0) LEFT else 187f
                        val w = if (full) CONTENT_W else 138f
                        WidePill(s, { tiles.click(t, host) }, { t.longClick(host) }, Modifier.at(x, top + (i / 2) * 60f, w, 54f))
                    }
                    y += wideHeight
                }
                Block.Grid -> {
                    TileGrid(placed.grid, states, tiles, host, y)
                    y += gridHeight + 6f
                }
            }
        }
    }
}

/** Blocks of the portrait main page, see [CcLayout]. */
private enum class Block { Music, Controls, Wide, Grid }

@Composable
private fun LandscapeMainPage(
    states: Map<String, TileUi>,
    placed: PlacedTiles,
    media: List<MediaItem>,
    tiles: TileRepository,
    host: ShadeService,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.width(568.u).height(360.u)) {
            // The player gets a fixed, compact column; controls use the remaining horizontal space.
            IosMediaCard(media.firstOrNull(), host, Modifier.at(0f, 100f, 230f, 150f))
            ConnectivityBlock(states, tiles, host, Modifier.at(242f, 12f, 138f, 138f))
            Sliders(
                brightnessModifier = Modifier.at(390f, 12f, 62f, 138f),
                volumeModifier = Modifier.at(466f, 12f, 62f, 138f),
            )
            placed.highlight.getOrNull(0)?.let { tile ->
                states[tile.id]?.let { ui ->
                    WidePill(ui, { tiles.click(tile, host) }, { tile.longClick(host) }, Modifier.at(242f, 165f, 138f, 58f))
                }
            }
            placed.highlight.getOrNull(1)?.let { tile ->
                states[tile.id]?.let { ui ->
                    WidePill(ui, { tiles.click(tile, host) }, { tile.longClick(host) }, Modifier.at(390f, 165f, 138f, 58f))
                }
            }
            LandscapeTileRow(placed.grid.take(4), states, tiles, host, 238f)
            LandscapeTileRow(placed.grid.drop(4).take(4), states, tiles, host, 302f)
        }
    }
}

@Composable
private fun LandscapeTileRow(
    row: List<Tile>,
    states: Map<String, TileUi>,
    tiles: TileRepository,
    host: ShadeService,
    y: Float,
) {
    Row(
        Modifier.offset(242.u, y.u).width(286.u).height(54.u),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        row.forEach { tile ->
            val ui = states[tile.id]
            if (ui != null) {
                GlassCircleTile(ui, 50.u, onClick = { tiles.click(tile, host) }, onLongClick = { tile.longClick(host) })
            }
        }
    }
}

@Composable
private fun TileRow(row: List<Tile>, states: Map<String, TileUi>, tiles: TileRepository, host: ShadeService, y: Float) {
    // Four 62dp circles spread across the 291dp content width.
    val step = (CONTENT_W - 62f) / 3f
    row.forEachIndexed { i, t ->
        val s = states[t.id] ?: return@forEachIndexed
        Box(Modifier.offset((LEFT + i * step).u, y.u)) {
            GlassCircleTile(s, 62.u, onClick = { tiles.click(t, host) }, onLongClick = { t.longClick(host) })
        }
    }
}

/** Up to fifteen round tiles in four columns, then the + tile that opens "Tambah shortcut". */
@Composable
private fun TileGrid(grid: List<Tile>, states: Map<String, TileUi>, tiles: TileRepository, host: ShadeService, top: Float) {
    val ctx = LocalContext.current
    val size = 60f
    val step = (CONTENT_W - size) / 3f
    val count = grid.size.coerceAtMost(TileLayoutStore.MAX_GRID)
    for (i in 0..count) {
        val x = LEFT + (i % 4) * step
        val y = top + (i / 4) * (size + 8f)
        Box(Modifier.offset(x.u, y.u)) {
            if (i < count) {
                val t = grid[i]
                states[t.id]?.let { GlassCircleTile(it, size.u, onClick = { tiles.click(t, host) }, onLongClick = { t.longClick(host) }) }
            } else {
                AddShortcutTile(size.u) { host.launch(AddShortcutActivity.intent(ctx)) }
            }
        }
    }
}

/** The + at the end of the grid: a dashed glass circle that opens the add-shortcut screen. */
@Composable
private fun AddShortcutTile(size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    GlassButton(Modifier.size(size), CircleShape, G.fill, onClick) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawCircle(
                    Color.White.copy(alpha = 0.85f),
                    radius = this.size.minDimension / 2f - 3.dp.toPx(),
                    style = Stroke(width = 1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 9f))),
                )
            },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Add, "Tambah shortcut", tint = Color.White, modifier = Modifier.size(size * 0.5f))
        }
    }
}

/** The 2x2 connectivity block: airplane, hotspot, a big Wi-Fi button and four small ones. */
@Composable
private fun ConnectivityBlock(states: Map<String, TileUi>, tiles: TileRepository, host: ShadeService, modifier: Modifier) {
    fun click(id: String) { tiles.byId(id)?.let { tiles.click(it, host) } }
    fun long(id: String) { tiles.byId(id)?.longClick(host) }

    Box(modifier.glass(RoundedCornerShape(36.u), G.fill, com.hoisly.launcher.ui.glass.GlassProfile.Panel)) {
        ConnectivityButton(
            states["airplane"], G.orange, 48.u, 25.u, { click("airplane") }, { long("airplane") },
            Modifier.offset(14.u, 14.u), icon = Icons.Rounded.AirplanemodeActive, iconRotate = 45f,
        )
        ConnectivityButton(
            states["hotspot"], G.green, 48.u, 27.u, { click("hotspot") }, { long("hotspot") },
            Modifier.offset(76.u, 14.u), icon = Icons.Rounded.WifiTethering,
        )
        ConnectivityButton(
            states["wifi"], G.blue, 50.u, 29.u, { click("wifi") }, { long("wifi") },
            Modifier.offset(13.u, 74.u), icon = Icons.Rounded.Wifi,
        )
        ConnectivityButton(
            states["cell"], G.green, 23.u, 14.u, { click("cell") }, { long("cell") },
            Modifier.offset(75.u, 75.u), icon = Icons.Rounded.SignalCellularAlt,
        )
        ConnectivityButton(
            states["bt"], G.blue, 23.u, 13.u, { click("bt") }, { long("bt") },
            Modifier.offset(103.u, 75.u), icon = Icons.Rounded.Bluetooth,
        )
        ConnectivityButton(
            states["datasaver"], G.blue, 23.u, 13.u, { click("datasaver") }, { long("datasaver") },
            Modifier.offset(75.u, 103.u), icon = Icons.Rounded.LinkOff,
        )
        // The globe opens Android's internet panel.
        GlassButton(
            Modifier.offset(103.u, 103.u).size(23.u), CircleShape, G.fillDeep,
            onClick = { host.launch(settingsIntent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) },
        ) {
            Icon(Icons.Rounded.Public, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(14.u))
        }
    }
}

@Composable
private fun MusicPage(media: List<MediaItem>, host: ShadeService) {
    Column(Modifier.offset(LEFT.u, 47.u).width(CONTENT_W.u)) {
        if (media.isEmpty()) {
            IosMediaCard(null, host, Modifier.fillMaxWidth().height(139.u))
        } else {
            media.take(3).forEach { m ->
                IosMediaCard(m, host, Modifier.fillMaxWidth().height(139.u))
                Spacer(Modifier.height(14.u))
            }
        }
    }
}

@Composable
private fun ConnectivityPage(states: Map<String, TileUi>, tiles: TileRepository, host: ShadeService) {
    val items = listOf(
        "wifi" to G.blue, "bt" to G.blue, "cell" to G.green, "airplane" to G.orange,
        "hotspot" to G.green, "nfc" to G.blue, "location" to G.blue, "datasaver" to G.blue,
    )
    val step = (CONTENT_W - 62f) / 3f
    Box(Modifier.fillMaxSize()) {
        items.forEachIndexed { i, (id, color) ->
            val s = states[id] ?: return@forEachIndexed
            val x = LEFT + (i % 4) * step
            val y = 47f + (i / 4) * 112f
            ConnectivityButton(
                s, color, 62.u, 29.u,
                onClick = { tiles.byId(id)?.let { tiles.click(it, host) } },
                onLongClick = { tiles.byId(id)?.longClick(host) },
                modifier = Modifier.offset(x.u, y.u),
                iconRotate = if (id == "airplane") 45f else 0f,
            )
            Text(
                s.label, color = Color.White, fontSize = 12.us, lineHeight = 14.us, fontFamily = Op.Body,
                textAlign = TextAlign.Center, maxLines = 2,
                modifier = Modifier.offset((x - 7f).u, (y + 67f).u).width(76.u),
            )
        }
    }
}

/** The three page icons down the right edge: favourites, music, connectivity. */
@Composable
private fun PageRail(page: Int, onPage: (Int) -> Unit) {
    val icons = listOf(Icons.Rounded.Favorite, Icons.Rounded.MusicNote, Icons.Rounded.CellTower, Icons.Rounded.Settings)
    val ys = listOf(256f, 306f, 354f, 402f)
    icons.forEachIndexed { i, icon ->
        Box(
            Modifier
                .offset(328.u, ys[i].u)
                .size(28.u)
                .clip(CircleShape)
                .clickable { onPage(i) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (page == i) Color.White else Color.White.copy(alpha = 0.42f), modifier = Modifier.size(if (i == 0) 17.u else 18.u))
        }
    }
}

// endregion

// region sliders

@Composable
private fun rememberTick(): Long {
    val now by produceState(0L) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1500)
        }
    }
    return now
}

/** Brightness (sun, yellow) and media volume (speaker, blue): semi-transparent fills on liquid-glass pills. */
@Composable
private fun Sliders(brightnessModifier: Modifier, volumeModifier: Modifier) {
    val ctx = LocalContext.current
    val tick = rememberTick()
    var bright by remember { mutableFloatStateOf(Brightness.read(ctx)) }
    var auto by remember { mutableStateOf(Brightness.isAuto(ctx)) }
    var vol by remember { mutableFloatStateOf(MediaVolume.read(ctx)) }
    var muted by remember { mutableStateOf(MediaVolume.isMuted(ctx)) }
    LaunchedEffect(tick) {
        bright = Brightness.read(ctx); auto = Brightness.isAuto(ctx)
        vol = MediaVolume.read(ctx); muted = MediaVolume.isMuted(ctx)
    }
    val pill = RoundedCornerShape(50)
    // trackColor is no longer passed: the Canvas no longer draws a solid background, so the
    // liquid-glass surface shows through the full pill. Only the fill overlay is drawn.

    VerticalSlider(
        value = bright,
        onValueChange = { bright = it; Brightness.write(ctx, it) },
        icon = Icons.Rounded.WbSunny,
        iconTint = G.yellow,
        onIconClick = { auto = !auto; Brightness.setAuto(ctx, auto) },
        modifier = brightnessModifier.glass(pill, G.fill, com.hoisly.launcher.ui.glass.GlassProfile.Button),
        fillColor = Color.White.copy(alpha = 0.55f), idleTint = Color.White.copy(alpha = 0.75f),
        heightU = 138f, iconDp = 28f,
    )
    VerticalSlider(
        value = if (muted) 0f else vol,
        onValueChange = { vol = it; muted = false; MediaVolume.write(ctx, it) },
        icon = if (muted || vol == 0f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
        iconTint = G.cyan,
        onIconClick = { MediaVolume.toggleMute(ctx); muted = MediaVolume.isMuted(ctx) },
        steps = MediaVolume.steps(ctx),
        modifier = volumeModifier.glass(pill, G.fill, com.hoisly.launcher.ui.glass.GlassProfile.Button),
        fillColor = Color.White.copy(alpha = 0.55f), idleTint = Color.White.copy(alpha = 0.75f),
        heightU = 138f, iconDp = 30f,
    )
}

// endregion

// region gestures

/** Closes the shade on a tap that no child handled. */
private fun Modifier.tapToClose(controller: ShadeController) = pointerInput(controller) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val up = waitForUpOrCancellation()
        if (up != null && (up.position - down.position).getDistance() < 20f) controller.close()
    }
}

/** Vertical drags on empty space: pull down opens, push up closes. Single stage. */
private fun Modifier.panelDrag(controller: ShadeController, maxStage: Float) = pointerInput(controller, maxStage) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        // A pull that starts while closed is capped at stage one. Only a fresh gesture
        // beginning from the status-bar-only stage can expand to the Control Center.
        val allowedStage = if (maxStage > 1f && controller.expansion.value >= 0.99f) 2f else 1f
        var started = false
        val slopChange = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
            change.consume()
            controller.dragBy(over, maxStage = allowedStage)
            started = true
        }
        if (slopChange != null || started) {
            verticalDrag(slopChange?.id ?: down.id) { change ->
                tracker.addPosition(change.uptimeMillis, change.position)
                controller.dragBy(change.position.y - change.previousPosition.y, maxStage = allowedStage)
                change.consume()
            }
            controller.settle(tracker.calculateVelocity().y, maxStage = allowedStage)
        }
    }
}

// endregion


// region iOS layout

/** Accent colour of a tile's glyph on its white (active) surface. */
private fun accentFor(id: String): Color = when (id) {
    "wifi", "bt" -> G.blue
    "cell", "hotspot" -> G.green
    "airplane" -> G.orange
    "dnd" -> G.purple
    "rotlock" -> Color(0xFFFF453A)
    "battery", "night" -> Color(0xFFFFB800)
    else -> G.ink
}

private fun iconFor(ui: TileUi): ImageVector = when (ui.id) {
    "hotspot" -> Icons.Rounded.LinkOff
    else -> IosIcons.forTile(ui.id) ?: ui.icon
}

/**
 * The layout of the reference screenshot (positions in reference dp, 360 wide): two columns of wide
 * tiles, a middle band with rotation lock / dark mode, the music card between two sliders and the
 * Do Not Disturb pill, then torch / airplane / Shazam and two more rows of wide tiles.
 */
@Composable
private fun IosMainPage(states: Map<String, TileUi>, media: List<MediaItem>, tiles: TileRepository, host: ShadeService) {
    val ctx = LocalContext.current
    val ids = IosSlots.ids
    val colL = LEFT
    val colR = 187f
    val rowA = 70f

    @Composable
    fun Wide(index: Int, x: Float, y: Float) {
        val tile = tiles.byId(ids[index]) ?: return
        val ui = states[tile.id] ?: return
        IosPill(ui, { tiles.click(tile, host) }, { tile.longClick(host) }, Modifier.at(x, y, 138f, 61f))
    }

    @Composable
    fun Round(index: Int, x: Float, y: Float) {
        val tile = tiles.byId(ids[index]) ?: return
        val ui = states[tile.id] ?: return
        IosCircle(ui, 61.u, { tiles.click(tile, host) }, { tile.longClick(host) }, Modifier.offset(x.u, y.u))
    }

    Box(Modifier.fillMaxSize()) {
        // Add / power, top corners (the status bar itself is Hoisly's own).
        TopIcon(Icons.Rounded.Add, "Atur Control Center", Modifier.offset(colL.u, 24.u)) {
            host.launch(Intent(ctx, TileEditActivity::class.java))
        }
        TopIcon(Icons.Rounded.PowerSettingsNew, "Power", Modifier.offset((colL + 291f - 30f).u, 24.u)) {
            host.globalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
        }

        Wide(0, colL, rowA); Wide(1, colR, rowA)
        Wide(2, colL, rowA + 76f); Wide(3, colR, rowA + 76f)

        Round(4, colL, 221f)
        IosMediaCompact(media.firstOrNull(), host, Modifier.at(111f, 221f, 138f, 138f))
        Round(5, 263f, 221f)

        Sliders(brightnessModifier = Modifier.at(colL, 298f, 62f, 138f), volumeModifier = Modifier.at(262f, 298f, 62f, 138f))

        // Do Not Disturb sits under the music card.
        tiles.byId(ids[6])?.let { tile ->
            states[tile.id]?.let { ui -> IosPill(ui, { tiles.click(tile, host) }, { tile.longClick(host) }, Modifier.at(111f, 374f, 138f, 61f)) }
        }

        Round(7, colL, 450f)
        tiles.byId(ids[8])?.let { tile ->
            states[tile.id]?.let { ui -> IosPill(ui, { tiles.click(tile, host) }, { tile.longClick(host) }, Modifier.at(111f, 450f, 138f, 61f)) }
        }
        Round(9, 263f, 450f)

        Wide(10, colL, 526f); Wide(11, colR, 526f)
        Wide(12, colL, 602f); Wide(13, colR, 602f)
    }
}

@Composable
private fun TopIcon(icon: ImageVector, description: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.size(30.u).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size(24.u))
    }
}

/** Rounded rectangle tile: glyph on the left, label and state on the right; white with dark text when on. */
@Composable
private fun IosPill(ui: TileUi, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier) {
    val on = ui.active && !ui.stateless
    val text = if (on) G.ink else Color.White
    GlassButton(modifier, RoundedCornerShape(26.u), if (on) G.white else G.fill, onClick, onLongClick) {
        Row(Modifier.fillMaxSize().padding(start = 14.u, end = 8.u), verticalAlignment = Alignment.CenterVertically) {
            Icon(iconFor(ui), null, tint = if (on) accentFor(ui.id) else Color.White, modifier = Modifier.size(28.u))
            Column(Modifier.weight(1f).padding(start = 10.u)) {
                Text(
                    ui.label, color = text, fontSize = 14.us, lineHeight = 16.us, fontFamily = Op.Body,
                    fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (!ui.stateless && ui.id != "wifi") {
                    Text(
                        if (ui.active) "On" else "Off", color = text.copy(alpha = 0.55f), fontSize = 13.us, lineHeight = 15.us,
                        fontFamily = Op.Body, maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Round tile: dark when off, white with a coloured glyph when on. */
@Composable
private fun IosCircle(ui: TileUi, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier) {
    val on = ui.active && !ui.stateless
    GlassButton(modifier.size(size), CircleShape, if (on) G.white else G.fill, onClick, onLongClick) {
        Icon(iconFor(ui), null, tint = if (on) accentFor(ui.id) else Color.White, modifier = Modifier.size(size * 0.46f))
    }
}

// endregion
