package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.screen.appearance.AppearanceAction
import me.weishu.kernelsu.ui.screen.appearance.AppearanceCopy
import me.weishu.kernelsu.ui.screen.appearance.AppearancePreferences
import me.weishu.kernelsu.ui.screen.appearance.CustomHomeCard
import me.weishu.kernelsu.ui.screen.appearance.appBackgroundColor
import me.weishu.kernelsu.ui.screen.appearance.fileWorkspaceInk
import me.weishu.kernelsu.ui.screen.appearance.moveCard

@Composable
internal fun CustomDashboardCards(
    prefs: AppearancePreferences,
    spacing: Dp,
    canEdit: Boolean,
    content: @Composable (CustomHomeCard, Boolean, Boolean) -> Unit,
) {
    var edit by rememberSaveable { mutableStateOf(false) }
    val editing = canEdit && edit
    var draft by remember { mutableStateOf<List<CustomHomeCard>?>(null) }
    var drag by remember { mutableStateOf<CustomHomeCard?>(null) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    var grabOffset by remember { mutableStateOf(Offset.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val bounds = remember { mutableMapOf<CustomHomeCard, Rect>() }
    var draggedSlot by remember { mutableStateOf<Rect?>(null) }
    val cards = draft ?: prefs.customHomeCards

    fun finish(commit: Boolean) {
        if (commit) draft?.let(prefs::updateCustomHomeCards)
        drag = null
        draft = null
        draggedSlot = null
    }

    if (canEdit) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (editing) AppearanceCopy(stringResource(R.string.home_custom_drag_hint), Modifier.weight(1f))
            else androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            AppearanceAction(stringResource(if (editing) R.string.close else R.string.home_custom_edit), {
                finish(false)
                edit = !edit
            })
        }
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 660.dp && prefs.customHomeColumns) 2 else 1
        val width = if (columns == 1) maxWidth else (maxWidth - spacing - 1.dp) / columns
        val dragModifier = if (!editing) Modifier else Modifier
            .onGloballyPositioned { origin = it.positionInRoot() }
            .pointerInput(prefs, columns) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset ->
                        val root = origin + offset
                        val card = prefs.customHomeCards.firstOrNull { bounds[it]?.contains(root) == true }
                        val rect = card?.let(bounds::get)
                        if (card != null && rect != null) {
                            drag = card
                            draft = prefs.customHomeCards
                            finger = root
                            grabOffset = root - rect.topLeft
                            draggedSlot = rect
                        }
                    },
                    onDrag = { change, _ ->
                        val card = drag ?: return@detectDragGesturesAfterLongPress
                        change.consume()
                        finger = origin + change.position
                        val order = draft ?: return@detectDragGesturesAfterLongPress
                        val target = order.firstOrNull { it != card && bounds[it]?.contains(finger) == true }
                        if (target != null) draft = order.moveCard(card, target)
                    },
                    onDragEnd = { finish(true) },
                    onDragCancel = { finish(false) },
                )
            }
        FlowRow(
            Modifier.fillMaxWidth().then(dragModifier),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing),
            maxItemsInEachRow = columns,
        ) {
            cards.forEachIndexed { index, card ->
                key(card) {
                    val lifted = card == drag
                    val up = stringResource(R.string.home_custom_up)
                    val down = stringResource(R.string.home_custom_down)
                    val ink = fileWorkspaceInk()
                    val modifier = Modifier.width(width).onGloballyPositioned { coordinates ->
                        // positionInRoot on the slot, before the child's drawing translation.
                        val top = coordinates.positionInRoot()
                        val size = coordinates.size
                        val slot = Rect(top.x, top.y, top.x + size.width, top.y + size.height)
                        bounds[card] = slot
                        if (drag == card) draggedSlot = slot
                    }.zIndex(if (lifted) 2f else 0f)
                    androidx.compose.foundation.layout.Box(modifier) {
                        val lift = Modifier.graphicsLayer {
                            if (lifted) {
                                val translation = finger - grabOffset - (draggedSlot?.topLeft ?: Offset.Zero)
                                translationX = translation.x
                                translationY = translation.y
                                alpha = 0.90f
                                shadowElevation = 10.dp.toPx()
                                shape = RoundedCornerShape(16.dp)
                            }
                        }
                        if (editing) {
                            Column(
                                Modifier.fillMaxWidth().then(lift)
                                    .background(if (lifted) appBackgroundColor() else ink.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
                                    .semantics {
                                        customActions = buildList {
                                            if (index > 0) add(CustomAccessibilityAction(up) {
                                                prefs.updateCustomHomeCards(cards.moveCard(card, cards[index - 1]))
                                                true
                                            })
                                            if (index < cards.lastIndex) add(CustomAccessibilityAction(down) {
                                                prefs.updateCustomHomeCards(cards.moveCard(card, cards[index + 1]))
                                                true
                                            })
                                        }
                                    }.padding(6.dp),
                            ) {
                                Row(Modifier.heightIn(min = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.DragIndicator, null, tint = ink)
                                    AppearanceCopy(stringResource(card.label))
                                }
                                content(card, columns > 1, true)
                            }
                        } else {
                            content(card, columns > 1, false)
                        }
                    }
                }
            }
        }
    }
}
