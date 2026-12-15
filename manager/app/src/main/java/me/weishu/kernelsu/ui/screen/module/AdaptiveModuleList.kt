package me.weishu.kernelsu.ui.screen.module

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.data.model.Module

@Composable
internal fun AdaptiveModuleList(
    modules: List<Module>,
    state: LazyListState,
    modifier: Modifier,
    contentPadding: PaddingValues,
    rowSpacing: Dp,
    overscrollEffect: OverscrollEffect?,
    content: @Composable (Module) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val direction = LocalLayoutDirection.current
        val contentWidth = maxWidth - contentPadding.calculateLeftPadding(direction) - contentPadding.calculateRightPadding(direction)
        val columns = if (contentWidth >= 740.dp) 2 else 1
        val rows = remember(modules, columns) { modules.chunked(columns) }
        LazyColumn(
            state = state,
            modifier = modifier.fillMaxWidth(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(rowSpacing),
            overscrollEffect = overscrollEffect,
        ) {
            items(rows, key = { it.first().id }, contentType = { columns }) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { module ->
                        key(module.id) {
                            Box(Modifier.weight(1f)) { content(module) }
                        }
                    }
                    if (row.size < columns) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
