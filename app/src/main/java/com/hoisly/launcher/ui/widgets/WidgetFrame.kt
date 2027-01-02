package com.hoisly.launcher.ui.widgets

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.Density
import com.hoisly.launcher.data.WidgetTextColor
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.hoisly.launcher.data.AppWidgetEntry
import com.hoisly.launcher.data.PageWidgetEntry
import com.hoisly.launcher.data.WidgetStackEntry
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.hoisly.launcher.R
import com.hoisly.launcher.data.AppInfo
import com.hoisly.launcher.data.CalendarEvent
import com.hoisly.launcher.data.WeatherCondition
import com.hoisly.launcher.data.atNow
import com.hoisly.launcher.data.WeatherState
import com.hoisly.launcher.data.WidgetEntry
import com.hoisly.launcher.data.WidgetKind
import com.hoisly.launcher.data.WidgetSize
import com.hoisly.launcher.data.WidgetVisualStyle
import com.hoisly.launcher.ui.glass.glass
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.shape.ContinuousRoundedShape
import com.hoisly.launcher.ui.shape.continuousRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.LayoutDirection
import com.hoisly.launcher.ui.shape.shapeBorder
import com.hoisly.launcher.ui.theme.Tokens

/**
 * Size every widget is designed at (iOS widget points). The content is laid out at this
 * size and scaled to the space it gets, so a widget looks the same on any grid or screen.
 */
val WidgetSize.designSize: DpSize
    get() = when (this) {
        WidgetSize.Small -> DpSize(170.dp, 170.dp)
        WidgetSize.Medium -> DpSize(364.dp, 170.dp)
        WidgetSize.Large -> DpSize(364.dp, 382.dp)
        WidgetSize.Tall -> DpSize(82.dp, 170.dp)
        WidgetSize.TallLarge -> DpSize(170.dp, 364.dp)
        WidgetSize.Pill -> DpSize(170.dp, 82.dp)
        WidgetSize.Strip -> DpSize(364.dp, 82.dp)
        WidgetSize.Tiny -> DpSize(82.dp, 82.dp)
        WidgetSize.Wide -> DpSize(267.dp, 170.dp)
        WidgetSize.Big -> DpSize(364.dp, 276.dp)
    }

/**
 * Corner radius at [designSize], the same for every size like iOS. Fitted to a real iOS home screen
 * widget (0.163 of the small widget's side, 39.5 px on a 243 px card). Narrow widgets are limited by [continuousRect].
 */
internal val WidgetRadius = 30.dp

/** Seberapa "gendut" kartu widget: sisi tengah lebih lebar daripada ujungnya (bagian dari setengah sisi pendek). */
private const val WIDGET_FAT = 0f

/** Sudut continuous lalu ditarik ke dalam ke arah ujung, jadi tiap sisi melembung halus dan tetap di dalam batas. */
internal fun fatWidgetPath(w: Float, h: Float, radius: Float): Path {
    val path = Path()
    if (w <= 0f || h <= 0f) return path
    val measure = PathMeasure().apply { setPath(continuousRect(w, h, radius), false) }
    val halfW = w / 2f
    val halfH = h / 2f
    val depth = WIDGET_FAT * minOf(halfW, halfH)
    val steps = 360
    for (i in 0 until steps) {
        val p = measure.getPosition(measure.length * i / steps)
        val nx = (p.x - halfW) / halfW
        val ny = (p.y - halfH) / halfH
        val x = halfW + (p.x - halfW) * (1f - depth / halfW * ny * ny)
        val y = halfH + (p.y - halfH) * (1f - depth / halfH * nx * nx)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/** The corner of every home screen widget; [size] scales it like the widget's content, null = unscaled. */
internal data class WidgetShape(private val size: WidgetSize? = null) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val design = this.size?.designSize
        val scale = if (design == null) 1f else with(density) {
            minOf(size.width / design.width.toPx(), size.height / design.height.toPx())
        }
        val radius = with(density) { WidgetRadius.toPx() } * scale
        return Outline.Generic(libraryTilePath(size.width, size.height, radius))
    }
}

/** Live data that widgets show. Provided once by the home screen. */
@Immutable
data class WidgetEnvironment(
    val weather: WeatherState = WeatherState(),
    val suggestions: List<AppInfo> = emptyList(),
    val events: List<CalendarEvent> = emptyList(),
    val calendarAllowed: Boolean = false,
)

val LocalWidgetEnvironment = compositionLocalOf { WidgetEnvironment() }

/** Foreground color follows the selected per-widget Light/Dark appearance. */
val LocalWidgetForeground = compositionLocalOf { Color.White }
/** Text colour picked in the colour panel; null = the widget's own. */
internal val LocalCustomInk = compositionLocalOf<Color?> { null }

/**
 * A widget's card filling the size given by [modifier]. The content is laid out on a canvas
 * with the design height (see [designSize]) and the card's aspect ratio, then scaled to the
 * card, so text keeps its proportions while the card uses all the space it gets.
 */
@Composable
fun WidgetBody(entry: WidgetEntry, modifier: Modifier = Modifier) {
    val currentGlass = LocalGlassStyle.current
    val wallpaperTint = rememberWallpaperTint()
    val widgetGlass = when (entry.visualStyle) {
        WidgetVisualStyle.LiquidGlass, WidgetVisualStyle.LiquidDark, WidgetVisualStyle.LiquidLight -> currentGlass.copy(
            tintAlpha = 0.018f,
            fallback = Color.White.copy(alpha = 0.035f),
        )
        // Auto is the classic Hiosly FROSTED blur (never the Liquid lens - that is what "Liquid Glass" is for).
        WidgetVisualStyle.Auto, WidgetVisualStyle.FrostedDark, WidgetVisualStyle.FrostedLight -> currentGlass
        else -> currentGlass
    }.let { glass ->
        // Grafik Rendah: widget bergaya terang tetap punya dasar terang supaya teks gelapnya terbaca.
        val light = entry.visualStyle == WidgetVisualStyle.Light || entry.visualStyle == WidgetVisualStyle.FrostedLight ||
            entry.visualStyle == WidgetVisualStyle.LiquidLight
        if (glass.flat) glass.copy(fallback = if (light) Color(0xB3F2F2F4) else com.hoisly.launcher.ui.theme.Tokens.GlassFlat) else glass
    }
    val hasMedia = entry.kind.supportsMediaBackground && entry.photo != null
    WidgetColors.load(LocalContext.current)
    val customText = WidgetColors.text(entry.id)
    val foreground = customText ?: when {
        // Over a photo / video the text is white (like the reference widget over the leopard picture).
        hasMedia -> Color.White
        entry.visualStyle == WidgetVisualStyle.Light ||
            entry.visualStyle == WidgetVisualStyle.FrostedLight ||
            entry.visualStyle == WidgetVisualStyle.LiquidLight -> Color(0xFF17181C)
        // Auto: very light wallpapers get dark text, everything else white.
        entry.visualStyle == WidgetVisualStyle.Forest -> ForestInk
        entry.visualStyle == WidgetVisualStyle.Auto && wallpaperTint.luminance() > 0.72f -> Color(0xFF17181C)
        else -> Color.White
    }.let { own ->
        // Optional text colour of the older widgets (long-press menu).
        val onDark = own.luminance() > 0.5f
        when (entry.textColor) {
            WidgetTextColor.Default -> own
            WidgetTextColor.Wallpaper -> readableInk(wallpaperTint, onDark)
            WidgetTextColor.Colorful -> readableInk(ColorfulInks[entry.kind.ordinal % ColorfulInks.size], onDark)
        }
    }
    val customMedia = entry.kind.supportsMediaBackground && entry.photo != null
    val photoContext = LocalContext.current
    val photoGeneration = com.hoisly.launcher.data.WidgetPhotos.generation
    // Only a still picture with really transparent pixels is a "no background" cut-out. A video never is: it always
    // gets the rounded card and fills it edge to edge.
    val transparentPhoto by androidx.compose.runtime.produceState(
        entry.kind == WidgetKind.Photo && entry.photo != null &&
            !com.hoisly.launcher.data.WidgetPhotos.video(photoContext, entry.id).isFile &&
            com.hoisly.launcher.data.WidgetPhotos.cached(entry.id)?.hasAlpha() == true,
        entry.id, entry.photo, photoGeneration,
    ) {
        value = entry.kind == WidgetKind.Photo && entry.photo != null &&
            !com.hoisly.launcher.data.WidgetPhotos.video(photoContext, entry.id).isFile &&
            com.hoisly.launcher.data.WidgetPhotos.load(photoContext, entry.id)?.hasAlpha() == true
    }
    CompositionLocalProvider(LocalGlassStyle provides widgetGlass, LocalWidgetForeground provides foreground, LocalWidgetTint provides wallpaperTint, LocalCustomInk provides customText) {
        BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
            val design = entry.size.designSize
            val scale = min(maxWidth / design.width.value, maxHeight / design.height.value).value
            val canvas = DpSize(maxWidth / scale, maxHeight / scale)
            val shape = ContinuousRoundedShape(WidgetRadius * scale)
            Box(
                Modifier
                    .fillMaxSize()
                    .then(
                        if (entry.kind == WidgetKind.BoldClock || (entry.kind == WidgetKind.Photo && transparentPhoto)) Modifier
                        else Modifier.widgetRim(entry.id, WidgetShape(entry.size)),
                    )
                    .then(
                        when {
                            entry.kind == WidgetKind.BoldClock -> Modifier
                            // A photo card covers its whole area: a live glass shader behind it only adds tearing
                            // while a Smart Stack slides, so it gets a plain clip.
                            // A transparent PNG gets no card at all: no clip, no background, no border, so no edges show.
                            entry.kind == WidgetKind.Photo && entry.photo != null && transparentPhoto -> Modifier
                            entry.kind == WidgetKind.Photo && entry.photo != null -> Modifier.clip(WidgetShape(entry.size))
                            // Own photo / video background: it replaces the glass card.
                            customMedia -> Modifier.clip(WidgetShape(entry.size))
                            else -> Modifier.clip(WidgetShape(entry.size)).widgetBackground(entry, shape)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (customMedia) WidgetMediaBackdrop(entry)
                if (entry.kind == WidgetKind.BoldClock) {
                    // Jam kaca mengambil potongan wallpaper menurut piksel layar. Lewat graphicsLayer yang diskalakan,
                    // potongannya meleset, jadi ukurannya diskalakan lewat density saja.
                    val density = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale)) {
                        Box(Modifier.fillMaxSize()) { WidgetContent(entry) }
                    }
                } else {
                    Box(
                        Modifier
                            .requiredSize(canvas)
                            .graphicsLayer { scaleX = scale; scaleY = scale },
                    ) { WidgetContent(entry) }
                }
            }
        }
    }
}

/**
 * Every built-in widget is laid out on a fixed design size. The app theme's body text has a 24 sp line height and the
 * system font size scales on top of it, which cuts off small rows and cells, so neither applies inside a widget.
 */
@Composable
private fun WidgetContent(entry: WidgetEntry) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
        ProvideTextStyle(LocalTextStyle.current.copy(lineHeight = TextUnit.Unspecified)) { WidgetKindContent(entry) }
    }
}

@Composable
private fun WidgetKindContent(entry: WidgetEntry) {
    if (entry.size !in entry.kind.sizes) {
        // Sizes without their own design reuse the closest one, scaled down to fit.
        val s = entry.size.span
        val base = entry.kind.sizes.minBy { kotlin.math.abs(it.span.columns.toFloat() / it.span.rows - s.columns.toFloat() / s.rows) }
        val scale = minOf(1f, entry.size.designSize.width / base.designSize.width, entry.size.designSize.height / base.designSize.height).coerceAtLeast(0.2f)
        val d = androidx.compose.ui.platform.LocalDensity.current
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density * scale, d.fontScale),
        ) { WidgetKindContent(entry.copy(size = base)) }
        return
    }
    when (entry.kind) {
        WidgetKind.Clock -> if (entry.size == WidgetSize.Small) AnalogClockWidget() else WorldClockWidget()
        WidgetKind.DigitalClock -> DigitalClockWidget(entry)
        WidgetKind.BoldClock -> BoldClockWidget(entry)
        WidgetKind.Calendar -> if (entry.size == WidgetSize.Small) MonthWidget() else UpNextWidget()
        WidgetKind.Weather -> WeatherWidget(entry.size)
        WidgetKind.Photo -> PhotoWidget(entry)
        WidgetKind.Battery -> if (entry.size == WidgetSize.Tall) TallBatteryWidget() else BatteryWidget()
        WidgetKind.Suggestions -> SuggestionsWidget(entry.size)
        WidgetKind.Music -> if (entry.size == WidgetSize.Small) MusicWidget() else MusicLyricsWidget()
        WidgetKind.Agenda -> AgendaWidget(entry.size)
        WidgetKind.Quote -> QuoteWidget(entry.size, entry.quoteText, entry.quoteAuthor)
        WidgetKind.SunProgress -> SunProgressWidget(entry.size)
        WidgetKind.Prayer -> PrayerWidget(entry.size)
        WidgetKind.Countdown -> CountdownWidget(entry)
        WidgetKind.DeviceBattery -> DeviceBatteryWidget(entry.size)
        WidgetKind.DateBig -> DateBigWidget(entry.size)
        WidgetKind.AlbumArt -> AlbumArtWidget(entry.size)
        WidgetKind.CountdownList -> CountdownListWidget(entry)
    }
}

@Composable
private fun Modifier.widgetBackground(entry: WidgetEntry, shape: ContinuousRoundedShape): Modifier {
    // Warna polos dan garis tepinya mengikuti bentuk gendut; kaca tetap memakai [shape] lalu dipotong oleh pemanggil.
    val fat = WidgetShape(entry.size)
    return when {
    // A colour picked in the colour panel wins over every style.
    WidgetColors.card(entry.id) != null -> background(WidgetColors.card(entry.id)!!, fat)
    entry.kind == WidgetKind.BoldClock -> this
    // Countdown palettes are solid cards like the reference; "follow widget style" falls through to the normal styles.
    (entry.kind == WidgetKind.Countdown || entry.kind == WidgetKind.CountdownList) && refPaletteBackground(entry) != null ->
        background(refPaletteBackground(entry)!!, fat).shapeBorder(1.dp, Color.White.copy(alpha = 0.10f), fat)
    // Album art covers the whole card.
    entry.kind == WidgetKind.AlbumArt -> background(Color(0xFF1C1C1E), fat)
    else -> when (entry.visualStyle) {
    WidgetVisualStyle.LiquidGlass -> glass(shape, tint = Color.White.copy(alpha = 0.018f), stroke = Color.Transparent)
    // Dark / light versions of the two glass materials: same glass, a dark or a light veil on top.
    WidgetVisualStyle.LiquidDark -> glass(shape, tint = Color(0xFF0B0D12).copy(alpha = 0.34f), stroke = Color.Transparent)
    WidgetVisualStyle.LiquidLight -> glass(shape, tint = Color.White.copy(alpha = 0.40f), stroke = Color.Transparent)
    WidgetVisualStyle.FrostedDark -> glass(shape, tint = Color(0xFF101216).copy(alpha = 0.55f), stroke = Color.Transparent)
    WidgetVisualStyle.FrostedLight -> glass(shape, tint = Color.White.copy(alpha = 0.55f), stroke = Color.Transparent)
    // Blurred glass whose tint is the wallpaper's main colour.
    WidgetVisualStyle.Auto -> glass(shape, tint = LocalWidgetTint.current.copy(alpha = 0.34f), stroke = Color.Transparent)
    WidgetVisualStyle.Forest -> background(Brush.verticalGradient(listOf(Color(0xFF1F5238), Color(0xFF0D281C))), fat)
        .shapeBorder(1.dp, Color(0xFFB8E6C8).copy(alpha = 0.14f), fat)
    WidgetVisualStyle.Light -> background(Color(0xFFF4F5F8), fat).shapeBorder(1.dp, Color.White.copy(alpha = 0.9f), fat)
    WidgetVisualStyle.Dark -> when (entry.kind) {
        WidgetKind.Suggestions -> glass(shape, tint = Color.White.copy(alpha = 0.06f), stroke = Color.Transparent)
        WidgetKind.Weather -> {
            val nowMillis by rememberNow(60_000)
            val forecast = LocalWidgetEnvironment.current.weather.forecast?.atNow(nowMillis)
            background(weatherBrush(forecast?.condition, forecast?.isDay ?: false), fat)
                .shapeBorder(1.dp, WidgetStroke, fat)
        }
        // Sky that follows day / night at the weather place, and a deep green card for the prayer times.
        WidgetKind.SunProgress -> background(sunSkyBrush(), fat).shapeBorder(1.dp, WidgetStroke, fat)
        WidgetKind.Prayer -> background(prayerBrush(), fat).shapeBorder(1.dp, PrayerStroke, fat)
        else -> background(Tokens.WidgetBackground, fat).shapeBorder(1.dp, WidgetStroke, fat)
    }
    }
}
}

/** Accent inks of [WidgetTextColor.Colorful], one per widget kind. */
private val ColorfulInks = listOf(Color(0xFFD7F34A), Color(0xFFFF7ACB), Color(0xFF5AD7FF), Color(0xFFFFB347), Color(0xFFB794FF), Color(0xFF5CE08A))

/** Widgets whose texts follow [LocalWidgetForeground]; the countdowns have their own choice in their editor. */
internal val WidgetKind.supportsTextColor: Boolean
    get() = this !in setOf(WidgetKind.Photo, WidgetKind.AlbumArt, WidgetKind.BoldClock, WidgetKind.Countdown, WidgetKind.CountdownList)

/** Soft mint ink of the Forest widget style. */
internal val ForestInk = Color(0xFFE4F5EA)

/** Main colour of the wallpaper, for the Auto widget style. */
internal val LocalWidgetTint = androidx.compose.runtime.staticCompositionLocalOf { Color(0xFF3A3A44) }

private val WidgetStroke = Color.White.copy(alpha = 0.10f)

/** Sky colors behind the weather widget (top to bottom), measured from the iOS27L night widget. */
internal fun weatherColors(condition: WeatherCondition?, isDay: Boolean): List<Color> {
    val overcast = condition != null && condition !in setOf(WeatherCondition.Clear, WeatherCondition.MainlyClear, WeatherCondition.PartlyCloudy)
    return when {
        !isDay -> listOf(Color(0xFF101623), Color(0xFF232938))
        overcast -> listOf(Color(0xFF4E5F73), Color(0xFF7A8A9C))
        else -> listOf(Color(0xFF2C6CC9), Color(0xFF5C9DE2))
    }
}

internal fun weatherBrush(condition: WeatherCondition?, isDay: Boolean): Brush = Brush.verticalGradient(weatherColors(condition, isDay))

/**
 * What a tap at [position] (relative to the widget, 0..1 on both axes) refers to: the
 * suggested app under the finger for [WidgetKind.Suggestions], null otherwise.
 */
fun suggestionAt(entry: WidgetEntry, suggestions: List<AppInfo>, position: Offset): AppInfo? {
    if (entry.kind != WidgetKind.Suggestions) return null
    val columns = if (entry.size == WidgetSize.Small) 2 else 4
    val col = (position.x * columns).toInt().coerceIn(0, columns - 1)
    val row = (position.y * 2).toInt().coerceIn(0, 1)
    return suggestions.getOrNull(row * columns + col)
}

/** Number of apps a suggestions widget shows. */
fun WidgetSize.suggestionCount(): Int = if (this == WidgetSize.Small) 4 else 8

// region Names shown in the gallery and menus

val WidgetKind.titleRes: Int
    get() = when (this) {
        WidgetKind.Clock -> R.string.widget_clock
        WidgetKind.DigitalClock -> R.string.widget_digital_clock
        WidgetKind.BoldClock -> R.string.widget_bold_clock
        WidgetKind.Calendar -> R.string.widget_calendar
        WidgetKind.Weather -> R.string.widget_weather
        WidgetKind.Photo -> R.string.widget_photo
        WidgetKind.Battery -> R.string.widget_battery
        WidgetKind.Suggestions -> R.string.widget_suggestions
        WidgetKind.Music -> R.string.widget_music
        WidgetKind.Agenda -> R.string.widget_agenda
        WidgetKind.Quote -> R.string.widget_quote
        WidgetKind.SunProgress -> R.string.widget_sun
        WidgetKind.Prayer -> R.string.widget_prayer
        WidgetKind.Countdown -> R.string.widget_countdown
        WidgetKind.DeviceBattery -> R.string.widget_device_battery
        WidgetKind.DateBig -> R.string.widget_date_big
        WidgetKind.AlbumArt -> R.string.widget_album_art
        WidgetKind.CountdownList -> R.string.widget_countdown_list
    }

val WidgetKind.descriptionRes: Int
    get() = when (this) {
        WidgetKind.Clock -> R.string.widget_clock_description
        WidgetKind.DigitalClock -> R.string.widget_digital_clock_description
        WidgetKind.BoldClock -> R.string.widget_bold_clock_description
        WidgetKind.Calendar -> R.string.widget_calendar_description
        WidgetKind.Weather -> R.string.widget_weather_description
        WidgetKind.Photo -> R.string.widget_photo_description
        WidgetKind.Battery -> R.string.widget_battery_description
        WidgetKind.Suggestions -> R.string.widget_suggestions_description
        WidgetKind.Music -> R.string.widget_music_description
        WidgetKind.Agenda -> R.string.widget_agenda_description
        WidgetKind.Quote -> R.string.widget_quote_description
        WidgetKind.SunProgress -> R.string.widget_sun_description
        WidgetKind.Prayer -> R.string.widget_prayer_description
        WidgetKind.Countdown -> R.string.widget_countdown_description
        WidgetKind.DeviceBattery -> R.string.widget_device_battery_description
        WidgetKind.DateBig -> R.string.widget_date_big_description
        WidgetKind.AlbumArt -> R.string.widget_album_art_description
        WidgetKind.CountdownList -> R.string.widget_countdown_list_description
    }

/** Name of one size variant, e.g. "World Clock" or "Hourly Outlook". [variant] is kept for old call sites (one design left). */
@Suppress("UNUSED_PARAMETER")
fun variantTitleRes(kind: WidgetKind, size: WidgetSize, variant: Int = 1): Int = variantTitleRes1(kind, size)

/** Description of a kind. */
@Suppress("UNUSED_PARAMETER")
fun descriptionResFor(kind: WidgetKind, variant: Int = 1): Int = kind.descriptionRes

private fun variantTitleRes1(kind: WidgetKind, size: WidgetSize): Int = when (kind) {
    WidgetKind.Clock -> if (size == WidgetSize.Small) R.string.widget_variant_clock else R.string.widget_variant_world_clock
    WidgetKind.DigitalClock -> R.string.widget_variant_digital_clock
    WidgetKind.BoldClock -> R.string.widget_variant_bold_clock
    WidgetKind.Calendar -> if (size == WidgetSize.Small) R.string.widget_variant_month else R.string.widget_variant_up_next
    WidgetKind.Weather -> when (size) {
        WidgetSize.Small -> R.string.widget_variant_weather_snapshot
        WidgetSize.Medium -> R.string.widget_variant_hourly
        WidgetSize.Large -> R.string.widget_variant_full_forecast
        else -> R.string.widget_variant_weather_snapshot
    }
    WidgetKind.Photo -> when (size) {
        WidgetSize.Small -> R.string.widget_variant_photo_small
        WidgetSize.Medium -> R.string.widget_variant_photo_medium
        WidgetSize.Large -> R.string.widget_variant_photo_large
        else -> R.string.widget_variant_photo_small
    }
    WidgetKind.Battery -> R.string.widget_variant_status
    WidgetKind.Suggestions -> R.string.widget_variant_app_suggestion
    WidgetKind.Music -> R.string.widget_variant_music
    WidgetKind.Agenda -> R.string.widget_variant_agenda
    WidgetKind.Quote -> R.string.widget_variant_quote
    WidgetKind.SunProgress -> R.string.widget_variant_sun
    WidgetKind.Prayer -> R.string.widget_variant_prayer
    WidgetKind.Countdown -> R.string.widget_countdown
    WidgetKind.DeviceBattery -> R.string.widget_device_battery
    WidgetKind.DateBig -> R.string.widget_date_big
    WidgetKind.AlbumArt -> R.string.widget_album_art
    WidgetKind.CountdownList -> R.string.widget_countdown_list
}

// endregion

/**
 * Any page widget's card: a built-in widget, or another app's widget hosted live
 * ([live] = false draws its last snapshot instead, for previews and the dragged copy).
 *
 * @param onLongPress long press on a live hosted widget, with the finger in window coordinates.
 */
@Composable
fun PageWidgetBody(entry: PageWidgetEntry, modifier: Modifier = Modifier, live: Boolean = true, onLongPress: ((Offset) -> Unit)? = null) {
    when (entry) {
        is WidgetEntry -> WidgetBody(entry, modifier)
        is AppWidgetEntry -> if (live) HostedWidget(entry, modifier, onLongPress) else HostedSnapshot(entry, modifier)
        // Previews (menu, drag) show the stack's current widget; the home screen uses WidgetStackBody.
        is WidgetStackEntry -> PageWidgetBody(entry.currentItem, modifier, live, onLongPress)
    }
}

/**
 * Another app's widget, live. With a [cache] (a stack) the host view of a widget id is
 * created once and reattached, instead of being inflated again each time it is shown.
 */
@Composable
internal fun HostedWidget(
    entry: AppWidgetEntry,
    modifier: Modifier,
    onLongPress: ((Offset) -> Unit)?,
    cache: MutableMap<Int, HoislyWidgetHostView>? = null,
    onView: ((HoislyWidgetHostView) -> Unit)? = null,
) {
    val context = LocalContext.current
    val widgets = remember { AppWidgets.get(context) }
    val info = remember(entry.appWidgetId) { widgets.info(entry.appWidgetId) }
    if (info == null) {
        HostedSnapshot(entry, modifier)
        return
    }
    val currentLongPress by rememberUpdatedState(onLongPress)
    AndroidView(
        factory = { ctx ->
            cache?.get(entry.appWidgetId)?.also { (it.parent as? ViewGroup)?.removeView(it) }
                ?: (widgets.host.createView(ctx, entry.appWidgetId, info) as HoislyWidgetHostView).also { cache?.put(entry.appWidgetId, it) }
        },
        update = { view ->
            view.cornerRadius = 0f
            view.onLongPress = { pointer -> currentLongPress?.invoke(pointer) }
            onView?.invoke(view)
        },
        modifier = modifier.clip(WidgetShape()),
    )
}

/** Last image of a hosted widget, or a plain card with its name when there is none yet. */
@Composable
internal fun HostedSnapshot(entry: AppWidgetEntry, modifier: Modifier) {
    val shape = WidgetShape()
    val snapshot = AppWidgetSnapshots.get(entry.appWidgetId)
    Box(modifier.clip(shape).background(Tokens.WidgetBackground), contentAlignment = Alignment.Center) {
        if (snapshot != null) {
            Image(snapshot, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
        } else {
            val context = LocalContext.current
            val label = remember(entry.provider) { AppWidgets.get(context).providerLabel(entry.provider) }
            Text(label.orEmpty(), color = LocalWidgetForeground.current.copy(alpha = 0.68f), fontSize = 13.sp)
        }
    }
}

/** Pantulan tepi seperti Control Center: putih di atas / bawah, hitam di kiri / kanan. */
private fun Modifier.widgetRim(id: String, shape: Shape): Modifier = drawWithContent {
    drawContent()
    val white = WidgetColors.white(id)
    val black = WidgetColors.black(id)
    val outline = shape.createOutline(size, layoutDirection, this)
    // Tipis dan tegas seperti tepi Control Center: putih di atas/bawah, hitam samar di kiri/kanan.
    val line = androidx.compose.ui.graphics.drawscope.Stroke(0.9.dp.toPx())
    fun ends(color: Color, alpha: Float) = arrayOf(
        0f to color.copy(alpha = alpha), 0.3f to color.copy(alpha = 0f),
        0.7f to color.copy(alpha = 0f), 1f to color.copy(alpha = alpha),
    )
    drawOutline(outline, androidx.compose.ui.graphics.Brush.verticalGradient(*ends(Color.White, white)), style = line)
    drawOutline(outline, androidx.compose.ui.graphics.Brush.horizontalGradient(*ends(Color.Black, black)), style = line)
}

/** Garis yang sama dengan kotak App Library: sudut squircle dari kaca Liquid Glass. */
private fun libraryTilePath(w: Float, h: Float, radius: Float): Path {
    val o = com.hoisly.launcher.ui.glass.GlassOutline.continuous(w, h, radius)
    val a = o.topLeft
    val p = 2f / o.exponent
    // Kanan atas, kanan bawah, kiri bawah, kiri atas (searah jarum jam): pusat sudut dan sudut awalnya.
    val corners = listOf(
        floatArrayOf(w - a, a, -90f), floatArrayOf(w - a, h - a, 0f),
        floatArrayOf(a, h - a, 90f), floatArrayOf(a, a, 180f),
    )
    val path = Path()
    var first = true
    corners.forEach { (cx, cy, start) ->
        for (i in 0..24) {
            val t = Math.toRadians((start + i * 90f / 24f).toDouble())
            val c = kotlin.math.cos(t).toFloat()
            val s = kotlin.math.sin(t).toFloat()
            val x = cx + a * kotlin.math.sign(c) * Math.pow(kotlin.math.abs(c).toDouble(), p.toDouble()).toFloat()
            val y = cy + a * kotlin.math.sign(s) * Math.pow(kotlin.math.abs(s).toDouble(), p.toDouble()).toFloat()
            if (first) path.moveTo(x, y) else path.lineTo(x, y)
            first = false
        }
    }
    path.close()
    return path
}
