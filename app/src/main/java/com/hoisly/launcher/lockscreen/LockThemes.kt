package com.hoisly.launcher.lockscreen

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.ui.widgets.WidgetColors
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlinx.coroutines.launch

/** Records what is drawn so the gallery can show the REAL lock screen, not a redrawn imitation. */
internal fun Modifier.recordInto(layer: GraphicsLayer): Modifier = drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
}

/** Saved lock-screen looks of the user: settings, widgets, wallpaper and a real screenshot of each. */
internal object LockThemes {
    private val STORES = listOf("hoisly_lockscreen", "hoisly1_widget_slots", "hoisly_clock_tune", "widget_colors", "lock_shortcut_edit", "hoisly_widgets")
    private const val WALL = "lockscreen_own_wallpaper.jpg"

    private fun root(c: Context) = File(c.filesDir, "lock_themes").apply { mkdirs() }
    private fun meta(c: Context) = c.getSharedPreferences("hoisly_themes", 0)
    fun list(c: Context): List<String> = root(c).list()?.sortedBy { it.toLongOrNull() ?: 0L }.orEmpty()
    fun active(c: Context): String = meta(c).getString("active", null)?.takeIf { File(root(c), it).isDirectory }
        ?: System.currentTimeMillis().toString().also { id ->
            File(root(c), id).mkdirs()
            meta(c).edit().putString("active", id).apply()
        }
    fun thumb(c: Context, id: String): ImageBitmap? = BitmapFactory.decodeFile(File(root(c), "$id/thumb.png").path)?.asImageBitmap()

    fun save(c: Context, shot: ImageBitmap?) {
        val dir = File(root(c), active(c))
        val all = JSONObject()
        STORES.forEach { name ->
            val o = JSONObject()
            c.getSharedPreferences(name, 0).all.forEach { (k, v) ->
                val type = when (v) { is Boolean -> "b"; is Int -> "i"; is Long -> "l"; is Float -> "f"; is Set<*> -> "s"; else -> "t" }
                o.put(k, JSONArray().put(type).put(if (v is Set<*>) JSONArray(v.toList()) else v))
            }
            all.put(name, o)
        }
        File(dir, "data.json").writeText(all.toString())
        val wall = File(c.filesDir, WALL)
        if (wall.exists()) wall.copyTo(File(dir, "wall.jpg"), overwrite = true) else File(dir, "wall.jpg").delete()
        shot?.let { s -> File(dir, "thumb.png").outputStream().use { s.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    fun apply(c: Context, id: String) {
        val dir = File(root(c), id)
        val all = runCatching { JSONObject(File(dir, "data.json").readText()) }.getOrNull() ?: return
        val keep = LockScreenPreferences.state.value
        STORES.forEach { name ->
            val o = all.optJSONObject(name) ?: return@forEach
            val e = c.getSharedPreferences(name, 0).edit().clear()
            o.keys().forEach { k ->
                val a = o.getJSONArray(k)
                when (a.getString(0)) {
                    "b" -> e.putBoolean(k, a.getBoolean(1))
                    "i" -> e.putInt(k, a.getInt(1))
                    "l" -> e.putLong(k, a.getLong(1))
                    "f" -> e.putFloat(k, a.getDouble(1).toFloat())
                    "s" -> e.putStringSet(k, a.getJSONArray(1).let { s -> (0 until s.length()).map { s.getString(it) }.toSet() })
                    else -> e.putString(k, a.getString(1))
                }
            }
            e.commit()
        }
        val wall = File(c.filesDir, WALL)
        val saved = File(dir, "wall.jpg")
        if (saved.exists()) { saved.copyTo(wall, overwrite = true); wall.setLastModified(System.currentTimeMillis()) } else wall.delete()
        meta(c).edit().putString("active", id).apply()
        reload(c)
        // On/off switches and the Notification Center pull area are not part of a theme.
        LockScreenPreferences.update(c) {
            it.copy(enabled = keep.enabled, aodEnabled = keep.aodEnabled, ncEnabled = keep.ncEnabled,
                ncZoneTopDp = keep.ncZoneTopDp, ncZoneHeightDp = keep.ncZoneHeightDp, ncShowGuide = keep.ncShowGuide)
        }
    }

    private fun reload(c: Context) {
        LockScreenPreferences.reload(c)
        LockWidgetSlotsPrefs.reload(c)
        HoislyClockTune.reload(c)
        WidgetColors.reload(c)
        LockShortcutEdit.load(c)
        LockScreenOwnWallpaper.clearCache()
        LockScreenOwnWallpaper.init(c)
    }

    /** New theme: default clock and widgets, ready for its own wallpaper. The current one is already saved. */
    fun create(c: Context) {
        meta(c).edit().putString("active", System.currentTimeMillis().toString().also { File(root(c), it).mkdirs() }).apply()
        LockScreenPreferences.update(c) {
            it.copy(clockWeight = 0f, clockStretchX = 1f, clockStretchY = 1f, clockGapDp = CLOCK_GAP_AUTO, clockDepth = false, clockTint = DEFAULT_CLOCK_TINT)
        }
        LockWidgetSlotsPrefs.update(c) { emptyList() }
    }

    fun delete(c: Context, id: String) { if (id != active(c)) File(root(c), id).deleteRecursively() }
}

private fun pickLockWallpaper(c: Context) {
    c.startActivity(Intent(c, WallpaperPickActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        .putExtra("target", WallpaperPickActivity.TARGET_LOCK))
}

@Composable
internal fun LockThemeGallery(
    wall: GraphicsLayer,
    sheet: GraphicsLayer,
    onApplied: () -> Unit,
    onCustomize: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var revision by remember { mutableIntStateOf(0) }
    val active = remember(revision) { LockThemes.active(c) }
    val themes = remember(revision) { LockThemes.list(c) }
    val pager = rememberPagerState(initialPage = themes.indexOf(active).coerceAtLeast(0)) { themes.size + 1 }
    val shown = themes.getOrNull(pager.currentPage) ?: active

    /** Screenshot of the live lock screen (wallpaper + sheet) for the active theme. */
    suspend fun keep() {
        val shot = runCatching {
            val a = wall.toImageBitmap().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, true)
            val b = sheet.toImageBitmap().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
            android.graphics.Canvas(a).drawBitmap(b, 0f, 0f, null)
            Bitmap.createScaledBitmap(a, a.width / 2, a.height / 2, true).asImageBitmap()
        }.getOrNull()
        LockThemes.save(c, shot)
    }
    fun use(then: () -> Unit) = scope.launch {
        if (shown != active) { keep(); LockThemes.apply(c, shown); onApplied() }
        then()
    }
    fun createNew() {
        scope.launch {
            keep()
            LockThemes.create(c)
            onApplied()
            onCustomize()
            pickLockWallpaper(c)
        }
    }
    val adding = pager.currentPage >= themes.size

    Column(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.9f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .padding(vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(40.dp)) {
            Text("LAYAR KUNCI", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
        }
        HorizontalPager(pager, Modifier.weight(1f).padding(vertical = 24.dp), contentPadding = PaddingValues(horizontal = 70.dp), pageSpacing = 16.dp) { page ->
            val id = themes.getOrNull(page)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val w = sheet.size.width.coerceAtLeast(1)
                val h = sheet.size.height.coerceAtLeast(1)
                val card = Modifier.aspectRatio(w.toFloat() / h).clip(RoundedCornerShape(30.dp))
                    .border(2.dp, Color.White, RoundedCornerShape(30.dp))
                    .pointerInput(id, shown) { detectTapGestures { use(onDismiss) } }
                if (id == null) {
                    // Halaman terakhir ala iOS: kartu "+" untuk membuat layar kunci baru.
                    Box(Modifier.aspectRatio(w.toFloat() / h).clip(RoundedCornerShape(30.dp)).background(Color(0xFF1C1C1E))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(30.dp))
                        .pointerInput(Unit) { detectTapGestures { createNew() } }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(64.dp).clip(CircleShape).background(Color.Black)
                            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape), contentAlignment = Alignment.Center) {
                            Text("+", color = Color.White, fontSize = 36.sp)
                        }
                    }
                } else if (id == active) {
                    Canvas(card) { scale(size.width / w, size.height / h, pivot = androidx.compose.ui.geometry.Offset.Zero) { drawLayer(wall); drawLayer(sheet) } }
                } else {
                    val image = remember(id, revision) { LockThemes.thumb(c, id) }
                    if (image != null) Image(image, null, card, contentScale = ContentScale.Crop) else Box(card.background(Color.DarkGray))
                }
            }
        }
        Text(if (adding) "Layar kunci baru" else "Tema ${pager.currentPage + 1} / ${themes.size}", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
        if (!adding && shown != active) Text("Hapus", color = Color(0xFFFF453A), fontSize = 14.sp,
            modifier = Modifier.clickable { LockThemes.delete(c, shown); revision++ }.padding(8.dp))
        if (!adding) Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(220.dp, 54.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)).clickable { use(onCustomize) }, contentAlignment = Alignment.Center) {
                Text("Sesuaikan", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            // "+" = ganti wallpaper tema yang sedang dilihat.
            Box(Modifier.size(54.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)).clickable { use { pickLockWallpaper(c) } },
                contentAlignment = Alignment.Center) { Text("+", color = Color.White, fontSize = 30.sp) }
        } else Spacer(Modifier.height(54.dp))
    }
    // Save the theme on screen as soon as the gallery opens, so it is never lost.
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(200); keep() }
}
