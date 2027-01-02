package com.hoisly.launcher.ui.icon

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.res.Configuration
import android.content.Context
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.util.Consumer
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.hoisly.launcher.data.ThemePackage
import com.hoisly.launcher.data.AppInfo
import com.hoisly.launcher.settings.LauncherSettings
import com.hoisly.launcher.settings.SettingsState
import com.hoisly.launcher.ui.shape.iconOutline
import com.hoisly.launcher.ui.theme.Tokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Renders app icons into bitmaps of the size they are drawn at, already cut to the user's
 * icon shape (a squircle by default), with the glass edge highlight if enabled, and drawn in
 * the user's [IconAppearance], so every icon looks consistent and the UI draws them as plain
 * images, with no per-frame clipping or filters. One bounded cache serves every size.
 *
 * The current [IconSpec] (size, shape, resolved style) follows the settings, the system night
 * mode (for Auto) and the wallpaper colors (for Tinted "from wallpaper"). It is snapshot state:
 * [AppIconImage] reads [cacheKey] and reloads only when its own key changes. Rendering happens
 * off the main thread ([drawAdaptive], [drawLegacy], [drawCustom]).
 *
 * Results are kept in an in-memory LRU cache bounded by bytes. Bitmaps of an outdated spec are
 * dropped as soon as the spec changes.
 */
class IconLoader(
    activity: ComponentActivity,
    private val baseSizePx: Int,
    private val settings: LauncherSettings,
) {
    private val resources = activity.resources
    private val appContext = activity.applicationContext
    /** Parsed appfilter.xml of every icon pack seen so far; parsing is serialised so a burst of icons parses once. */
    private val packMappings = java.util.concurrent.ConcurrentHashMap<String, PackMapping>()
    private val packParseLock = Any()

    /** Why the last third-party pack read failed (shown in the picker); null when it worked. */
    @Volatile var lastPackError: String? = null
        private set

    private val cache = object : LruCache<String, ImageBitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    // Inputs of the spec; written on the main thread only.
    @Volatile private var prefs: SettingsState = settings.state.value
    private var nightMode: Boolean = activity.resources.configuration.isNightMode()
    private var wallpaper: WallpaperTint? by mutableStateOf(null)

    /** `null` while it waits for the wallpaper colors. Snapshot state, see the class docs. */
    private var spec: IconSpec? by mutableStateOf(prefs.iconSpec(baseSizePx, nightMode, wallpaper))
    private var customIcons: Map<String, Long> by mutableStateOf(prefs.customIcons)

    /**
     * The selected icon pack: null (Hoisly default), a bundled iOS look ([IosIconPack.Variant.id])
     * or an installed pack's package name. Snapshot state, so choosing another pack redraws every
     * icon at once (before, it only did so when some other icon setting changed too).
     */
    private var iconPack: String? by mutableStateOf(prefs.iconPackPackage)

    /** The bundled iOS look in use, or null. Snapshot state. */
    val packVariant: IosIconPack.Variant? get() = IosIconPack.Variant.fromId(iconPack)

    /** Key suffixes of the current spec; renders of an older spec are not cached. */
    @Volatile private var liveSuffixes: Set<String> = spec?.keySuffixes().orEmpty()

    /** Tint the "from wallpaper" option gives at [saturation]; `null` while the wallpaper colors are loading. */
    fun wallpaperTint(saturation: Float): Int? = wallpaper?.let { tintColor(it.color ?: DEFAULT_ICON_TINT, saturation) }

    /** Main color of the wallpaper (ARGB); `null` while loading or when it has none. Snapshot state. */
    val wallpaperColor: Int? get() = wallpaper?.color

    /** Style of the icons drawn now; `null` while it waits for the wallpaper colors. Snapshot state. */
    val iconStyle: IconStyle? get() = spec?.style

    private val colorsListener = WallpaperManager.OnColorsChangedListener { colors: WallpaperColors?, which: Int ->
        if (which and WallpaperManager.FLAG_SYSTEM != 0) setWallpaper(colors)
    }
    private val configListener = Consumer<Configuration> { config ->
        nightMode = config.isNightMode()
        refresh()
    }

    init {
        LabelColor.load(activity)
        AppTiles.load(activity)
        val wallpapers = WallpaperManager.getInstance(activity)
        activity.lifecycleScope.launch {
            settings.state.collect { state ->
                prefs = state
                customIcons = state.customIcons
                iconPack = state.iconPackPackage
                refresh()
            }
        }
        activity.lifecycleScope.launch {
            val colors = withContext(Dispatchers.IO) {
                runCatching { wallpapers.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
            }
            // A change reported by the listener in the meantime is newer.
            if (wallpaper == null) setWallpaper(colors)
        }
        // Only the home activity handles uiMode itself; others are recreated with a new loader.
        activity.addOnConfigurationChangedListener(configListener)
        wallpapers.addOnColorsChangedListener(colorsListener, Handler(Looper.getMainLooper()))
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                activity.removeOnConfigurationChangedListener(configListener)
                wallpapers.removeOnColorsChangedListener(colorsListener)
            }
        })
    }

    private fun setWallpaper(colors: WallpaperColors?) {
        LabelColor.lightWallpaper = colors != null &&
            (colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
        wallpaper = WallpaperTint(colors?.primaryColor?.toArgb())
        refresh()
    }

    /** Recomputes the spec; on a change, drops the bitmaps that no longer match it. */
    private fun refresh() {
        val next = prefs.iconSpec(baseSizePx, nightMode, wallpaper)
        if (next == spec) return
        spec = next
        // While waiting for the wallpaper, the shown bitmaps stay as they are.
        val keep = next?.keySuffixes() ?: return
        liveSuffixes = keep
        cache.snapshot().keys.forEach { key -> if (keep.none(key::endsWith)) cache.remove(key) }
    }

    private fun keyFor(app: AppInfo, sizePx: Int, spec: IconSpec, pack: String?): String =
        iconCacheKey(app.key, app.iconVersion, customIcons[app.key], sizePx, spec) + "@pack:${pack.orEmpty()}"

    /**
     * Cache key of the icon currently shown for [app], or `null` while the spec is not known yet.
     * It changes with a custom icon, an app update, the icon pack or any setting baked into the
     * bitmap, so callers can use it as an effect key to reload.
     */
    fun cacheKey(app: AppInfo, sizePx: Int): String? {
        val spec = specFor(app) ?: return null
        return keyFor(app, sizePx, spec, iconPack)
    }

    /** Returns the icon of [sizePx] if it is already rendered, without blocking. */
    fun cached(app: AppInfo, sizePx: Int): ImageBitmap? = cacheKey(app, sizePx)?.let(cache::get)

    /**
     * Returns the cached icon or renders it (custom image first, then the icon pack, then the
     * app's own icon) off the main thread. `null` while the spec is not known yet.
     */
    suspend fun load(app: AppInfo, sizePx: Int): ImageBitmap? = loadForPack(app, sizePx, iconPack)

    /** Like [load] for an explicit [pack], without selecting it: the icon pack picker previews with it. */
    suspend fun loadForPack(app: AppInfo, sizePx: Int, pack: String?): ImageBitmap? =
        specFor(app)?.let { loadWith(app, sizePx, pack, it) }

    /** Spec satu aplikasi: miliknya sendiri bila diatur lewat "Warna tile", selain itu spec semua aplikasi. */
    private fun specFor(app: AppInfo): IconSpec? {
        val global = spec ?: return null
        if (!AppTiles.has(app.key)) return global
        return AppTiles.settingsFor(app.key, prefs).iconSpec(baseSizePx, nightMode, wallpaper) ?: global
    }

    /** Warna kotak yang sedang dipakai (snapshot state). */
    val tileColor: Int? get() = spec?.tileColor

    /** Contoh untuk tombol di panel warna: ikon [app] dengan kotak [color] (null = asli). */
    suspend fun preview(app: AppInfo, sizePx: Int, color: Int?): ImageBitmap? =
        spec?.let { loadWith(app, sizePx, iconPack, it.copy(style = IconStyle.Plain, tileColor = color)) }

    private suspend fun loadWith(app: AppInfo, sizePx: Int, pack: String?, spec: IconSpec): ImageBitmap? {
        val stamp = customIcons[app.key]
        val key = keyFor(app, sizePx, spec, pack)
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            val density = resources.displayMetrics.densityDpi
            val variant = IosIconPack.Variant.fromId(pack)?.takeUnless { IosIconPack.staysColored(app.packageName) }
            val external = pack != null && IosIconPack.Variant.fromId(pack) == null
            // Parsed once per pack; a failure is not cached so the next draw tries again.
            val mapping = if (external) packMapping(pack!!) else null
            val mappingFailed = external && mapping == null
            // Dengan warna kotak, ikon digambar apa adanya dulu lalu kotaknya diwarnai.
            val draw = if (spec.tileColor != null) spec.copy(style = IconStyle.Plain) else spec
            val own = { drawable: Drawable, sp: IconSpec -> render(drawable, sp.copy(tileColor = null), sizePx) }
            val icon = stamp?.let { loadCustom(app, draw, sizePx) }
                ?: when {
                    external -> mapping?.let { loadThirdPartyIcon(it, pack!!, app, draw, sizePx) }
                        ?: app.slot?.let { IosIconPack.load(resources, app.packageName, sizePx) }
                        ?: own(app.ownDrawable(density), draw)
                    // Every app changes: those without pack art are redrawn from their own icon as the same single-colour
                    // glyph. No edge highlight here, or it would count as part of the glyph and spoil its size.
                    variant != null -> IosIconPack.load(resources, app.packageName, sizePx, variant)
                        ?: IosIconPack.whiten(own(app.ownDrawable(density), draw.copy(style = IconStyle.Plain, tileColor = null, edge = false)), variant)
                    else -> IosIconPack.load(resources, app.packageName, sizePx) ?: own(app.ownDrawable(density), draw)
                }
            // The colour adjustment covers EVERY icon while a third-party pack is selected: pack art, apps the pack
            // does not have (their own icon), and icons the user replaced one by one.
            // Icon pack lain + warna: hanya kotaknya yang diganti, logo tetap warna asli pack.
            val solid = if (pack == null) null else
                spec.tileColor?.takeIf { it == DARK_TILE_COLOR && (stamp == null || spec.styleCustomIcons) }
                    ?: spec.packColor.tint.takeIf { external && spec.packColor.tintAmount > 0f }
            val solidIcon = solid?.let { color ->
                runCatching {
                    val src = icon.asAndroidBitmap().let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
                    val out = keepGlyphTile(src, color)
                    lightGlyph(out, color, spec.glyphLight)
                    maskToSquircle(out, spec.corner)
                    out.asImageBitmap()
                }.getOrNull()
            }
            val result = if (external && !spec.packColor.isNone) {
                runCatching {
                    val src = icon.asAndroidBitmap().let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
                    applyPackColor(src, spec.packColor).asImageBitmap()
                }.getOrDefault(icon)
            } else icon
            val colored = solidIcon ?: spec.tileColor?.takeIf { stamp == null || spec.styleCustomIcons || it == CLEAR_TILE_COLOR }?.let { color ->
                // Shizuku: kotak asli aplikasinya sulit dipisahkan dari logo, jadi ikonnya digambar sendiri.
                if (stamp == null && app.packageName == "moe.shizuku.privileged.api") {
                    finish(shizukuSilver(sizePx, color).also { lightGlyph(it, color, spec.glyphLight) }, spec, sizePx)
                        .also { tintedEdge(it.asAndroidBitmap(), spec) }
                } else if (stamp == null && color == CLEAR_TILE_COLOR && isGalleryApp(app.packageName)) {
                    clearGalleryFlower(sizePx).asImageBitmap()
                } else if (stamp == null && color != DARK_TILE_COLOR && isGalleryApp(app.packageName)) {
                    tintedTile(clearGalleryFlower(sizePx), color).also {
                        lightGlyph(it, color, spec.glyphLight)
                        tintedEdge(it, spec)
                        maskToSquircle(it, spec.corner)
                    }.asImageBitmap()
                } else applyTile(result, color, spec, layered = app.packageName.contains("maps"), glyphOnly = stamp == null && variant != null, pkg = app.packageName, custom = stamp != null)
            } ?: result
            if (!mappingFailed && (AppTiles.has(app.key) || liveSuffixes.any(key::contains))) cache.put(key, colored)
            colored
        }
    }

    /** Number of icons the installed [pack] maps, 0 if it can't be read. */
    suspend fun packIconCount(pack: String): Int = withContext(Dispatchers.IO) { packMapping(pack)?.byComponent?.size ?: 0 }

    /**
     * Every distinct drawable name the installed [pack] declares in its appfilter.xml, sorted, for the
     * per-app "Edit icon pack" screen. Empty when the pack can't be read.
     */
    suspend fun packDrawableNames(pack: String): List<String> = withContext(Dispatchers.IO) {
        val mapping = packMapping(pack) ?: return@withContext emptyList()
        (mapping.byComponent.values + mapping.byPackage.values).toSortedSet().toList()
    }

    /** The drawable [pack] maps to [app] itself, if any: shown first in the picker as "suggested". */
    suspend fun packSuggestionFor(pack: String, app: AppInfo): String? = withContext(Dispatchers.IO) {
        val mapping = packMapping(pack) ?: return@withContext null
        val component = app.component.flattenToString()
        val shortClass = app.component.className.removePrefix(app.packageName)
        mapping.byComponent[component]
            ?: mapping.byComponent["${app.packageName}/${app.component.className}"]
            ?: mapping.byComponent["${app.packageName}/$shortClass"]
            ?: mapping.byPackage[app.packageName]
    }

    /** One drawable of an installed [pack] drawn at [sizePx] (the picker grid), or null if it can't be read. */
    suspend fun loadPackDrawable(pack: String, drawableName: String, sizePx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val packContext = appContext.createPackageContext(pack, Context.CONTEXT_IGNORE_SECURITY)
            val id = packContext.resources.getIdentifier(drawableName, "drawable", pack)
                .takeIf { it != 0 } ?: packContext.resources.getIdentifier(drawableName, "mipmap", pack)
            if (id == 0) return@runCatching null
            val drawable = packContext.resources.getDrawable(id, packContext.theme)
            val bitmap = createBitmap(sizePx, sizePx)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(Canvas(bitmap))
            bitmap.asImageBitmap()
        }.getOrNull()
    }

    /**
     * Makes [drawableName] of the installed [pack] the icon of this one [app]: the drawable is stored
     * as the app's custom icon, so it shows everywhere at once (home, dock, folders, search, library).
     */
    suspend fun applyPackDrawable(app: AppInfo, pack: String, drawableName: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val packContext = appContext.createPackageContext(pack, Context.CONTEXT_IGNORE_SECURITY)
            val id = packContext.resources.getIdentifier(drawableName, "drawable", pack)
                .takeIf { it != 0 } ?: packContext.resources.getIdentifier(drawableName, "mipmap", pack)
            if (id == 0) return@runCatching false
            val drawable = packContext.resources.getDrawable(id, packContext.theme)
            val size = 256
            val bitmap = createBitmap(size, size)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(Canvas(bitmap))
            val file = settings.customIconFile(app.key)
            file.parentFile?.mkdirs()
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            settings.markCustomIconChanged(app.key)
            true
        }.getOrDefault(false)
    }

    private class PackMapping(val byComponent: Map<String, String>, val byPackage: Map<String, String>)

    /** The pack's appfilter.xml, parsed once and shared by every icon being loaded; `null` if unreadable. */
    private fun packMapping(pack: String): PackMapping? {
        packMappings[pack]?.let { return it }
        synchronized(packParseLock) {
            packMappings[pack]?.let { return it }
            if (pack.startsWith(ThemePackage.PACK_PREFIX)) return themeMapping(pack)?.also { packMappings[pack] = it }
            return try {
                val byComponent = HashMap<String, String>()
                val byPackage = HashMap<String, String>()
                fun readMappings(parser: XmlPullParser) {
                    var event = parser.eventType
                    while (event != XmlPullParser.END_DOCUMENT) {
                        if (event == XmlPullParser.START_TAG && parser.name == "item") {
                            val component = parser.getAttributeValue(null, "component")
                            val drawable = parser.getAttributeValue(null, "drawable")
                            if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                                val normalized = component.trim().removePrefix("ComponentInfo{").removeSuffix("}")
                                byComponent[normalized] = drawable
                                // A second index by package: apps whose launcher activity differs
                                // between versions or regions still get the pack's icon.
                                val pkg = normalized.substringBefore('/')
                                if (pkg.isNotEmpty()) byPackage.putIfAbsent(pkg, drawable)
                            }
                        }
                        event = parser.next()
                    }
                }
                val packContext = appContext.createPackageContext(pack, Context.CONTEXT_IGNORE_SECURITY)
                val xmlId = packContext.resources.getIdentifier("appfilter", "xml", pack)
                if (xmlId != 0) {
                    packContext.resources.getXml(xmlId).use(::readMappings)
                } else {
                    packContext.assets.open("appfilter.xml").use { input ->
                        val parser = Xml.newPullParser()
                        parser.setInput(input, "UTF-8")
                        readMappings(parser)
                    }
                }
                lastPackError = null
                PackMapping(byComponent, byPackage).also { packMappings[pack] = it }
            } catch (e: Throwable) {
                lastPackError = "$pack: ${e.javaClass.simpleName} ${e.message}"
                android.util.Log.w("HoislyIconPack", "Cannot read appfilter.xml of $pack", e)
                null
            }
        }
    }

    /** Pemetaan ikon pack yang ikut di dalam file tema. */
    private fun themeMapping(pack: String): PackMapping? = runCatching {
        val json = org.json.JSONObject(java.io.File(ThemePackage.packDir(appContext, pack), "map.json").readText())
        fun map(key: String): Map<String, String> {
            val obj = json.getJSONObject(key)
            return obj.keys().asSequence().associateWith { obj.getString(it) }
        }
        PackMapping(map("c"), map("p"))
    }.getOrNull()

    private fun packDrawable(pack: String, name: String): Drawable? {
        if (pack.startsWith(ThemePackage.PACK_PREFIX)) {
            if (!name.matches(Regex("[A-Za-z0-9_]+"))) return null
            val file = java.io.File(ThemePackage.packDir(appContext, pack), "$name.webp")
            val bitmap = BitmapFactory.decodeFile(file.path) ?: return null
            return android.graphics.drawable.BitmapDrawable(appContext.resources, bitmap)
        }
        val packContext = appContext.createPackageContext(pack, Context.CONTEXT_IGNORE_SECURITY)
        val id = packContext.resources.getIdentifier(name, "drawable", pack)
            .takeIf { it != 0 } ?: packContext.resources.getIdentifier(name, "mipmap", pack)
        return if (id == 0) null else packContext.resources.getDrawable(id, packContext.theme)
    }

    /** The icon [pack] draws for [app], or `null` when it has none (the app then keeps its own). */
    private fun loadThirdPartyIcon(mapping: PackMapping, pack: String, app: AppInfo, spec: IconSpec, sizePx: Int): ImageBitmap? =
        runCatching {
            val component = app.component.flattenToString()
            val shortClass = app.component.className.removePrefix(app.packageName)
            // Ikon tetap Home (slot): cari gambar pack lewat aplikasi aslinya. Kalau satu nama tidak punya gambar,
            // nama berikutnya dicoba, jangan langsung menyerah ke ikon bawaan.
            val slot = app.slot
            val names = buildList {
                slot?.candidates?.forEach { candidate -> mapping.byPackage[candidate]?.let(::add) }
                mapping.byComponent[component]?.let(::add)
                mapping.byComponent["${app.packageName}/${app.component.className}"]?.let(::add)
                mapping.byComponent["${app.packageName}/$shortClass"]?.let(::add)
                mapping.byPackage[app.packageName]?.let(::add)
                slot?.packAliases()?.let(::addAll)
            }.distinct()
            val drawable = names.firstNotNullOfOrNull { runCatching { packDrawable(pack, it) }.getOrNull() }
                ?: return@runCatching null
            // Icon-pack artwork is already designed by its author. Draw it onto a transparent
            // canvas instead of passing it through drawLegacy(), which adds an opaque white
            // plate behind transparent PNG icons. Also do not recolor a Liquid Glass pack.
            renderIconPack(drawable, spec, sizePx)
        }.getOrNull()

    private fun renderIconPack(drawable: Drawable, spec: IconSpec, sizePx: Int): ImageBitmap {
        // Drawn at twice the size first: many packs leave a transparent margin around their tile, and
        // trimming it enlarges the tile, so the extra pixels keep it sharp after it is scaled back down.
        val big = (sizePx * 2).coerceIn(sizePx, maxOf(sizePx, MAX_PACK_RENDER))
        val oversized = createBitmap(big, big)
        drawable.setBounds(0, 0, big, big)
        drawable.draw(Canvas(oversized))
        val filled = fillTile(oversized)
        val bitmap = if (filled.width == sizePx) filled else filled.scale(sizePx, sizePx, true).also { if (it !== filled) filled.recycle() }
        return finish(bitmap, spec.copy(style = IconStyle.Plain), sizePx)
    }

    /**
     * Makes a tile reach the edges of its bitmap. Icon packs (and icons saved from one) often keep a
     * transparent margin of a few percent, so next to an app icon that fills its cell they look smaller.
     * Only filled tiles are enlarged: a bare glyph or a round icon is left as it is, and an icon that
     * already fills the bitmap comes back unchanged. [source] may be recycled; use the returned bitmap.
     */
    private fun fillTile(source: Bitmap): Bitmap {
        val s = source.width
        if (source.height != s || s < 8) return source
        val pixels = IntArray(s * s).also { source.getPixels(it, 0, s, 0, 0, s, s) }
        val box = marginTileBounds(pixels, s) ?: return source
        // Slightly past the tile's own edge, so its antialiased rim and rounded corners get clipped by our shape.
        val scale = TILE_FILL_SCALE * s / maxOf(box.width, box.height)
        val w = box.width * scale
        val h = box.height * scale
        val out = createBitmap(s, s)
        Canvas(out).drawBitmap(
            source,
            Rect(box.left, box.top, box.right, box.bottom),
            RectF((s - w) / 2f, (s - h) / 2f, (s + w) / 2f, (s + h) / 2f),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
        )
        source.recycle()
        return out
    }

    private fun loadCustom(app: AppInfo, spec: IconSpec, s: Int): ImageBitmap? {
        val bitmap = BitmapFactory.decodeFile(settings.customIconFile(app.key).path) ?: return null
        val scaled = bitmap.scale(s, s)
        // The decoded file may be immutable (and scaling to its own size returns it as is).
        var icon = if (scaled.isMutable) scaled else scaled.copy(Bitmap.Config.ARGB_8888, true)
        val style = spec.styleFor(custom = true)
        if (style != IconStyle.Plain) {
            val styled = createBitmap(s, s)
            drawCustom(icon, Canvas(styled), s, style)
            icon = styled
        }
        return finish(icon, spec, s)
    }

    fun clear() {
        packMappings.clear()
        cache.evictAll()
    }

    /** Renders any drawable into an icon-sized square bitmap in the current style. Also used for shortcut icons. */
    fun render(drawable: Drawable): ImageBitmap {
        val spec = spec ?: prefs.iconSpec(baseSizePx, nightMode, WallpaperTint(null)) ?: error("spec without wallpaper")
        val icon = render(drawable, if (spec.tileColor != null) spec.copy(style = IconStyle.Plain) else spec, spec.sizePx)
        return spec.tileColor?.let { applyTile(icon, it, spec, layered = false, glyphOnly = false) } ?: icon
    }

    private fun applyTile(icon: ImageBitmap, color: Int, spec: IconSpec, layered: Boolean, glyphOnly: Boolean, pkg: String = "", custom: Boolean = false): ImageBitmap =
        runCatching {
            val src = icon.asAndroidBitmap().let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
            // Luas bentuk ikon yang sedang dipakai (squircle sampai lingkaran).
            val shape = createBitmap(src.width, src.height).apply { eraseColor(-1) }
            maskToSquircle(shape, spec.corner)
            val pixels = IntArray(shape.width * shape.height).also { shape.getPixels(it, 0, shape.width, 0, 0, shape.width, shape.height) }
            shape.recycle()
            // Bunga galeri dibiarkan: kalau diputihkan, kelopaknya menyatu jadi gumpalan.
            val flower = listOf("gallery", "photo", "weather").any { pkg.lowercase().contains(it) }
            if (!custom && !flower && src.isMutable) solidWhite(src)
            val out = if (color == DARK_TILE_COLOR || color == CLEAR_TILE_COLOR) iosTile(src, color == CLEAR_TILE_COLOR, !custom && hasLayeredLogo(pkg),
                    petals = !custom && listOf("gallery", "photo").any { pkg.lowercase().contains(it) })
                // Tinted: glyph dibuat mesin yang sama dengan Clear, lalu ditaruh di kotak berwarna.
                else tintedTile(if (glyphOnly) src else iosTile(src, true, !custom && hasLayeredLogo(pkg),
                    petals = !custom && listOf("gallery", "photo").any { pkg.lowercase().contains(it) }), color)
            lightGlyph(out, color, spec.glyphLight)
            tintedEdge(out, spec)
            maskToSquircle(out, spec.corner)
            out.asImageBitmap()
        }.getOrDefault(icon)

    private fun tintedEdge(bitmap: Bitmap, spec: IconSpec) {
        if (spec.edgeWhite <= 0 && spec.edgeBlack <= 0) return
        val scale = (bitmap.width.toFloat() / spec.sizePx).coerceAtMost(1f)
        val outline = iconOutline(bitmap.width.toFloat(), bitmap.height.toFloat(), spec.corner).asAndroidPath()
        drawTintedEdge(bitmap, outline, spec.edgeWhite, spec.edgeBlack, 1.8f * resources.displayMetrics.density * scale)
    }

    private fun render(drawable: Drawable, spec: IconSpec, s: Int): ImageBitmap {
        val bitmap = createBitmap(s, s)
        val canvas = Canvas(bitmap)
        if (drawable is AdaptiveIconDrawable) {
            drawAdaptive(drawable, canvas, s, spec.style)
        } else {
            drawLegacy(drawable, canvas, s, spec.style)
        }
        return finish(bitmap, spec, s)
    }

    /**
     * Cuts the icon to its shape and adds the edge highlight. Icons smaller than the general
     * size get a proportionally thinner edge, as they had when they were scaled-down copies.
     */
    private fun finish(bitmap: Bitmap, spec: IconSpec, sizePx: Int): ImageBitmap {
        // Every icon, whatever its source, ends up the same size: a tile with a transparent margin is enlarged.
        val icon = fillTile(bitmap).let { if (it.isMutable) it else it.copy(Bitmap.Config.ARGB_8888, true) }
        maskToSquircle(icon, spec.corner)
        if (false && spec.edge) drawEdge(icon, spec.corner, (sizePx.toFloat() / spec.sizePx).coerceAtMost(1f))
        return icon.asImageBitmap()
    }

    /** Clears everything outside the icon shape, with antialiased edges. */
    private fun maskToSquircle(bitmap: Bitmap, corner: Float) {
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val outside = iconOutline(w, h, corner).asAndroidPath()
        outside.fillType = Path.FillType.INVERSE_WINDING
        val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        Canvas(bitmap).drawPath(outside, clear)
    }

    /**
     * The same top-lit stroke glass surfaces have ([com.hoisly.launcher.ui.glass.glass]), kept just
     * inside the outline so the icon itself and its size stay untouched.
     */
    private fun drawEdge(bitmap: Bitmap, corner: Float, scale: Float) {
        val width = Tokens.GlassStrokeWidth.value * resources.displayMetrics.density * scale
        val side = bitmap.width - width
        val path = iconOutline(side, side, corner).asAndroidPath().apply { offset(width / 2, width / 2) }
        val stroke = Tokens.GlassStroke
        val colors = intArrayOf(
            stroke.toArgb(),
            stroke.copy(alpha = stroke.alpha * Tokens.GlassStrokeMidAlpha).toArgb(),
            stroke.copy(alpha = stroke.alpha * Tokens.GlassStrokeBottomAlpha).toArgb(),
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = width
            shader = LinearGradient(0f, 0f, 0f, bitmap.height.toFloat(), colors, floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        }
        Canvas(bitmap).drawPath(path, paint)
    }

    private companion object {
        /** About 600 icons at the default size; icons up to 300% are much bigger, so the cache is larger than it was. */
        const val MAX_CACHE_BYTES = 72 * 1024 * 1024

        /** Largest side an icon-pack drawable is first drawn at before its margin is trimmed. */
        const val MAX_PACK_RENDER = 1024

        /** How far a trimmed tile is scaled past its edges (see [fillTile]). */
        const val TILE_FILL_SCALE = 1.02f
    }
}

private fun Configuration.isNightMode(): Boolean =
    uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
