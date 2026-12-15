package me.weishu.kernelsu.ui.util

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

internal fun isLandscapeWindow(width: Int, height: Int): Boolean = height > 0 && width > height

@Composable
internal fun isLandscapeWindow(): Boolean {
    val size = LocalWindowInfo.current.containerSize
    return isLandscapeWindow(size.width, size.height)
}

internal fun Modifier.readableListWidth(): Modifier =
    fillMaxWidth().wrapContentWidth().widthIn(max = 760.dp).fillMaxWidth()

@Composable
fun shouldShowSplitPane(): Boolean {
    val density = Density(LocalResources.current.displayMetrics.density)
    val direction = LocalLayoutDirection.current
    val safeInsets = WindowInsets.systemBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout)
    val availableWidth = LocalWindowInfo.current.containerSize.width -
        safeInsets.getLeft(density, direction) - safeInsets.getRight(density, direction)
    return availableWidth >= 840f * density.density
}
