package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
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
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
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
import me.weishu.kernelsu.ui.screen.appearance.HomeWidgetFrame
import me.weishu.kernelsu.ui.screen.appearance.appBackgroundColor
import me.weishu.kernelsu.ui.screen.appearance.decodeHomeFrames
import me.weishu.kernelsu.ui.screen.appearance.encodeHomeFrames
import me.weishu.kernelsu.ui.screen.appearance.fileWorkspaceInk
import me.weishu.kernelsu.ui.screen.appearance.initialHomeFrames
import me.weishu.kernelsu.ui.screen.appearance.raiseHomeWidget
import me.weishu.kernelsu.ui.util.isLandscapeWindow

private typealias WidgetContent = @Composable (CustomHomeCard, Boolean, Boolean) -> Unit

private val FrameSaver = Saver<List<HomeWidgetFrame>, String>(
    save = { it.encodeHomeFrames() }, restore = ::decodeHomeFrames,
)

@Composable
internal fun CustomDashboardCards(
    prefs: AppearancePreferences,
    canvasHeight: Dp,
    canEdit: Boolean,
    content: WidgetContent,
) {
    val wide = isLandscapeWindow()
    val frames = prefs.homeFrames(wide)
    var editing by rememberSaveable { mutableStateOf(false) }
    if (canEdit) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            AppearanceAction(stringResource(R.string.home_custom_edit), { editing = true })
        }
    }
    WidgetCanvas(frames, Modifier.fillMaxWidth().height(canvasHeight), content = content)
    if (canEdit && editing) {
        key(wide) {
            HomeCanvasEditor(frames, wide, { editing = false }, { draft ->
                prefs.updateHomeFrames(wide, draft)
                editing = false
            }, content)
        }
    }
}

@Composable
private fun HomeCanvasEditor(
    frames: List<HomeWidgetFrame>,
    wide: Boolean,
    onClose: () -> Unit,
    onSave: (List<HomeWidgetFrame>) -> Unit,
    content: WidgetContent,
) {
    var draft by rememberSaveable(stateSaver = FrameSaver) { mutableStateOf(frames) }
    var selected by remember { mutableStateOf<CustomHomeCard?>(null) }
    var showWidgets by rememberSaveable { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        AppBackground {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppearanceIconButton(Icons.Rounded.Close, stringResource(android.R.string.cancel), onClose)
                    AppearanceCopy(stringResource(R.string.home_custom_edit), Modifier.weight(1f), title = true)
                    AppearanceIconButton(Icons.Rounded.RestartAlt, stringResource(R.string.home_custom_reset)) {
                        draft = initialHomeFrames(draft.map { it.card }, wide)
                        selected = null
                    }
                    AppearanceIconButton(Icons.Rounded.Add, stringResource(R.string.home_custom_widgets)) { showWidgets = true }
                    AppearanceAction(stringResource(R.string.home_custom_save), { onSave(draft) })
                }
                AppearanceCopy(stringResource(R.string.home_custom_drag_hint), Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
                WidgetCanvas(
                    draft, Modifier.fillMaxWidth().weight(1f), selected, onSelect = { card ->
                        selected = card
                        // The layer order edited on the canvas is also the order used on Home.
                        draft = draft.raiseHomeWidget(card)
                    },
                    onTransform = { card, dx, dy, resize ->
                        draft = draft.map { frame ->
                            if (frame.card != card) frame else if (resize) frame.resize(dx, dy) else frame.move(dx, dy)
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
                            if (it) {
                                draft = draft + HomeWidgetFrame(card, 0.15f, 0.4f, 0.7f, 0.22f)
                                selected = card
                            } else {
                                draft = draft.filterNot { frame -> frame.card == card }
                                if (selected == card) selected = null
                            }
                        })
                    }
                }
            },
        )
    }
}

@Composable
private fun WidgetCanvas(
    frames: List<HomeWidgetFrame>,
    modifier: Modifier,
    selected: CustomHomeCard? = null,
    onSelect: ((CustomHomeCard?) -> Unit)? = null,
    onTransform: ((CustomHomeCard, Float, Float, Boolean) -> Unit)? = null,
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
                    Box(Modifier.fillMaxSize().fitWidget()) { content(card, width < 290.dp, editing) }
                    if (editing) {
                        Box(Modifier.matchParentSize().semantics {
                            customActions = listOf(
                                CustomAccessibilityAction(name) { select?.invoke(card); true },
                            )
                        }.clickable(onClickLabel = name) { select?.invoke(card) }
                            .pointerInput(card, viewportWidth, viewportHeight) {
                                val w = viewportWidth.toPx().coerceAtLeast(1f)
                                val h = viewportHeight.toPx().coerceAtLeast(1f)
                                detectDragGestures(onDragStart = { select?.invoke(card) }) { change, delta ->
                                    change.consume()
                                    transform?.invoke(card, delta.x / w, delta.y / h, false)
                                }
                            })
                        if (active) {
                            Box(
                                Modifier.align(AbsoluteAlignment.BottomRight).size(44.dp)
                                    .pointerInput(card, viewportWidth, viewportHeight) {
                                        val w = viewportWidth.toPx().coerceAtLeast(1f)
                                        val h = viewportHeight.toPx().coerceAtLeast(1f)
                                        detectDragGestures { change, delta ->
                                            change.consume()
                                            transform?.invoke(card, delta.x / w, delta.y / h, true)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.size(30.dp).background(appBackgroundColor(), CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.OpenInFull, stringResource(R.string.home_custom_resize), Modifier.size(17.dp), tint = fileWorkspaceInk())
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// Give text and the existing widgets their natural measurement, then scale the full
// result into the authored space so smaller widgets do not cut off rows or notices.
private fun Modifier.fitWidget() = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val naturalWidth = width.coerceAtLeast(288.dp.roundToPx())
    val widget = measurable.measure(Constraints.fixedWidth(naturalWidth))
    val scale = minOf(1f, width.toFloat() / naturalWidth, height.toFloat() / widget.height.coerceAtLeast(1))
    layout(width, height) {
        widget.placeWithLayer(0, 0) {
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = scale
            scaleY = scale
        }
    }
}
