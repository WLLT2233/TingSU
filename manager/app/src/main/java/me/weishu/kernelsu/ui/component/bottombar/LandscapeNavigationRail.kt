package me.weishu.kernelsu.ui.component.bottombar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.suqi8.coui.kmp.basic.Icon as CouiIcon
import io.github.suqi8.coui.kmp.basic.Text as CouiText
import io.github.suqi8.coui.kmp.theme.COUITheme
import me.weishu.kernelsu.ui.LocalMainPagerState
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.screen.appearance.appBackgroundColor
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel
import me.weishu.kernelsu.ui.screen.appearance.wallpaperBarColor
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun LandscapeNavigationRail(navigationBadge: NavigationBadgeState, insets: WindowInsets) {
    val pager = LocalMainPagerState.current
    val style = LocalUiStyle.current
    val (selectedBg, selectedFg, normalFg) = when (style) {
        UiStyle.Coui -> with(COUITheme.colorScheme) { Triple(containerTheme, labelPrimary, labelSecondary) }
        UiStyle.Miuix -> with(MiuixTheme.colorScheme) { Triple(primaryContainer, onPrimaryContainer, onSurface) }
        UiStyle.Material -> with(MaterialTheme.colorScheme) { Triple(secondaryContainer, onSecondaryContainer, onSurfaceVariant) }
    }
    Box(
        Modifier.fillMaxHeight()
            .background(wallpaperBarColor(appBackgroundColor(), bottom = true))
            .windowInsetsPadding(insets.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(68.dp).selectableGroup().verticalScroll(rememberScrollState()).padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            pager.destinations.forEachIndexed { index, destination ->
                val selected = pager.selectedPage == index
                val shape = RoundedCornerShape(14.dp)
                val fg = if (selected) selectedFg else normalFg
                val badge = badgeFor(destination.ordinal, navigationBadge)
                Column(
                    Modifier.width(60.dp).heightIn(min = 48.dp).clip(shape)
                        .background(if (selected) selectedBg else Color.Transparent)
                        .selectable(selected, role = Role.Tab) { pager.animateToPage(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                        val iconSize = Modifier.size(22.dp)
                        when (style) {
                            UiStyle.Coui -> CouiIcon(destination.icon, null, iconSize, tint = fg)
                            UiStyle.Miuix -> MiuixIcon(destination.icon, null, iconSize, tint = fg)
                            UiStyle.Material -> androidx.compose.material3.Icon(destination.icon, null, iconSize, tint = fg)
                        }
                        if (badge != null) {
                            RailLabel(
                                if (badge.count > 99) "99+" else badge.count.toString(),
                                fg, Modifier.align(Alignment.TopEnd),
                            )
                        }
                    }
                    RailLabel(appearanceLabel(destination.label), fg, Modifier.padding(horizontal = 2.dp))
                }
            }
        }
    }
}

@Composable
private fun RailLabel(text: String, color: Color, modifier: Modifier) {
    val size = 10.sp
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiText(text, modifier, color = color, fontSize = size, maxLines = 1, overflow = TextOverflow.Ellipsis)
        UiStyle.Miuix -> MiuixText(text, modifier, color = color, fontSize = size, maxLines = 1, overflow = TextOverflow.Ellipsis)
        UiStyle.Material -> androidx.compose.material3.Text(text, modifier, color = color, fontSize = size,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
