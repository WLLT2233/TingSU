package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.screen.appearance.AppBackground
import me.weishu.kernelsu.ui.screen.appearance.AppearanceAction
import me.weishu.kernelsu.ui.screen.appearance.AppearanceCopy
import me.weishu.kernelsu.ui.screen.appearance.AppearanceDialog
import me.weishu.kernelsu.ui.screen.appearance.AppearanceIconButton
import me.weishu.kernelsu.ui.screen.appearance.AppearancePreferences
import me.weishu.kernelsu.ui.screen.appearance.AppearanceToggle
import me.weishu.kernelsu.ui.screen.appearance.CustomHomeCard
import me.weishu.kernelsu.ui.screen.appearance.HomeCanvasDefaults
import me.weishu.kernelsu.ui.screen.appearance.HomeWidgetFrame
import me.weishu.kernelsu.ui.screen.appearance.decodeHomeFrames
import me.weishu.kernelsu.ui.screen.appearance.defaultWidgetHeight
import me.weishu.kernelsu.ui.screen.appearance.encodeHomeFrames
import me.weishu.kernelsu.ui.screen.appearance.fileWorkspaceInk
import me.weishu.kernelsu.ui.screen.appearance.homeCanvasDefaults
import me.weishu.kernelsu.ui.screen.appearance.raiseHomeWidget
import me.weishu.kernelsu.ui.util.isLandscapeWindow

private typealias WidgetContent = @Composable (CustomHomeCard, Boolean) -> Unit

private enum class ResizeCorner(val left: Boolean, val top: Boolean) {
    TopLeft(true, true), TopRight(false, true), BottomLeft(true, false), BottomRight(false, false),
}

private val FrameSaver = Saver<List<HomeWidgetFrame>, String>(
    save = { it.encodeHomeFrames() }, restore = { if (it.isEmpty()) emptyList() else decodeHomeFrames(it) },
)

@Composable
internal fun CustomDashboardCards(
    state: HomeUiState,
    prefs: AppearancePreferences,
    actions: HomeActions?,
    updates: List<HomeUpdateNotice>,
) {
    val wide = isLandscapeWindow()
    val saved = prefs.savedHomeFrames(wide)
    val cards = prefs.defaultHomeCards
    val readings = if (CustomHomeCard.Readings in cards || saved?.any { it.card == CustomHomeCard.Readings } == true) {
        rememberDeviceReadings(preview = actions == null)
    } else null
    MeasuredHomeCanvas(cards, wide, homeCanvasViewport(wide), probe = { card, narrow ->
        CustomHomeWidget(card, narrow, state, prefs, null, updates.map { it.copy(onClick = null) }, readings)
    }) { defaults, _ ->
        WidgetCanvas(saved ?: defaults.frames, Modifier.fillMaxWidth().height(defaults.height.dp)) { card, narrow ->
            CustomHomeWidget(card, narrow, state, prefs, actions, updates, readings)
        }
    }
}

@Composable
internal fun EditCustomHomeLayout(
    state: HomeUiState,
    prefs: AppearancePreferences,
    onClose: () -> Unit,
) {
    val wide = isLandscapeWindow()
    val viewport = homeCanvasViewport(wide)
    val updates = homeUpdateNotices(state, null, prefs.hideNotices)
    val readings = rememberDeviceReadings(preview = true)
    key(wide) {
        HomeCanvasEditor(prefs.savedHomeFrames(wide), viewport, prefs.defaultHomeCards, wide, onClose,
            onSave = { draft -> prefs.updateHomeFrames(wide, draft); onClose() },
        ) { card, narrow -> CustomHomeWidget(card, narrow, state, prefs, null, updates, readings) }
    }
}

@Composable
private fun homeCanvasViewport(wide: Boolean): Dp {
    val window = LocalWindowInfo.current.containerSize
    val viewport = with(LocalDensity.current) { window.height.toDp().value }
    return (viewport - if (wide) 110f else 140f).coerceAtLeast(220f).dp
}

@Composable
private fun MeasuredHomeCanvas(
    cards: List<CustomHomeCard>, wide: Boolean, viewport: Dp,
    modifier: Modifier = Modifier, measureAll: Boolean = false, horizontalInset: Dp = 0.dp,
    probe: WidgetContent,
    content: @Composable (HomeCanvasDefaults, (CustomHomeCard) -> Float) -> Unit,
) {
    SubcomposeLayout(modifier.fillMaxWidth()) { constraints ->
        val availableWidth = constraints.maxWidth - 2 * horizontalInset.roundToPx()
        val width = (availableWidth * if (wide && cards.size > 1) 0.49f else 1f).toInt().coerceAtLeast(1)
        val heights = (if (measureAll) CustomHomeCard.entries else cards).associateWith { card ->
            val naturalWidth = width.coerceAtLeast(card.minReadableWidth.roundToPx())
            val widget = subcompose(card) { Box { probe(card, width < 290.dp.roundToPx()) } }
                .single().measure(Constraints.fixedWidth(naturalWidth))
            (widget.height.toDp().value * width / naturalWidth).coerceAtLeast(1f)
        }
        val heightOf: (CustomHomeCard) -> Float = { heights[it] ?: defaultWidgetHeight(it) }
        val defaults = homeCanvasDefaults(cards, wide, viewport.value, heightOf)
        val canvas = subcompose("canvas") { Box { content(defaults, heightOf) } }.single().measure(constraints)
        layout(canvas.width, canvas.height) { canvas.place(0, 0) }
    }
}

@Composable
private fun HomeCanvasEditor(
    frames: List<HomeWidgetFrame>?,
    viewport: Dp,
    cards: List<CustomHomeCard>,
    wide: Boolean,
    onClose: () -> Unit,
    onSave: (List<HomeWidgetFrame>) -> Unit,
    content: WidgetContent,
) {
    var savedDraft by rememberSaveable(stateSaver = FrameSaver) { mutableStateOf(frames ?: emptyList()) }
    var selected by remember { mutableStateOf<CustomHomeCard?>(null) }
    var showWidgets by rememberSaveable { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        AppBackground {
            MeasuredHomeCanvas(cards, wide, viewport, Modifier.fillMaxSize().safeDrawingPadding(),
                measureAll = true, horizontalInset = 12.dp, probe = content,
            ) { defaults, heightOf ->
                val canvasHeight = defaults.height.dp
                val draft = savedDraft.ifEmpty { defaults.frames }
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppearanceIconButton(Icons.Rounded.Close, stringResource(android.R.string.cancel), onClose)
                        AppearanceCopy(stringResource(R.string.home_custom_edit), Modifier.weight(1f), title = true)
                        AppearanceIconButton(Icons.Rounded.RestartAlt, stringResource(R.string.home_custom_reset)) {
                            val keep = cards.filter { target -> draft.any { it.card == target } } +
                                draft.map { it.card }.filterNot(cards::contains)
                            savedDraft = if (keep == cards) emptyList() else homeCanvasDefaults(keep, wide, canvasHeight.value, heightOf).frames
                            selected = null
                        }
                        AppearanceIconButton(Icons.Rounded.Add, stringResource(R.string.home_custom_widgets)) { showWidgets = true }
                        AppearanceAction(stringResource(R.string.home_custom_save), { onSave(draft) })
                    }
                    AppearanceCopy(stringResource(R.string.home_custom_drag_hint), Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
                    // The gutters remain scrollable even when a widget spans the canvas width.
                    Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                        WidgetCanvas(
                            draft, Modifier.fillMaxWidth().height(canvasHeight), selected, onSelect = { card ->
                                selected = card
                                savedDraft = savedDraft.ifEmpty { defaults.frames }.raiseHomeWidget(card)
                            },
                            onTransform = { card, dx, dy, corner ->
                                savedDraft = savedDraft.ifEmpty { defaults.frames }.map { frame ->
                                    if (frame.card != card) frame
                                    else if (corner == null) frame.move(dx, dy)
                                    else frame.resize(dx, dy, corner.left, corner.top)
                                }
                            }, content = content,
                        )
                    }
                }
                if (showWidgets) AppearanceDialog(
                    title = stringResource(R.string.home_custom_widgets), onDismiss = { showWidgets = false },
                    confirmLabel = stringResource(R.string.close), onConfirm = { showWidgets = false },
                    content = {
                        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            CustomHomeCard.entries.forEach { card ->
                                if (card == CustomHomeCard.Status) return@forEach
                                AppearanceToggle(stringResource(card.label), draft.any { it.card == card }, {
                                    val current = savedDraft.ifEmpty { defaults.frames }
                                    if (it) {
                                        val height = (heightOf(card) / canvasHeight.value).coerceIn(0.04f, 0.8f)
                                        val width = if (wide) 0.49f else 0.94f
                                        savedDraft = current + HomeWidgetFrame(card, (1f - width) / 2f, (1f - height) / 2f, width, height)
                                        selected = card
                                    } else {
                                        savedDraft = current.filterNot { frame -> frame.card == card }
                                        if (selected == card) selected = null
                                    }
                                })
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun WidgetCanvas(
    frames: List<HomeWidgetFrame>,
    modifier: Modifier,
    selected: CustomHomeCard? = null,
    onSelect: ((CustomHomeCard?) -> Unit)? = null,
    onTransform: ((CustomHomeCard, Float, Float, ResizeCorner?) -> Unit)? = null,
    content: WidgetContent,
) {
    val editing = onTransform != null
    val transform by rememberUpdatedState(onTransform)
    val select by rememberUpdatedState(onSelect)
    BoxWithConstraints(modifier.clipToBounds()) {
        val viewportWidth = maxWidth
        val viewportHeight = maxHeight
        if (editing) Box(Modifier.matchParentSize().pointerInput(Unit) {
            detectTapGestures { select?.invoke(null) }
        })
        frames.forEach { frame ->
            val card = frame.card
            key(card) {
                val active = selected == card
                val width = viewportWidth * frame.width
                val height = viewportHeight * frame.height
                val name = stringResource(card.label)
                Box(
                    Modifier.absoluteOffset(viewportWidth * frame.x, viewportHeight * frame.y)
                        .size(width, height).zIndex(if (active) 1f else 0f),
                ) {
                    Box(Modifier.fillMaxSize().fitWidget(card)) { content(card, width < 290.dp) }
                    if (editing) {
                        Box(Modifier.matchParentSize().semantics {
                            customActions = listOf(
                                CustomAccessibilityAction(name) { select?.invoke(card); true },
                            )
                        }.clickable(interactionSource = null, indication = null, onClickLabel = name) { select?.invoke(card) }
                            .pointerInput(card, viewportWidth, viewportHeight) {
                                val w = viewportWidth.toPx().coerceAtLeast(1f)
                                val h = viewportHeight.toPx().coerceAtLeast(1f)
                                var corner: ResizeCorner? = null
                                detectDragGestures(orientationLock = null, onDragStart = { down, _, _ ->
                                    val start = down.position
                                    val cornerWidth = minOf(30.dp.toPx(), size.width / 3f)
                                    val cornerHeight = minOf(30.dp.toPx(), size.height / 3f)
                                    corner = ResizeCorner.entries.firstOrNull {
                                        (if (it.left) start.x <= cornerWidth else start.x >= size.width - cornerWidth) &&
                                            (if (it.top) start.y <= cornerHeight else start.y >= size.height - cornerHeight)
                                    }
                                    select?.invoke(card)
                                }) { change, delta ->
                                    change.consume()
                                    transform?.invoke(card, delta.x / w, delta.y / h, corner)
                                }
                            })
                        if (active) ResizeCorners(Modifier.matchParentSize())
                    }
                }
            }
        }
    }
}

// Give text and the existing widgets their natural measurement, then scale the full
// result into the authored space so smaller widgets do not cut off rows or notices.
@Composable
private fun ResizeCorners(modifier: Modifier) {
    val color = fileWorkspaceInk()
    Canvas(modifier) {
        val inset = 2.dp.toPx()
        val length = minOf(12.dp.toPx(), size.minDimension / 4f)
        ResizeCorner.entries.forEach { corner ->
            val start = Offset(if (corner.left) inset else size.width - inset, if (corner.top) inset else size.height - inset)
            drawLine(color, start, start.copy(x = start.x + if (corner.left) length else -length), 2.dp.toPx(), StrokeCap.Round)
            drawLine(color, start, start.copy(y = start.y + if (corner.top) length else -length), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

private fun Modifier.fitWidget(card: CustomHomeCard) = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val naturalWidth = width.coerceAtLeast(card.minReadableWidth.roundToPx())
    val widget = measurable.measure(Constraints.fixedWidth(naturalWidth))
    val scale = minOf(1f, width.toFloat() / naturalWidth, height.toFloat() / widget.height.coerceAtLeast(1))
    layout(width, height) {
        widget.placeWithLayer(((width - naturalWidth * scale) / 2f).toInt(), ((height - widget.height * scale) / 2f).toInt()) {
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = scale
            scaleY = scale
        }
    }
}

private val CustomHomeCard.minReadableWidth: Dp get() = when (this) {
    CustomHomeCard.Title, CustomHomeCard.Files -> 132.dp
    CustomHomeCard.Counts -> 154.dp
    CustomHomeCard.Status, CustomHomeCard.Readings -> 220.dp
    CustomHomeCard.System -> 252.dp
}
