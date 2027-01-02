package com.hoisly.launcher.lockscreen

import org.iosclone.keyboard.theme.ccEdge
import com.hoisly.launcher.ui.shape.iosCorner
import com.hoisly.launcher.ui.shape.IosShape
import androidx.compose.ui.graphics.graphicsLayer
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
import com.hoisly.launcher.ui.theme.Text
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
import com.hoisly.launcher.ui.widgets.LOCK_CLOCK_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_DATE_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_SHORTCUT_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_WIDGET_COLOR_ID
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
    private val STORES = listOf("hoisly_lockscreen", "hoisly1_widget_slots", "hoisly_clock_tune", "widget_colors", "lock_shortcut_edit", "hoisly_widgets", "hoisly_clock_glass_v6")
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
        // Preset lama belum menyimpan setelan kaca: pakai bawaan, jangan ikut preset sebelumnya.
        if (!all.has("hoisly_clock_glass_v6")) c.getSharedPreferences("hoisly_clock_glass_v6", 0).edit().clear().commit()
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
        WidgetColors.reload(c)
        LockShortcutEdit.load(c)
        LockScreenOwnWallpaper.clearCache()
        LockScreenOwnWallpaper.init(c)
        ClockGlassParams.reload(c)
    }

    /** New theme: default clock, widgets and the Hoisly wallpaper. The current one is already saved. */
    fun create(c: Context) {
        meta(c).edit().putString("active", System.currentTimeMillis().toString().also { File(root(c), it).mkdirs() }).apply()
        // Jangan bawa apa pun dari preset sebelumnya.
        listOf("hoisly_widgets", "hoisly_clock_tune", "lock_shortcut_edit", "hoisly_clock_glass_v6").forEach { c.getSharedPreferences(it, 0).edit().clear().commit() }
        File(c.filesDir, WALL).delete()
        LockScreenOwnWallpaper.saveDefault(c)
        reload(c)
        listOf(LOCK_CLOCK_COLOR_ID, LOCK_DATE_COLOR_ID, LOCK_WIDGET_COLOR_ID, LOCK_SHORTCUT_COLOR_ID).forEach {
            // Tanggal memakai krem bawaan; yang lain ikut warna asli.
            WidgetColors.set(it, true, if (it == LOCK_DATE_COLOR_ID) Color(HOISLY_DATE_ARGB) else null)
            WidgetColors.save(c, it)
        }
        WidgetColors.followLock(c)
        // Preset baru = dari nol: semua setelan tampilan bawaan, hanya saklar kunci & area Notification Center dipertahankan.
        LockScreenPreferences.update(c) {
            LockScreenPreferences().copy(enabled = it.enabled, aodEnabled = it.aodEnabled, ncEnabled = it.ncEnabled,
                ncZoneTopDp = it.ncZoneTopDp, ncZoneHeightDp = it.ncZoneHeightDp, ncShowGuide = it.ncShowGuide,
                // Jam ukuran pendek (belum ditarik). Jam kaca otomatis solid di bawah Android 13.
                clockStretchX = 1f, clockStretchY = 1f)
        }
        LockWidgetSlotsPrefs.update(c) { emptyList() }
    }

    fun delete(c: Context, id: String) { if (id != active(c)) File(root(c), id).deleteRecursively() }
}

/** Selubung putih kaca buram Control Center (di atas latar hitam galeri). */
private val GALLERY_GLASS = Color.White.copy(alpha = 0.16f)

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
    val pager = rememberPagerState(initialPage = themes.indexOf(active).coerceAtLeast(0)) { themes.size + 1 } // last page = add a new one
    val adding = pager.currentPage >= themes.size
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
    // + di kartu kosong: langsung jadi lock screen bawaan (jam kecil, tanpa widget), tanpa halaman tambahan.
    fun addTheme() = scope.launch {
        keep()
        LockThemes.create(c)
        onApplied()
        onDismiss()
    }

    Column(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .padding(vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(40.dp), contentAlignment = Alignment.Center) {
            Text(if (adding) "TAMBAH BARU" else "FOTO", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        HorizontalPager(pager, Modifier.weight(1f).padding(vertical = 24.dp), contentPadding = PaddingValues(horizontal = 70.dp), pageSpacing = 16.dp) { page ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val w = sheet.size.width.coerceAtLeast(1)
                val h = sheet.size.height.coerceAtLeast(1)
                val id = themes.getOrNull(page)
                val card = Modifier.aspectRatio(w.toFloat() / h).clip(iosCorner(30.dp))
                    .border(2.dp, Color.White, iosCorner(30.dp))
                    .pointerInput(id, shown) { detectTapGestures { use(onDismiss) } }
                if (id == null) {
                    // Empty card with a big +, like the "add new" page of iOS.
                    val now = remember { java.util.Date() }
                    Box(
                        Modifier.aspectRatio(w.toFloat() / h).clip(iosCorner(30.dp)).background(Color(0xFF161616))
                            .ccEdge(iosCorner(30.dp))
                            .clickable { addTheme() },
                    ) {
                        Column(Modifier.align(Alignment.TopCenter).padding(top = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(java.text.SimpleDateFormat("EEEE, d MMM", java.util.Locale.getDefault()).format(now), color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
                            Text(java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(now), color = Color.White.copy(alpha = 0.3f), fontSize = 56.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(Modifier.align(Alignment.Center).size(52.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f))
                            .ccEdge(CircleShape), contentAlignment = Alignment.Center) {
                            Text("+", color = Color.White, fontSize = 30.sp)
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(themes.size + 1) { i ->
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White.copy(alpha = if (i == pager.currentPage) 1f else 0.3f)))
            }
        }
        if (!adding && shown != active) Text("Hapus", color = Color(0xFFFF453A), fontSize = 14.sp,
            modifier = Modifier.clickable { LockThemes.delete(c, shown); revision++ }.padding(8.dp))
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            // Kapsul dan tombol bulat memakai kaca buram + garis tepi yang sama dengan Control Center.
            val pill = IosShape(50)
            Box(Modifier.size(170.dp, 48.dp).graphicsLayer { alpha = if (adding) 0f else 1f }.clip(pill)
                .background(GALLERY_GLASS).then(if (adding) Modifier else Modifier.ccEdge(pill)).clickable(enabled = !adding) { use(onCustomize) }, contentAlignment = Alignment.Center) {
                Text("Customize", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
            // + di samping Sesuaikan: ganti wallpaper lock screen yang sedang ditampilkan.
            if (!adding) Box(Modifier.align(Alignment.CenterEnd).padding(end = 36.dp).size(48.dp).clip(CircleShape).background(GALLERY_GLASS).ccEdge(CircleShape)
                .clickable { use { onDismiss(); pickLockWallpaper(c) } }, contentAlignment = Alignment.Center) { Text("+", color = Color.White, fontSize = 28.sp) }
        }
    }
    // Save the theme on screen as soon as the gallery opens, so it is never lost.
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(200); keep() }
}
