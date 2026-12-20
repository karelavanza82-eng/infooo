package com.hoisly.launcher.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.data.AppEntry
import com.hoisly.launcher.ui.home.AppMotion
import com.hoisly.launcher.ui.home.HomePreview
import com.hoisly.launcher.ui.home.UnlockMotion
import com.hoisly.launcher.ui.home.drawAppClose
import com.hoisly.launcher.ui.home.drawAppOpen
import com.hoisly.launcher.ui.shape.ContinuousRoundedShape
import com.hoisly.launcher.ui.theme.Curve
import com.hoisly.launcher.ui.theme.CurvePresets
import com.hoisly.launcher.ui.theme.CurveType
import com.hoisly.launcher.ui.theme.MotionCurves
import com.hoisly.launcher.ui.theme.PreviewKind
import com.hoisly.launcher.ui.theme.PropDef
import com.hoisly.launcher.ui.theme.PropMotion
import com.hoisly.launcher.ui.theme.TargetDef
import io.github.neoruaa.glasmio.core.LocalGlassColors
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// ======================================================================================================
// Hub: every animation of Hoisly that can be edited, grouped like the rest of Settings.
// ======================================================================================================

@Composable
fun MotionCurveHubScreen(onOpen: (String) -> Unit, onBack: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val version = MotionCurves.version
    val context = LocalContext.current
    val groups = remember { MotionCurves.defs.groupBy { it.group } }

    SettingsPage(title = "Editor kurva animasi", onBack = onBack) {
        item {
            SectionFooter(
                "Setiap animasi punya kurvanya sendiri: Bezier (titik kontrol bebas, bisa melewati 1 untuk pantulan), " +
                    "Spring (kekakuan + redaman) atau Linear. Ubah, lihat pratinjaunya langsung, dan nilainya dipakai di seluruh sistem.",
            )
        }
        item {
            SettingsCard {
                SwitchRow(
                    title = "Ikut slider kecepatan global",
                    description = "Nyala: kurva yang kamu ubah tetap dikalikan slider Animation speed, sama seperti nilai bawaan. Mati: angka kurva dipakai apa adanya.",
                    checked = MotionCurves.followGlobalSpeed,
                    onCheckedChange = MotionCurves::setFollowGlobalSpeed,
                )
                NavRow(Icons.Rounded.ContentCopy, "Salin kode kurva", onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Hoisly motion", MotionCurves.exportCode()))
                    Toast.makeText(context, "Kode kurva disalin", Toast.LENGTH_SHORT).show()
                }, showChevron = false)
                NavRow(Icons.Rounded.ContentPaste, "Tempel kode kurva", onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val text = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                    val n = MotionCurves.importCode(text)
                    Toast.makeText(context, if (n > 0) "$n pengaturan kurva dipakai" else "Bukan kode kurva Hoisly", Toast.LENGTH_SHORT).show()
                }, showChevron = false)
                if (MotionCurves.anyCustom) {
                    NavRow(Icons.Rounded.Restore, "Reset semua kurva ke bawaan", onClick = { MotionCurves.resetAll() },
                        titleColor = SettingsStyle.Destructive, showChevron = false)
                }
            }
        }
        groups.forEach { (group, targets) ->
            item(key = group) {
                SectionHeader(group)
                SettingsCard {
                    targets.forEach { t ->
                        NavRow(
                            icon = Icons.Rounded.Animation,
                            title = t.label,
                            onClick = { onOpen(t.id) },
                            value = if (MotionCurves.isTargetCustom(t.id)) "Diubah" else null,
                        )
                    }
                }
            }
        }
        item { SectionGap() }
    }
}

// ======================================================================================================
// Editor of one target: live preview on top, then one block per property.
// ======================================================================================================

@Composable
fun MotionCurveEditorScreen(vm: SettingsViewModel, targetId: String, onBack: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val version = MotionCurves.version
    val def = MotionCurves.target(targetId)
    if (def == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    // Raw clock (ms on the target's own timeline) written by the preview; -1 = not running. The graphs draw it as a playhead.
    val clock = remember(targetId) { mutableFloatStateOf(-1f) }
    val replay = remember(targetId) { mutableIntStateOf(0) }

    SettingsPage(title = def.label, onBack = onBack) {
        item { SectionFooter(def.info) }
        item {
            SectionHeader("Pratinjau langsung")
            MotionStage(vm, def, clock, replay)
            Box(Modifier.padding(top = 10.dp)) {
                SettingsCard {
                    NavRow(Icons.Rounded.Replay, "Putar ulang", onClick = { replay.intValue++ }, showChevron = false)
                }
            }
        }
        item {
            SectionHeader("Kecepatan target")
            SettingsCard {
                val sp = MotionCurves.speed(def.id)
                SliderRow(
                    title = "Kecepatan",
                    value = sp,
                    valueText = "%.2f×".format(sp),
                    onValueChange = { MotionCurves.setSpeed(def.id, (it * 20f).roundToInt() / 20f) },
                    onValueChangeFinished = {},
                    valueRange = 0.2f..4f,
                )
            }
        }
        def.props.forEach { p ->
            item(key = "${def.id}.${p.id}") { PropEditor(def, p, clock) }
        }
        if (MotionCurves.isTargetCustom(def.id)) {
            item {
                SectionGap()
                SettingsCard {
                    NavRow(Icons.Rounded.Restore, "Reset animasi ini ke bawaan", onClick = { MotionCurves.resetTarget(def.id) },
                        titleColor = SettingsStyle.Destructive, showChevron = false)
                }
            }
        }
        item { SectionGap() }
    }
}

// ------------------------------------------------------------------------------------------------------
// One property: type, graph, handles, presets, numbers.
// ------------------------------------------------------------------------------------------------------

@Composable
private fun PropEditor(def: TargetDef, p: PropDef, clock: State<Float>) {
    @Suppress("UNUSED_VARIABLE") val version = MotionCurves.version
    val key = "${def.id}.${p.id}"
    val pm = MotionCurves.prop(key)
    val custom = MotionCurves.isCustom(key)
    fun set(next: PropMotion) = MotionCurves.setProp(key, next)

    SectionHeader(if (custom) "${p.label}  ·  diubah" else p.label)
    SettingsCard {
        Text(
            p.info,
            color = SettingsStyle.SecondaryText,
            fontSize = SettingsStyle.SubtitleSize,
            modifier = Modifier.padding(horizontal = SettingsStyle.RowPadding, vertical = 10.dp),
        )
        if (!p.hasCurve) {
            SliderRow(
                title = p.label,
                value = pm.to.coerceIn(p.min, p.max),
                valueText = p.fmt.show(pm.to),
                onValueChange = { set(pm.copy(to = it)) },
                onValueChangeFinished = {},
                valueRange = p.min..p.max,
            )
        } else {
            Box(Modifier.padding(horizontal = SettingsStyle.RowPadding, vertical = 6.dp)) {
                SegmentedControl(
                    options = CurveType.values().map { it.label },
                    selectedIndex = pm.curve.type.ordinal,
                    onSelect = { set(pm.copy(curve = pm.curve.copy(type = CurveType.values()[it]))) },
                )
            }
            CurveGraph(pm, clock, onChange = { set(pm.copy(curve = it)) })

            // Ready-made starting points: they only fill in the numbers below.
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = SettingsStyle.RowPadding, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CurvePresets.all.forEach { (name, c) ->
                    PresetChip(name, selected = c == pm.curve) { set(pm.copy(curve = c)) }
                }
            }

            when (pm.curve.type) {
                CurveType.Bezier -> {
                    val c = pm.curve
                    NumSlider("X1 (titik kontrol 1)", c.x1, 0f..1f) { set(pm.copy(curve = c.copy(x1 = it))) }
                    NumSlider("Y1 (titik kontrol 1)", c.y1, -1f..2f) { set(pm.copy(curve = c.copy(y1 = it))) }
                    NumSlider("X2 (titik kontrol 2)", c.x2, 0f..1f) { set(pm.copy(curve = c.copy(x2 = it))) }
                    NumSlider("Y2 (titik kontrol 2)", c.y2, -1f..2f) { set(pm.copy(curve = c.copy(y2 = it))) }
                }
                CurveType.Spring -> {
                    val c = pm.curve
                    SliderRow(
                        title = "Kekakuan (stiffness)",
                        value = c.stiffness.coerceIn(20f, 1500f),
                        valueText = c.stiffness.roundToInt().toString(),
                        onValueChange = { set(pm.copy(curve = c.copy(stiffness = it.roundToInt().toFloat()))) },
                        onValueChangeFinished = {},
                        valueRange = 20f..1500f,
                    )
                    NumSlider("Redaman (damping ratio)", c.damping, 0.1f..2f) { set(pm.copy(curve = c.copy(damping = it))) }
                    ReadRow("Lama alami spring", "${c.settleMs} ms")
                }
                CurveType.Linear -> Unit
            }
            if (pm.curve.type != CurveType.Spring) {
                SliderRow(
                    title = "Durasi",
                    value = pm.durMs.toFloat().coerceIn(20f, 2000f),
                    valueText = "${pm.durMs} ms",
                    onValueChange = { set(pm.copy(durMs = it.roundToInt())) },
                    onValueChangeFinished = {},
                    valueRange = 20f..2000f,
                )
            }
            SliderRow(
                title = "Jeda mulai (delay)",
                value = pm.delayMs.toFloat().coerceIn(0f, 1500f),
                valueText = "${pm.delayMs} ms",
                onValueChange = { set(pm.copy(delayMs = it.roundToInt())) },
                onValueChangeFinished = {},
                valueRange = 0f..1500f,
            )
            SliderRow(
                title = "Nilai awal",
                value = pm.from.coerceIn(p.min, p.max),
                valueText = p.fmt.show(pm.from),
                onValueChange = { set(pm.copy(from = it)) },
                onValueChangeFinished = {},
                valueRange = p.min..p.max,
            )
            SliderRow(
                title = "Nilai akhir",
                value = pm.to.coerceIn(p.min, p.max),
                valueText = p.fmt.show(pm.to),
                onValueChange = { set(pm.copy(to = it)) },
                onValueChangeFinished = {},
                valueRange = p.min..p.max,
            )
        }
        if (custom) {
            NavRow(Icons.Rounded.Restore, "Reset properti ini", onClick = { MotionCurves.resetProp(key) },
                titleColor = SettingsStyle.Destructive, showChevron = false)
        }
    }
}

@Composable
private fun NumSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    SliderRow(
        title = title,
        value = value.coerceIn(range.start, range.endInclusive),
        valueText = "%.2f".format(value),
        onValueChange = { onChange((it * 100f).roundToInt() / 100f) },
        onValueChangeFinished = {},
        valueRange = range,
    )
}

@Composable
private fun ReadRow(title: String, value: String) {
    SettingsRow(onClick = null) {
        RowTitle(title, modifier = Modifier.weight(1f))
        RowValue(value)
    }
}

@Composable
private fun PresetChip(name: String, selected: Boolean, onClick: () -> Unit) {
    val accent = LocalGlassColors.current.accent
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (selected) accent else Color.White.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

// ------------------------------------------------------------------------------------------------------
// Curve graph: drag the two white handles of a Bezier; a Spring shows its real response.
// ------------------------------------------------------------------------------------------------------

private const val GRAPH_Y_MIN = -0.75f
private const val GRAPH_Y_MAX = 1.75f

@Composable
private fun CurveGraph(pm: PropMotion, clock: State<Float>, onChange: (Curve) -> Unit) {
    val accent = LocalGlassColors.current.accent
    val curveNow = rememberUpdatedState(pm.curve)
    val onChangeNow = rememberUpdatedState(onChange)
    val pmNow = rememberUpdatedState(pm)
    val pad = 18f

    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = SettingsStyle.RowPadding, vertical = 8.dp)
            .height(210.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.28f))
            .border(1.dp, SettingsStyle.CardStroke, RoundedCornerShape(16.dp)),
    ) {
        var dragging by remember { mutableIntStateOf(-1) }
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(pm.curve.type) {
                    if (pm.curve.type != CurveType.Bezier) return@pointerInput
                    detectDragGestures(
                        onDragStart = { pos ->
                            val c = curveNow.value
                            val w = size.width - 2 * pad
                            val h = size.height - 2 * pad
                            fun px(x: Float) = pad + x * w
                            fun py(y: Float) = pad + (GRAPH_Y_MAX - y) / (GRAPH_Y_MAX - GRAPH_Y_MIN) * h
                            val d1 = (pos - Offset(px(c.x1), py(c.y1))).getDistance()
                            val d2 = (pos - Offset(px(c.x2), py(c.y2))).getDistance()
                            dragging = if (minOf(d1, d2) < 90f) (if (d1 <= d2) 1 else 2) else -1
                        },
                        onDragEnd = { dragging = -1 },
                        onDragCancel = { dragging = -1 },
                    ) { change, _ ->
                        if (dragging < 0) return@detectDragGestures
                        change.consume()
                        val c = curveNow.value
                        val w = size.width - 2 * pad
                        val h = size.height - 2 * pad
                        val x = ((change.position.x - pad) / w).coerceIn(0f, 1f)
                        val y = (GRAPH_Y_MAX - (change.position.y - pad) / h * (GRAPH_Y_MAX - GRAPH_Y_MIN)).coerceIn(-1f, 2f)
                        val rx = (x * 100f).roundToInt() / 100f
                        val ry = (y * 100f).roundToInt() / 100f
                        onChangeNow.value(if (dragging == 1) c.copy(x1 = rx, y1 = ry) else c.copy(x2 = rx, y2 = ry))
                    }
                },
        ) {
            val c = pm.curve
            val w = size.width - 2 * pad
            val h = size.height - 2 * pad

            // Spring: fit the vertical range to its real overshoot.
            var yMin = GRAPH_Y_MIN
            var yMax = GRAPH_Y_MAX
            if (c.type != CurveType.Bezier) {
                var lo = 0f
                var hi = 1f
                for (i in 0..80) { val v = c.at(i / 80f); if (v < lo) lo = v; if (v > hi) hi = v }
                yMin = lo - 0.15f
                yMax = hi + 0.15f
            }
            fun px(x: Float) = pad + x * w
            fun py(y: Float) = pad + (yMax - y) / (yMax - yMin) * h

            // Rest lines at 0 and 1 (and the left / right edge of the time span).
            val grid = Color.White.copy(alpha = 0.18f)
            drawLine(grid, Offset(px(0f), py(0f)), Offset(px(1f), py(0f)), 1.5f)
            drawLine(grid, Offset(px(0f), py(1f)), Offset(px(1f), py(1f)), 1.5f)
            drawLine(grid, Offset(px(0f), py(yMax)), Offset(px(0f), py(yMin)), 1.5f)
            drawLine(grid, Offset(px(1f), py(yMax)), Offset(px(1f), py(yMin)), 1.5f)

            // The curve itself.
            val path = Path()
            for (i in 0..120) {
                val u = i / 120f
                val x = px(u)
                val y = py(c.at(u))
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, accent, style = Stroke(width = 5f, cap = StrokeCap.Round))

            if (c.type == CurveType.Bezier) {
                val p0 = Offset(px(0f), py(0f))
                val p3 = Offset(px(1f), py(1f))
                val h1 = Offset(px(c.x1), py(c.y1))
                val h2 = Offset(px(c.x2), py(c.y2))
                drawLine(Color.White.copy(alpha = 0.55f), p0, h1, 2.5f)
                drawLine(Color.White.copy(alpha = 0.55f), p3, h2, 2.5f)
                drawCircle(Color.White, if (dragging == 1) 17f else 13f, h1)
                drawCircle(Color.White, if (dragging == 2) 17f else 13f, h2)
                drawCircle(accent, 7f, h1)
                drawCircle(accent, 7f, h2)
            }

            // Playhead from the live preview.
            val ms = clock.value
            if (ms >= 0f) {
                val u = ((ms - pm.delayMs) / pm.effDurMs).coerceIn(0f, 1f)
                val v = if (ms < pm.delayMs) 0f else c.at(u)
                drawLine(Color.White.copy(alpha = 0.35f), Offset(px(u), py(yMax)), Offset(px(u), py(yMin)), 1.5f)
                drawCircle(Color.White, 9f, Offset(px(u), py(v)))
            }
        }
    }
}

// ======================================================================================================
// Live preview
// ======================================================================================================

/** Un-sped length (ms) of the preview timeline of [def]. */
private fun stageRawMs(def: TargetDef): Float = when (def.id) {
    "unlock_home", "unlock_dock", "unlock_dock_icons" -> UnlockMotion.HOME_TOTAL_S * 1000f
    "lift" -> 450f
    else -> MotionCurves.rawTotalMs(def.id).toFloat().coerceAtLeast(60f)
}

@Composable
private fun MotionStage(
    vm: SettingsViewModel,
    def: TargetDef,
    clock: androidx.compose.runtime.MutableFloatState,
    replay: androidx.compose.runtime.MutableIntState,
) {
    if (def.preview == PreviewKind.PhoneApp) {
        PhoneStage(vm, clock, replay, openTarget = def.id == "app_open")
        return
    }
    // u: 0..1 position on the preview timeline. Everything below derives its numbers from it.
    val u = remember(def.id) { mutableFloatStateOf(0f) }
    LaunchedEffect(def.id, MotionCurves.version, replay.intValue) {
        delay(300)
        while (true) {
            val raw = stageRawMs(def)
            val real = (raw / MotionCurves.speed(def.id)).roundToInt().coerceAtLeast(60)
            u.floatValue = 0f
            clock.floatValue = -1f
            delay(260)
            animate(0f, 1f, animationSpec = tween(real, easing = LinearEasing)) { v, _ ->
                u.floatValue = v
                clock.floatValue = when (def.id) {
                    "unlock_dock" -> ((v * UnlockMotion.HOME_TOTAL_S - MotionCurves.value("unlock_dock.delay")) * 1000f * MotionCurves.speed("unlock_dock")).coerceAtLeast(0f)
                    "unlock_dock_icons" -> ((v * UnlockMotion.HOME_TOTAL_S - MotionCurves.value("unlock_dock.delay")) * 1000f).coerceAtLeast(0f)
                    "unlock_home", "lift" -> -1f
                    else -> v * raw
                }
            }
            u.floatValue = 1f
            delay(900)
        }
    }

    Box(
        Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(ContinuousRoundedShape(26.dp))
            .background(SettingsStyle.GlassCard)
            .border(1.dp, SettingsStyle.CardStroke, ContinuousRoundedShape(26.dp)),
        contentAlignment = Alignment.Center,
    ) {
        when (def.preview) {
            PreviewKind.Lock -> LockStage(u)
            PreviewKind.Dock -> DockStage(u)
            PreviewKind.Generic -> if (def.id == "unlock_home") UnlockGridStage(u) else ShapeStage(def, u)
            else -> ShapeStage(def, u)
        }
    }
}

/** Value (can overshoot 0..1) of the first curve of [def] at preview position [u]. */
private fun stageValue(def: TargetDef, u: Float): Float {
    val prop = def.props.firstOrNull { it.hasCurve } ?: return 0f
    return MotionCurves.valueAtMs("${def.id}.${prop.id}", u * stageRawMs(def))
}

@Composable
private fun ShapeStage(def: TargetDef, u: State<Float>) {
    val accent = LocalGlassColors.current.accent
    Canvas(Modifier.fillMaxSize()) {
        val v = if (def.id == "lift") {
            // value-only target: show the pickup growing to the chosen size with the pop spring feel
            val t = u.value
            val s = MotionCurves.value("lift.scale")
            1f + (s - 1f) * (1f - (1f - t) * (1f - t))
        } else stageValue(def, u.value)
        val cx = size.width / 2f
        val cy = size.height / 2f
        val fill = accent
        when (def.preview) {
            PreviewKind.Surface -> {
                // A tile at the bottom left grows into a panel (folder, library, tile zoom, island).
                val tile = Rect(size.width * 0.12f, size.height * 0.62f, size.width * 0.12f + 56.dp.toPx(), size.height * 0.62f + 56.dp.toPx())
                val panel = Rect(size.width * 0.14f, size.height * 0.12f, size.width * 0.86f, size.height * 0.88f)
                val l = lerp(tile.left, panel.left, v)
                val t = lerp(tile.top, panel.top, v)
                val r = lerp(tile.right, panel.right, v)
                val b = lerp(tile.bottom, panel.bottom, v)
                val corner = lerp(16.dp.toPx(), 28.dp.toPx(), v.coerceIn(0f, 1f))
                drawRoundRect(fill, Offset(l, t), Size((r - l).coerceAtLeast(1f), (b - t).coerceAtLeast(1f)), CornerRadius(corner))
            }
            PreviewKind.Press -> {
                val s = if (def.id == "lift") v else lerp(0.74f, 1f, v)
                val side = 84.dp.toPx() * s
                drawRoundRect(fill, Offset(cx - side / 2f, cy - side / 2f), Size(side, side), CornerRadius(side * 0.24f))
            }
            PreviewKind.Slide -> {
                val w = size.width * 0.62f
                val h = size.height * 0.62f
                val y = lerp(size.height, size.height - h - 14.dp.toPx(), v)
                drawRoundRect(fill, Offset(cx - w / 2f, y), Size(w, h), CornerRadius(26.dp.toPx()))
            }
            PreviewKind.Fade -> {
                val a = v.coerceIn(0f, 1f)
                val side = 96.dp.toPx()
                drawRoundRect(fill.copy(alpha = a), Offset(cx - side / 2f, cy - side / 2f), Size(side, side), CornerRadius(side * 0.26f))
            }
            PreviewKind.Toggle -> {
                val w = 118.dp.toPx()
                val h = 70.dp.toPx()
                drawRoundRect(Color.White.copy(alpha = 0.2f), Offset(cx - w / 2f, cy - h / 2f), Size(w, h), CornerRadius(h / 2f))
                val knob = h - 10.dp.toPx()
                val x0 = cx - w / 2f + 5.dp.toPx()
                val x1 = cx + w / 2f - 5.dp.toPx() - knob
                drawRoundRect(fill, Offset(lerp(x0, x1, v), cy - knob / 2f), Size(knob, knob), CornerRadius(knob / 2f))
            }
            else -> {
                val side = 84.dp.toPx() * v.coerceAtLeast(0.05f)
                drawRoundRect(fill, Offset(cx - side / 2f, cy - side / 2f), Size(side, side), CornerRadius(side * 0.24f))
            }
        }
    }
}

@Composable
private fun LockStage(u: State<Float>) {
    Column(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val dur = MotionCurves.prop("unlock_lock.exit").effDurMs.toFloat().coerceAtLeast(1f)
                val raw = stageRawMs(MotionCurves.target("unlock_lock")!!)
                val p = (u.value * raw / dur).coerceIn(0f, 1f)
                val fx = UnlockMotion.lockFx(p)
                scaleX = fx.contentScale
                scaleY = fx.contentScale
                alpha = fx.contentAlpha
            }
            .padding(top = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Senin, 1 Des", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        Text("12.00", color = Color.White, fontSize = 54.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DockStage(u: State<Float>) {
    Canvas(Modifier.fillMaxSize()) {
        val p = u.value
        val barH = 62.dp.toPx()
        val barW = size.width * 0.82f
        val left = (size.width - barW) / 2f
        val baseTop = size.height - barH - 14.dp.toPx()
        val offset = UnlockMotion.dockOffsetPx(p, size.height * 2.2f)
        val glass = UnlockMotion.dockGlassAlpha(p)
        drawRoundRect(Color.White.copy(alpha = 0.16f * glass), Offset(left, baseTop + offset), Size(barW, barH), CornerRadius(26.dp.toPx()))
        val icon = 42.dp.toPx()
        for (i in 0 until 4) {
            val fx = UnlockMotion.dockIconFx(p, i, density)
            val cx = left + barW * (i + 0.5f) / 4f
            val cy = baseTop + offset + barH / 2f + fx.translationY
            val s = icon * fx.scale
            drawRoundRect(Color.White.copy(alpha = 0.85f * fx.alpha), Offset(cx - s / 2f, cy - s / 2f), Size(s, s), CornerRadius(s * 0.24f))
        }
    }
}

@Composable
private fun UnlockGridStage(u: State<Float>) {
    Canvas(Modifier.fillMaxSize()) {
        val fx = UnlockMotion.homeFx(u.value)
        val cols = 4
        val rows = 3
        val cell = size.height / (rows + 0.8f)
        val gx = cell * 1.05f
        val ox = size.width / 2f
        val oy = size.height / 2f
        for (r in 0 until rows) for (c in 0 until cols) {
            val x = ox + (c - (cols - 1) / 2f) * gx
            val y = oy + (r - (rows - 1) / 2f) * cell
            val s = fx.contentScale
            val side = cell * 0.62f
            val cx = ox + (x - ox) * s
            val cy = oy + (y - oy) * s
            drawRoundRect(Color.White.copy(alpha = 0.85f), Offset(cx - side * s / 2f, cy - side * s / 2f), Size(side * s, side * s), CornerRadius(side * s * 0.24f))
        }
    }
}

/**
 * The real Home of the user inside a phone frame; the Elastic card runs open -> hold -> close with the CURRENT curves
 * of both targets, so what is shown here is what an app launch does.
 */
@Composable
private fun PhoneStage(
    vm: SettingsViewModel,
    clock: androidx.compose.runtime.MutableFloatState,
    replay: androidx.compose.runtime.MutableIntState,
    openTarget: Boolean,
) {
    val settings by vm.settings.state.collectAsStateWithLifecycle()
    val apps by vm.repository.apps.collectAsStateWithLifecycle()
    val wallpaper by vm.wallpaper.collectAsStateWithLifecycle()
    val previewState = remember(apps, settings) { vm.homePreview(apps, settings) }

    val progress = remember { mutableFloatStateOf(0f) }
    val closing = remember { mutableIntStateOf(0) }

    LaunchedEffect(openTarget, MotionCurves.version, replay.intValue) {
        delay(300)
        while (true) {
            closing.intValue = 0
            progress.floatValue = 0f
            clock.floatValue = -1f
            delay(450)
            val rawOpen = MotionCurves.rawTotalMs("app_open").toFloat()
            animate(0f, 1f, animationSpec = tween(MotionCurves.totalMs("app_open"), easing = LinearEasing)) { v, _ ->
                progress.floatValue = v
                clock.floatValue = if (openTarget) v * rawOpen else -1f
            }
            progress.floatValue = 1f
            clock.floatValue = -1f
            delay(550)
            closing.intValue = 1
            val rawClose = MotionCurves.rawTotalMs("app_close").toFloat()
            animate(1f, 0f, animationSpec = tween(MotionCurves.totalMs("app_close"), easing = LinearEasing)) { v, _ ->
                progress.floatValue = v
                clock.floatValue = if (!openTarget) (1f - v) * rawClose else -1f
            }
            progress.floatValue = 0f
            clock.floatValue = -1f
            delay(700)
        }
    }

    val color = Color(0xFF0A74C9)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .width(196.dp)
                .clip(ContinuousRoundedShape(30.dp))
                .border(1.dp, Color.White.copy(alpha = 0.22f), ContinuousRoundedShape(30.dp)),
        ) {
            val blurScale = 196f / 390f
            HomePreview(
                state = previewState,
                wallpaper = wallpaper,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val isClosing = closing.intValue == 1
                        val s = AppMotion.homeScaleFor(2, isClosing, progress.floatValue)
                        scaleX = s
                        scaleY = s
                        val blur = AppMotion.homeBlurFor(2, isClosing, progress.floatValue) * 12f * blurScale * density
                        renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
                    },
                prefs = settings,
            )
            Canvas(Modifier.matchParentSize()) {
                val iconW = size.width * 0.17f
                val dockIndex = previewState.dock.indexOfFirst { it is AppEntry }.coerceAtLeast(0)
                val dockSlots = settings.dockSlots.coerceAtLeast(1)
                val cx = size.width * ((dockIndex + 0.5f) / dockSlots).coerceIn(0.05f, 0.95f)
                val cy = size.height * 0.91f
                val bounds = Rect(cx - iconW / 2f, cy - iconW / 2f, cx + iconW / 2f, cy + iconW / 2f)
                if (closing.intValue == 1) {
                    drawAppClose(3, bounds, null, color, progress.floatValue, Offset.Zero, 0f, null, Rect.Zero)
                } else {
                    drawAppOpen(2, bounds, null, color, progress.floatValue)
                }
            }
        }
    }
}
