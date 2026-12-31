package com.hoisly.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.hoisly.launcher.OpenFolder
import com.hoisly.launcher.data.FolderEntry
import com.hoisly.launcher.settings.LocalSettingsState
import com.hoisly.launcher.ui.glass.FolderGlass
import com.hoisly.launcher.ui.glass.glass
import com.hoisly.launcher.ui.shape.ContinuousRoundedShape
import com.hoisly.launcher.ui.theme.LocalAccent
import com.hoisly.launcher.ui.theme.Motion
import com.hoisly.launcher.ui.theme.Tokens

/** An interruptible expansion from the folder tile into a glass panel, nine apps per page. */
@Composable
fun FolderOverlay(
    open: OpenFolder?,
    folder: FolderEntry?,
    editMode: Boolean,
    startResizeMode: Boolean = false,
    drag: DragController,
    iconCallbacks: HomeIconCallbacks,
    onClose: () -> Unit,
    onRename: (id: String, name: String) -> Unit,
    /** The panel was resized with the corner handle: new width and height in dp. */
    onResize: (width: Float, height: Float) -> Unit = { _, _ -> },
) {
    val appearance = LocalSettingsState.current.folders
    val panelShape = remember(appearance.radius) { ContinuousRoundedShape(appearance.radius.dp) }
    // Sudut bundar biasa untuk memotong layer: jauh lebih murah daripada memotong dengan path.
    val clipShape = remember(panelShape) { panelShape.toCornerBased() }
    var last by remember { mutableStateOf<Pair<OpenFolder, FolderEntry>?>(null) }
    val current = if (open != null && folder != null) open to folder else null
    SideEffect { if (current != null) last = current }
    val anim = remember { androidx.compose.animation.core.Animatable(0f) }
    val opening = current != null
    LaunchedEffect(opening) {
        // Isi folder digambar dulu (nyaris tak terlihat) supaya frame berat tidak jatuh di tengah animasi.
        if (opening) repeat(2) { androidx.compose.runtime.withFrameNanos { } }
        anim.animateTo(if (opening) 1f else 0f, Motion.folderPanel(opening))
    }
    val progress = anim.asState()
    val hidden by remember { derivedStateOf { progress.value == 0f } }
    LaunchedEffect(open, folder) { if (open != null && folder == null) onClose() }
    val retained = current ?: last
    if (retained == null || (hidden && current == null)) {
        SideEffect {
            last = null
            drag.folderPanel = null
            drag.folderGrid = null
            drag.openFolder = null
        }
        return
    }
    val (shown, entry) = retained
    val isOpen = current != null
    SideEffect {
        drag.openFolder = if (isOpen) entry else null
        if (!isOpen) {
            drag.folderPanel = null
            drag.folderGrid = null
        }
    }

    key(entry.id) {
        var name by remember(entry.name) { mutableStateOf(entry.name) }
        val focusManager = LocalFocusManager.current
        val commitName = {
            if (name.trim().isNotEmpty() && name.trim() != entry.name) onRename(entry.id, name)
        }
        val commitAndClose by rememberUpdatedState {
            focusManager.clearFocus()
            commitName()
            onClose()
        }
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(Color.Black, alpha = appearance.dim * progress.value.coerceIn(0f, 1f))
                }
                .then(if (isOpen) Modifier.pointerInput(Unit) {
                    detectTapGestures { commitAndClose() }
                } else Modifier.clearAndSetSemantics { }),
        ) {
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .imePadding()
                    .padding(Tokens.FolderScreenMargin),
                contentAlignment = Alignment.Center,
            ) {
                // Capture BoxWithConstraints dimensions before entering ColumnScope.
                // maxWidth/maxHeight are BoxWithConstraintsScope members and are not
                // available implicitly inside the nested Column content lambda.
                val availableWidth = maxWidth
                val availableHeight = maxHeight
                var panelBounds by remember { mutableStateOf(Rect.Zero) }
                // Size while the corner handle is dragged; saved once on release, so no setting is written per frame.
                var live by remember { mutableStateOf<Pair<Float, Float>?>(null) }
                var resizeMode by remember(entry.id) { mutableStateOf(startResizeMode) }
                LaunchedEffect(startResizeMode, entry.id) { resizeMode = startResizeMode }
                val panelWidth = (live?.first ?: appearance.width)
                val panelHeight = (live?.second ?: appearance.height)
                SideEffect {
                    if (isOpen && panelBounds.width > 0f && panelBounds.height > 0f) drag.folderPanel = panelBounds
                }
                Column(
                    Modifier.width(min(panelWidth.dp, maxWidth)).heightIn(max = maxHeight),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (appearance.showTitle || editMode) {
                        FolderTitle(
                            name = name,
                            editable = editMode && isOpen,
                            focusOnStart = shown.renaming,
                            onNameChange = { name = it },
                            onDone = { focusManager.clearFocus(); commitName() },
                            scale = appearance.titleScale,
                            modifier = Modifier.graphicsLayer {
                                val p = progress.value.coerceIn(0f, 1f)
                                alpha = folderDetailAlpha(p)
                                translationY = Tokens.FolderTitleGap.toPx() * (1f - p)
                            },
                        )
                        Spacer(Modifier.height(Tokens.FolderTitleGap))
                    }
                    // Measure outside the animated layer: its destination and drag bounds
                    // stay fixed while the inner surface grows out of the source tile.
                    Box(
                        Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .height(panelHeight.dp)
                            .onGloballyPositioned {
                                panelBounds = it.boundsInWindow()
                            },
                    ) {
                        FolderGlass(appearance) {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .graphicsLayer {
                                        // Satu transform untuk seluruh panel: GPU hanya memindah dan
                                        // memperbesar, isinya tidak digambar ulang tiap frame.
                                        val p = progress.value.coerceIn(0f, 1f)
                                        val icon = shown.iconBounds
                                        val start = icon.width / panelBounds.width.coerceAtLeast(1f)
                                        val scale = lerp(start, 1f, p)
                                        scaleX = scale
                                        scaleY = scale
                                        translationX = (icon.center.x - panelBounds.center.x) * (1f - p)
                                        translationY = (icon.center.y - panelBounds.center.y) * (1f - p)
                                        // Tidak pernah 0: alpha 0 membuat GPU melewati pemanasan di awal.
                                        alpha = (p * 4f).coerceIn(0.004f, 1f)
                                        // Tanpa buffer tambahan seukuran panel selama memudar.
                                        compositingStrategy = CompositingStrategy.ModulateAlpha
                                        shape = clipShape
                                        clip = true
                                    }
                                    // Posisi kaca dikunci di tujuan: tidak dihitung ulang saat panel bergerak.
                                    .glass(panelShape, pinnedPosition = panelBounds.takeIf { it.width > 0f }?.topLeft)
                                    .semantics { paneTitle = entry.name }
                                    .pointerInput(Unit) { detectTapGestures { } },
                            ) {
                                FolderContents(entry, isOpen, editMode, panelBounds, progress, drag, iconCallbacks)
                            }
                        }
                        if (isOpen && resizeMode) {
                            val minW = Tokens.FolderPanelMinWidth.value
                            val maxW = minOf(Tokens.FolderPanelMaxWidth.value, availableWidth.value)
                            val minH = Tokens.FolderPanelMinHeight.value
                            val maxH = minOf(Tokens.FolderPanelMaxHeight.value, availableHeight.value - 96f)
                            FolderResizeHandle(
                                progress = progress,
                                radius = appearance.radius.dp,
                                modifier = Modifier.align(Alignment.BottomEnd).offset(x = 24.dp, y = 24.dp),
                                // The panel is centred, so both edges move: the corner follows the finger at twice the delta.
                                onDrag = { dxDp, dyDp ->
                                    val w = ((live?.first ?: panelWidth) + dxDp * 2f).coerceIn(minW, maxOf(minW, maxW))
                                    val h = ((live?.second ?: panelHeight) + dyDp * 2f).coerceIn(minH, maxOf(minH, maxH))
                                    live = w to h
                                },
                                onEnd = { live?.let { (w, h) -> onResize(w, h) }; live = null },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderTitle(
    name: String,
    editable: Boolean,
    focusOnStart: Boolean,
    onNameChange: (String) -> Unit,
    onDone: () -> Unit,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    val style = folderTitleStyle(scale)
    if (!editable) {
        Text(name, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
        return
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(focusOnStart) { if (focusOnStart) focus.requestFocus() }
    BasicTextField(
        value = name,
        onValueChange = onNameChange,
        singleLine = true,
        textStyle = style.copy(fontFamily = com.hoisly.launcher.ui.theme.HoislyFonts.SfUi),
        cursorBrush = SolidColor(LocalAccent.current.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .background(Tokens.GlassTint, ContinuousRoundedShape(Tokens.FolderTitleFieldRadius))
            .padding(vertical = Tokens.FolderTitleFieldPadding),
    )
}

internal fun folderTitleStyle(scale: Float): TextStyle = TextStyle(
    fontFamily = com.hoisly.launcher.ui.theme.HoislyFonts.SfUi,
    color = Tokens.TextPrimary,
    fontSize = Tokens.FolderTitleSize * scale,
    fontWeight = FontWeight.Normal,
    textAlign = TextAlign.Center,
)

/**
 * The thick curved line in the bottom corner of an open folder: drag it with a finger to make the
 * folder bigger or smaller, right on the spot, without opening any settings. Reports dp deltas.
 */
@Composable
private fun FolderResizeHandle(
    progress: androidx.compose.runtime.State<Float>,
    radius: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    onDrag: (dxDp: Float, dyDp: Float) -> Unit,
    onEnd: () -> Unit,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    // The pointer input below lives across recompositions: always call the newest callbacks.
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnEnd by rememberUpdatedState(onEnd)
    var pressed by remember { mutableStateOf(false) }
    val grow = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = Motion.control(),
        label = "folderHandle",
    )
    Box(
        modifier
            .width(56.dp)
            .height(56.dp)
            .graphicsLayer {
                alpha = folderDetailAlpha(progress.value)
                val s = 1f + 0.18f * grow.value
                scaleX = s; scaleY = s
                transformOrigin = TransformOrigin(1f, 1f)
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { pressed = true; haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) },
                    onDragEnd = { pressed = false; currentOnEnd() },
                    onDragCancel = { pressed = false; currentOnEnd() },
                ) { change, drag ->
                    change.consume()
                    currentOnDrag(drag.x / density.density, drag.y / density.density)
                }
            }
            .drawBehind {
                // A quarter of the panel's own corner, drawn as a thick round-capped line hugging it.
                val stroke = 5.dp.toPx()
                val inset = 12.dp.toPx() + stroke / 2
                val r = (radius.toPx() - inset).coerceIn(10.dp.toPx(), size.width - inset)
                val arc = size.width - inset
                drawArc(
                    color = Color.White.copy(alpha = 0.78f + 0.2f * grow.value),
                    startAngle = 0f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(arc - 2 * r, arc - 2 * r),
                    size = androidx.compose.ui.geometry.Size(2 * r, 2 * r),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            },
    )
}
