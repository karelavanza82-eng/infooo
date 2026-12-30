package com.hoisly.launcher.controlcenter

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.glass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Tombol + di Control Center: gelembung "Add Shortcut", lalu daftar kontrol di halaman yang sama. */
internal object CcAddMenu {
    var menu by mutableStateOf(false)
        private set
    var sheet by mutableStateOf(false)
        private set
    /** True selama gelembung masih terlihat: tombol + asli disembunyikan. */
    var bubbleVisible by mutableStateOf(false)

    fun open() { sheet = false; menu = true }
    fun openSheet() { menu = false; sheet = true }
    fun close() { menu = false; sheet = false }
}

// Ukuran gelembung per waktu, diukur dari video referensi (30 fps): {ms, lebar, tinggi} sebagai bagian 0..1.
private val OPEN_KEYS = arrayOf(
    floatArrayOf(0f, 0f, 0f), floatArrayOf(33f, .07f, .12f), floatArrayOf(66f, .19f, .32f),
    floatArrayOf(100f, .36f, .54f), floatArrayOf(133f, .50f, .61f), floatArrayOf(200f, .71f, .78f),
    floatArrayOf(266f, .82f, .87f), floatArrayOf(333f, .97f, .99f), floatArrayOf(420f, 1.03f, 1.03f),
    floatArrayOf(500f, 1f, 1f),
)
private const val OPEN_MS = 500
private const val CLOSE_MS = 420

private fun keyAt(ms: Float, column: Int): Float {
    val next = OPEN_KEYS.indexOfFirst { it[0] >= ms }
    if (next <= 0) return if (next == 0) OPEN_KEYS[0][column] else 1f
    val a = OPEN_KEYS[next - 1]
    val b = OPEN_KEYS[next]
    return a[column] + (b[column] - a[column]) * ((ms - a[0]) / (b[0] - a[0]))
}

private val SheetEasing = CubicBezierEasing(.2f, .9f, .25f, 1f)

/** Tepi hitam di luar + garis terang tipis di dalam, di atas Liquid Glass. */
private fun Modifier.liquidTile(shape: RoundedCornerShape, tint: Color): Modifier =
    this.clip(shape)
        .glass(shape, tint = tint, stroke = Color.White.copy(alpha = .55f), profile = GlassProfile.Panel)
        .border(1.6.dp, Color.Black.copy(alpha = .55f), shape)

@Composable
internal fun CcAddShortcutOverlay(tiles: TileRepository) {
    val style = LocalGlassStyle.current
    val source = LocalGlassSource.current?.takeIf { it.sharp != null } ?: CcWallpaperCache.entry?.source
    CompositionLocalProvider(
        LocalGlassSource provides source,
        LocalGlassStyle provides style.copy(mode = GlassMode.Liquid, edge = true, blurStrength = .35f, refraction = 1f),
    ) {
        Box(Modifier.fillMaxSize()) {
            Bubble()
            Sheet(tiles)
        }
    }
}

@Composable
private fun Bubble() {
    val open = CcAddMenu.menu
    // Jam animasi (ms): 0 = tombol +, OPEN_MS = gelembung penuh.
    val clock = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (open) {
            closing = false
            CcAddMenu.bubbleVisible = true
            clock.animateTo(OPEN_MS.toFloat(), tween((OPEN_MS - clock.value).toInt().coerceAtLeast(1), easing = LinearEasing))
        } else if (CcAddMenu.bubbleVisible) {
            closing = true
            // Saat daftar dibuka gelembung hilang cepat; ditutup biasa menyusut kembali ke tombol +.
            val length = if (CcAddMenu.sheet) 160 else CLOSE_MS
            clock.animateTo(0f, tween(length, easing = LinearEasing))
            CcAddMenu.bubbleVisible = false
        }
    }
    if (!CcAddMenu.bubbleVisible) return
    if (open) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { CcAddMenu.close() } })

    val ms = clock.value
    val start = 31f
    val width = start + (240f - start) * keyAt(ms, 1)
    val height = start + (76f - start) * keyAt(ms, 2)
    val grow = (ms / OPEN_MS).coerceIn(0f, 1f)
    // Awalnya bulat (cair), lalu jadi tile bersudut bulat.
    val radius = minOf(width, height) / 2f * (1f - grow) + 34f * grow
    val shape = RoundedCornerShape(radius.coerceAtMost(minOf(width, height) / 2f).u)
    // Buka: teks muncul dari buram (200..330 ms). Tutup: teks hilang lebih dulu.
    val text = if (closing) ((ms - 340f) / 80f).coerceIn(0f, 1f) else ((ms - 200f) / 130f).coerceIn(0f, 1f)
    Box(
        Modifier.offset((25f - 2f * grow).u, 19.u).size(width.u, height.u)
            .liquidTile(shape, Color.Black.copy(alpha = .18f))
            .clickable(enabled = open && ms > 250f) { CcAddMenu.openSheet() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.Add, null, tint = Color.White,
            modifier = Modifier.align(Alignment.TopStart).padding(5.5f.u).size(20.u)
                .graphicsLayer { alpha = (1f - ms / 100f).coerceIn(0f, 1f) },
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 22.u)
                .graphicsLayer { alpha = text; scaleX = .9f + .1f * text; scaleY = scaleX }
                .then(if (text < .99f) Modifier.blur((8f * (1f - text)).dp) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(24.u))
            Spacer(Modifier.width(14.u))
            Text("Add Shortcut", color = Color.White, fontSize = 17.us, maxLines = 1, softWrap = false)
        }
    }
}

private class Choice(val id: String, val label: String, val ui: TileUi?, val app: ImageBitmap?)

@Composable
private fun Sheet(tiles: TileRepository) {
    val slide = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(false) }
    val open = CcAddMenu.sheet
    LaunchedEffect(open) {
        if (open) {
            shown = true
            slide.animateTo(1f, tween(380, easing = SheetEasing))
        } else if (shown) {
            slide.animateTo(0f, tween(260, easing = SheetEasing))
            shown = false
        }
    }
    if (!shown) return

    val ctx = LocalContext.current
    val layout by TileLayoutStore.layout(ctx).collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    val system by produceState(emptyList<Choice>()) {
        value = withContext(Dispatchers.IO) {
            TileCatalog.builtIn.filter { TileCatalog.isSupported(it, ctx) }.mapNotNull { id ->
                val ui = runCatching { TileCatalog.create(id, ctx)?.read(ctx) }.getOrNull() ?: return@mapNotNull null
                Choice(id, ui.label, ui, null)
            }
        }
    }
    val apps by produceState(emptyList<Choice>()) {
        value = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .distinctBy { it.activityInfo.packageName }
                .mapNotNull { info ->
                    runCatching {
                        Choice(
                            AppTile.PREFIX + info.activityInfo.packageName, info.loadLabel(pm).toString(), null,
                            info.loadIcon(pm).toBitmap(96, 96).asImageBitmap(),
                        )
                    }.getOrNull()
                }
                .sortedBy { it.label.lowercase() }
        }
    }

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = slide.value }
            .background(Color.Black.copy(alpha = .45f))
            .pointerInput(Unit) { detectTapGestures { CcAddMenu.close() } },
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val full = maxHeight
        val top = RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp)
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(full * .91f)
                .graphicsLayer { translationY = (1f - slide.value) * size.height }
                .clip(top)
                .background(Color(0xF21C1C1E))
                .border(1.6.dp, Color.Black, top)
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            // Pegangan: tarik ke bawah untuk menutup.
            Box(
                Modifier.fillMaxWidth().height(30.dp).pointerInput(Unit) {
                    var pulled = 0f
                    detectVerticalDragGestures(onDragStart = { pulled = 0f }) { change, dy ->
                        change.consume()
                        pulled += dy
                        if (pulled > 60.dp.toPx()) CcAddMenu.close()
                    }
                },
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(38.dp, 5.dp).clip(CircleShape).background(Color.White.copy(alpha = .35f))) }

            Row(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(40.dp)
                    .liquidTile(RoundedCornerShape(20.dp), Color.Black.copy(alpha = .35f)).padding(3.dp),
            ) {
                listOf("Sistem", "Aplikasi").forEachIndexed { i, name ->
                    Box(
                        Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                            .background(if (tab == i) Color.White.copy(alpha = .28f) else Color.Transparent)
                            .clickable { tab = i },
                        contentAlignment = Alignment.Center,
                    ) { Text(name, color = Color.White, fontSize = 14.us, fontWeight = FontWeight.SemiBold) }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(if (tab == 0) system else apps, key = { it.id }) { choice ->
                    val large = choice.id in layout.highlight
                    val added = large || choice.id in layout.grid
                    Column(
                        Modifier.clickable {
                            when {
                                large -> Toast.makeText(ctx, "Sudah ada di tile besar", Toast.LENGTH_SHORT).show()
                                added -> TileLayoutStore.save(ctx, layout.copy(grid = layout.grid - choice.id))
                                layout.grid.size >= TileLayoutStore.MAX_GRID ->
                                    Toast.makeText(ctx, "Tile sudah penuh", Toast.LENGTH_SHORT).show()
                                else -> TileLayoutStore.save(ctx, layout.copy(grid = layout.grid + choice.id))
                            }
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box {
                            Box(
                                Modifier.size(60.dp).liquidTile(RoundedCornerShape(30.dp), Color.White.copy(alpha = .10f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                val bitmap = choice.app ?: choice.ui?.bitmap
                                if (bitmap != null) Image(bitmap, null, Modifier.size(36.dp).clip(CircleShape))
                                else choice.ui?.let { Icon(tileIcon(it), null, tint = Color.White, modifier = Modifier.size(28.dp)) }
                            }
                            Box(
                                Modifier.align(Alignment.TopEnd).size(20.dp).clip(CircleShape)
                                    .background(if (added) Color(0xFF34C759) else Color.White.copy(alpha = .85f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (added) Icons.Rounded.Check else Icons.Rounded.Add, null,
                                    tint = if (added) Color.White else Color.Black, modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                        Text(
                            choice.label, color = Color.White, fontSize = 12.us, lineHeight = 14.us,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
