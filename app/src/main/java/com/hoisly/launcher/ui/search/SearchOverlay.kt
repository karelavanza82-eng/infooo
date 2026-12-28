package com.hoisly.launcher.ui.search

import com.akira.island.island.siriEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.ui.theme.LocalAccent
import com.hoisly.launcher.R
import com.hoisly.launcher.SearchMode
import com.hoisly.launcher.data.AppInfo
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import com.hoisly.launcher.ui.icon.AppIconImage
import com.hoisly.launcher.ui.icon.IconBadge
import com.hoisly.launcher.ui.icon.IconLabel
import com.hoisly.launcher.ui.shape.ContinuousRoundedShape
import com.hoisly.launcher.ui.theme.Tokens
import java.text.Collator
import java.util.Locale
import com.hoisly.launcher.data.letterSections
import com.hoisly.launcher.ui.library.AppListRow
import com.hoisly.launcher.ui.library.LetterIndexedList
import com.hoisly.launcher.ui.library.LibraryCallbacks
import com.hoisly.launcher.ui.theme.Motion

/** What search reports back. */
interface SearchCallbacks {
    fun onLaunch(app: AppInfo, bounds: Rect)
    fun onLongPress(app: AppInfo, bounds: Rect)
    fun onWebSearch(query: String)
    fun onClose()
}

/**
 * Search over the blurred Home Screen, in one of two looks from iOS27L:
 * - [SearchMode.Spotlight] (home screen swipe): suggestions on top, the field above the keyboard;
 * - [SearchMode.Library] (App Library pill): field on top and every app A–Z with a letter index.
 * Matching is local and instant; Enter opens the best match.
 */
@Composable
fun SearchOverlay(
    mode: SearchMode?,
    apps: List<AppInfo>,
    suggestions: List<AppInfo>,
    callbacks: SearchCallbacks,
) {
    BackHandler(enabled = mode != null, onBack = callbacks::onClose)
    var lastMode by remember { mutableStateOf(mode) }
    if (mode != null) lastMode = mode
    AnimatedVisibility(
        visible = mode != null,
        enter = fadeIn(Motion.fade()) + slideInVertically(Motion.expand()) { -it / 12 },
        exit = fadeOut(Motion.fade()) + slideOutVertically(Motion.expand()) { -it / 12 },
    ) {
        var query by remember { mutableStateOf("") }
        val results = remember(query, apps) { search(apps, query) }
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val prefs = remember { ctx.getSharedPreferences("search_style", android.content.Context.MODE_PRIVATE) }
        var style27 by remember { mutableStateOf(prefs.getBoolean("ios27", true)) }
        val toggle = { style27 = !style27; prefs.edit().putBoolean("ios27", style27).apply() }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (style27 && lastMode != SearchMode.Library) 0.24f else 0.45f))
                .pointerInput(Unit) { detectTapGestures { callbacks.onClose() } }
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding(),
        ) {
            when (lastMode) {
                SearchMode.Library -> LibrarySearch(query, { query = it }, results, callbacks)
                else -> if (style27) Spotlight27(query, { query = it }, apps, results, suggestions, callbacks, toggle)
                    else {
                        SpotlightSearch(query, { query = it }, results, suggestions, callbacks)
                        StyleChip("27", toggle, Modifier.align(Alignment.TopCenter))
                    }
            }
        }
    }
}

// region Spotlight

@Composable
private fun SpotlightSearch(
    query: String,
    onQueryChange: (String) -> Unit,
    results: List<AppInfo>,
    suggestions: List<AppInfo>,
    callbacks: SearchCallbacks,
) {
    var showMore by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(24.dp))
        if (query.isBlank()) {
            if (suggestions.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp)) {
                    Text(stringResource(R.string.search_suggestions), color = Tokens.TextSecondary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (suggestions.size > SUGGESTIONS_ROW) {
                        Text(
                            stringResource(if (showMore) R.string.search_show_less else R.string.search_show_more),
                            color = Tokens.TextSecondary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable(interactionSource = null, indication = null) { showMore = !showMore },
                        )
                    }
                }
                SuggestionsCard(suggestions.take(if (showMore) SUGGESTIONS_ROW * 2 else SUGGESTIONS_ROW), callbacks)
            }
        } else {
            ResultsCard(query, results.take(MAX_SPOTLIGHT_RESULTS), callbacks)
        }
        Spacer(Modifier.weight(1f))
        SearchField(
            query = query,
            onQueryChange = onQueryChange,
            hint = stringResource(R.string.search_hint),
            onSubmit = { submit(query, results, callbacks) },
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }
}

@Composable
private fun SuggestionsCard(apps: List<AppInfo>, callbacks: SearchCallbacks) {
    Column(
        Modifier
            .fillMaxWidth()
            .glass(ContinuousRoundedShape(28.dp))
            .consumeTaps()
            .padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        apps.chunked(SUGGESTIONS_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { app ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        TappableIcon(app, 62.dp, callbacks)
                        Spacer(Modifier.height(6.dp))
                        IconLabel(app.label)
                    }
                }
                repeat(SUGGESTIONS_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ResultsCard(query: String, results: List<AppInfo>, callbacks: SearchCallbacks) {
    Column(
        Modifier
            .fillMaxWidth()
            .glass(ContinuousRoundedShape(24.dp))
            .consumeTaps()
            .padding(vertical = 6.dp),
    ) {
        results.forEach { app -> ResultRow(app, callbacks) }
        // Always offer a web search for the query, handled by the user's browser.
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { callbacks.onWebSearch(query) }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Public, contentDescription = null, tint = Tokens.TextPrimary, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(14.dp))
            Text(
                stringResource(R.string.search_web, query),
                color = Tokens.TextPrimary,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// endregion

@Composable
private fun StyleChip(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text("Gaya $label", color = Tokens.TextSecondary, fontSize = 12.sp,
        modifier = modifier.clickable(interactionSource = null, indication = null, onClick = onClick).padding(8.dp))
}

/** Gaya iOS 27: kolom "Cari atau Tanya" di atas, kartu gelap di bawahnya. */
@Composable
private fun Spotlight27(
    query: String, onQueryChange: (String) -> Unit, apps: List<AppInfo>, results: List<AppInfo>, suggestions: List<AppInfo>,
    callbacks: SearchCallbacks, onToggle: () -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("search_style", android.content.Context.MODE_PRIVATE) }
    var recent by remember { mutableStateOf(prefs.getString("recent", "").orEmpty().split('\n').filter { it.isNotBlank() }) }
    fun save(list: List<String>) { recent = list; prefs.edit().putString("recent", list.joinToString("\n")).apply() }
    fun remember27(text: String) = save((listOf(text) + recent).distinct().take(2))
    // Aplikasi yang dibuka dari sini masuk ke Pencarian Terakhir.
    val tracked = object : SearchCallbacks by callbacks {
        override fun onLaunch(app: AppInfo, bounds: Rect) { remember27(app.label.toString()); callbacks.onLaunch(app, bounds) }
    }
    val voice = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { r -> r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(onQueryChange) }
    // Hitam di atas, makin tembus ke bawah.
    val cardFill = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xD9000000), Color(0x80000000), Color(0x1A000000)))
    val card = ContinuousRoundedShape(36.dp)
    Column(Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
        Spacer(Modifier.height(4.dp))
        SearchField(
            query, onQueryChange, "Cari atau Tanya",
            { if (query.isNotBlank()) remember27(query.trim()); submit(query, results, tracked) },
            Modifier.clip(CircleShape).background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xD9000000), Color(0x73000000), Color(0x0D000000)))).siriLight(26.dp).darkRim(CircleShape), plain = true,
            topHit = results.firstOrNull()?.takeIf { query.isNotBlank() && it.label.toString().startsWith(query, ignoreCase = true) },
            onMic = {
                val ask = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                runCatching { voice.launch(ask) }
            },
        )
        Spacer(Modifier.height(8.dp))
        Column(Modifier.fillMaxWidth().clip(card).background(cardFill).siriLight(48.dp).darkRim(card).consumeTaps().padding(vertical = 14.dp)) {
            if (query.isBlank()) {
                suggestions.take(SUGGESTIONS_ROW * 2).chunked(SUGGESTIONS_ROW).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp)) {
                        row.forEach { app ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                TappableIcon(app, 60.dp, tracked)
                                Spacer(Modifier.height(6.dp))
                                IconLabel(app.label)
                            }
                        }
                        repeat(SUGGESTIONS_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                suggestions.firstOrNull()?.let { last ->
                    Recent27(last, "Terbaru", null, clock = true) { tracked.onLaunch(last, Rect.Zero) }
                }
                if (recent.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp)) {
                        Text("Pencarian Terakhir", color = Tokens.TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("Hapus", color = Tokens.TextSecondary, fontSize = 14.sp, modifier = Modifier.clickable { save(emptyList()) })
                    }
                    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(0.7.dp).background(Color.White.copy(alpha = 0.18f)))
                    recent.forEach { q ->
                        val app = apps.firstOrNull { it.label.toString() == q }
                        Recent27(app, q, if (app != null) "Aplikasi" else "Pencarian") {
                            if (app != null) tracked.onLaunch(app, Rect.Zero) else onQueryChange(q)
                        }
                    }
                }
            } else {
                results.take(MAX_SPOTLIGHT_RESULTS).forEach { ResultRow(it, tracked) }
                Text(stringResource(R.string.search_web, query), color = Tokens.TextPrimary, fontSize = 16.sp, maxLines = 1,
                    modifier = Modifier.fillMaxWidth().clickable { callbacks.onWebSearch(query) }.padding(horizontal = 18.dp, vertical = 12.dp))
            }
        }
        StyleChip("26", onToggle, Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun Recent27(app: AppInfo?, title: String, subtitle: String?, clock: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (app != null) AppIconImage(app = app, size = 32.dp)
        else Icon(Icons.Filled.Search, null, tint = Tokens.TextSecondary, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Tokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (subtitle != null) Text(subtitle, color = Tokens.TextSecondary, fontSize = 13.sp, maxLines = 1)
        }
        if (clock) Icon(Icons.Rounded.Schedule, null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

// endregion

/** Cahaya Siri AI yang sama (siriEdge): bergerak dan menyebar di bibir bawah, di belakang isi. */
private fun Modifier.siriLight(band: androidx.compose.ui.unit.Dp): Modifier = composed {
    val phase = rememberInfiniteTransition(label = "siri").animateFloat(
        0f, 6.2832f, infiniteRepeatable(tween(2250, easing = LinearEasing)), label = "phase",
    )
    drawWithContent {
        siriEdge(phase.value, minOf(size.height * 0.4f, band.toPx()))
        drawContent()
    }
}

/** Tepi kaca gelap: garis cahaya tipis, terang di atas dan bawah, redup di tengah. */
private fun Modifier.darkRim(shape: androidx.compose.ui.graphics.Shape): Modifier = drawWithContent {
    drawContent()
    val rim = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.38f),
        0.25f to Color.White.copy(alpha = 0.08f),
        0.75f to Color.White.copy(alpha = 0.06f),
        1f to Color.White.copy(alpha = 0.26f),
    )
    drawOutline(shape.createOutline(size, layoutDirection, this), rim, style = Stroke(1.5.dp.toPx()))
}

// region App Library search

@Composable
private fun LibrarySearch(query: String, onQueryChange: (String) -> Unit, results: List<AppInfo>, callbacks: SearchCallbacks) {
    // A–Z sections; digits and symbols go under "#".
    val sections = remember(results) { letterSections(results) { it.label } }
    val rows = remember(callbacks) { callbacks.asLibraryCallbacks() }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            SearchField(
                query = query,
                onQueryChange = onQueryChange,
                hint = stringResource(R.string.library_title),
                onSubmit = { submit(query, results, callbacks) },
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(R.string.action_cancel),
                color = Tokens.TextPrimary,
                fontSize = 16.sp,
                modifier = Modifier
                    .clickable(interactionSource = null, indication = null, onClick = callbacks::onClose)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
        LetterIndexedList(sections, rows, Modifier.weight(1f).consumeTaps())
    }
}

// endregion

// region Shared parts

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    hint: String,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    plain: Boolean = false,
    onMic: (() -> Unit)? = null,
    topHit: AppInfo? = null,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    Row(
        modifier
            .fillMaxWidth()
            .height(if (plain) 74.dp else 50.dp)
            .then(if (plain) Modifier else Modifier.glass(CircleShape, profile = GlassProfile.Button))
            .consumeTaps()
            .padding(horizontal = if (plain) 24.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = Tokens.TextSecondary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) Text(hint, color = Tokens.TextSecondary, fontSize = if (plain) 20.sp else 17.sp)
            // Saran sebaris: sisa nama aplikasi teratas + "Buka", tepat setelah teks yang diketik.
            if (topHit != null) Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = Color.Transparent))
                    append(query)
                    pop()
                    pushStyle(androidx.compose.ui.text.SpanStyle(background = Color.White.copy(alpha = 0.16f)))
                    append(topHit.label.toString().drop(query.length) + " — Buka")
                    pop()
                },
                color = Tokens.TextPrimary, fontSize = if (plain) 20.sp else 17.sp, maxLines = 1,
                fontFamily = com.hoisly.launcher.ui.theme.HoislyFonts.SfUi,
            )
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(fontFamily = com.hoisly.launcher.ui.theme.HoislyFonts.SfUi, color = Tokens.TextPrimary, fontSize = if (plain) 20.sp else 17.sp),
                cursorBrush = SolidColor(LocalAccent.current.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
            )
        }
        if (query.isEmpty() && onMic != null) {
            Icon(Icons.Rounded.Mic, "Suara", tint = Tokens.TextSecondary,
                modifier = Modifier.size(22.dp).clickable(interactionSource = null, indication = null, onClick = onMic))
        }
        if (topHit != null) {
            AppIconImage(app = topHit, size = 30.dp)
        } else if (query.isNotEmpty()) {
            Icon(
                Icons.Rounded.Cancel,
                contentDescription = null,
                tint = Tokens.TextSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable(interactionSource = null, indication = null) { onQueryChange("") },
            )
        }
    }
}

@Composable
private fun ResultRow(app: AppInfo, callbacks: SearchCallbacks) {
    AppListRow(app, remember(callbacks) { callbacks.asLibraryCallbacks() })
}

/** Search rows are the App Library's list rows. */
private fun SearchCallbacks.asLibraryCallbacks(): LibraryCallbacks = object : LibraryCallbacks {
    override fun onLaunch(app: AppInfo, bounds: Rect) = this@asLibraryCallbacks.onLaunch(app, bounds)
    override fun onLongPress(app: AppInfo, bounds: Rect, pointer: androidx.compose.ui.geometry.Offset) =
        this@asLibraryCallbacks.onLongPress(app, bounds)
}

@Composable
private fun TappableIcon(app: AppInfo, size: androidx.compose.ui.unit.Dp, callbacks: SearchCallbacks) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    AppIconImage(
        app = app,
        size = size,
        badge = IconBadge.Shown,
        modifier = Modifier
            .onGloballyPositioned { bounds = it.boundsInWindow() }
            .pointerInput(app.key) {
                detectTapGestures(
                    onTap = { callbacks.onLaunch(app, bounds) },
                    onLongPress = { callbacks.onLongPress(app, bounds) },
                )
            },
    )
}

/** Stops taps on content from reaching the "tap outside to close" handler behind it. */
private fun Modifier.consumeTaps(): Modifier = pointerInput(Unit) { detectTapGestures { } }

private fun submit(query: String, results: List<AppInfo>, callbacks: SearchCallbacks) {
    when {
        results.isNotEmpty() && query.isNotBlank() -> callbacks.onLaunch(results.first(), Rect.Zero)
        query.isNotBlank() -> callbacks.onWebSearch(query)
    }
}

/**
 * Apps matching [query], best first: label starts with it, then a word starts with it,
 * then it appears anywhere. An empty query returns every app A–Z.
 */
internal fun search(apps: List<AppInfo>, query: String): List<AppInfo> {
    val collator = Collator.getInstance()
    val sorted = apps.sortedWith(compareBy<AppInfo, String>(collator) { it.label }.thenBy { it.key })
    val q = query.trim().lowercase(Locale.getDefault())
    if (q.isEmpty()) return sorted
    return sorted
        .mapNotNull { app ->
            val label = app.label.lowercase(Locale.getDefault())
            // Also match the Latin spelling of Cyrillic names: "tel" finds «Телефон».
            val rank = listOf(label, transliterate(label)).minOf { name ->
                when {
                    name.startsWith(q) -> 0
                    name.split(' ', '-', '.', '_').any { it.startsWith(q) } -> 1
                    q in name -> 2
                    else -> Int.MAX_VALUE
                }
            }
            if (rank == Int.MAX_VALUE) null else rank to app
        }
        .sortedBy { it.first }
        .map { it.second }
}

private val CyrillicToLatin: Map<Char, String> = mapOf(
    'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e", 'ё' to "e", 'ж' to "zh",
    'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m", 'н' to "n", 'о' to "o",
    'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'у' to "u", 'ф' to "f", 'х' to "h", 'ц' to "ts",
    'ч' to "ch", 'ш' to "sh", 'щ' to "sch", 'ъ' to "", 'ы' to "y", 'ь' to "", 'э' to "e", 'ю' to "yu", 'я' to "ya",
)

/** Lower-case Cyrillic → Latin, other characters unchanged. */
private fun transliterate(text: String): String = buildString {
    text.forEach { c -> append(CyrillicToLatin[c] ?: c.toString()) }
}

private const val SUGGESTIONS_ROW = 4
private const val MAX_SPOTLIGHT_RESULTS = 6

// endregion
