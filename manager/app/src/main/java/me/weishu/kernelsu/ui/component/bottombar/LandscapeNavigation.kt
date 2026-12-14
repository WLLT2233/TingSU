package me.weishu.kernelsu.ui.component.bottombar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.suqi8.coui.kmp.basic.Icon as CouiIcon
import io.github.suqi8.coui.kmp.basic.Text as CouiText
import io.github.suqi8.coui.kmp.theme.COUITheme
import me.weishu.kernelsu.R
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
internal fun LandscapeNavigation(
    navigationBadge: NavigationBadgeState,
    insets: WindowInsets,
    top: Boolean,
    onToggle: () -> Unit,
) {
    val pager = LocalMainPagerState.current
    val style = LocalUiStyle.current
    val (selectedBg, selectedFg, normalFg) = when (style) {
        UiStyle.Coui -> with(COUITheme.colorScheme) { Triple(containerTheme, labelPrimary, labelSecondary) }
        UiStyle.Miuix -> with(MiuixTheme.colorScheme) { Triple(primaryContainer, onPrimaryContainer, onSurface) }
        UiStyle.Material -> with(MaterialTheme.colorScheme) { Triple(secondaryContainer, onSecondaryContainer, onSurfaceVariant) }
    }
    val shape = RoundedCornerShape(14.dp)
    val barColor = wallpaperBarColor(appBackgroundColor(), bottom = !top)
    val toggle = @Composable {
        val label = stringResource(if (top) R.string.landscape_nav_use_side else R.string.landscape_nav_use_top)
        Box(
            Modifier.size(48.dp).clip(shape).clickable(role = Role.Button, onClickLabel = label, onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            LandscapeIcon(if (top) Icons.Rounded.ViewSidebar else Icons.Rounded.VerticalAlignTop, label, normalFg)
        }
    }
    val tab = @Composable { index: Int, destination: BottomBarDestination, modifier: Modifier ->
        val selected = pager.selectedPage == index
        val foreground = if (selected) selectedFg else normalFg
        val badge = badgeFor(destination.ordinal, navigationBadge)
        Column(
            modifier.heightIn(min = 48.dp).clip(shape)
                .background(if (selected) selectedBg else Color.Transparent)
                .selectable(selected, role = Role.Tab) { pager.animateToPage(index) },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) {
                LandscapeIcon(destination.icon, null, foreground)
                if (badge != null) {
                    LandscapeLabel(
                        if (badge.count > 99) "99+" else badge.count.toString(),
                        foreground, Modifier.align(Alignment.TopEnd),
                    )
                }
            }
            LandscapeLabel(appearanceLabel(destination.label), foreground, Modifier.padding(horizontal = 2.dp))
        }
    }
    if (top) {
        Row(
            Modifier.fillMaxWidth().background(barColor)
                .windowInsetsPadding(insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(Modifier.weight(1f).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                pager.destinations.forEachIndexed { index, destination -> tab(index, destination, Modifier.weight(1f)) }
            }
            toggle()
        }
    } else {
        Box(
            Modifier.fillMaxHeight().background(barColor)
                .windowInsetsPadding(insets.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.width(68.dp).verticalScroll(rememberScrollState()).padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                toggle()
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    pager.destinations.forEachIndexed { index, destination -> tab(index, destination, Modifier.width(60.dp)) }
                }
            }
        }
    }
}

@Composable
private fun LandscapeIcon(icon: ImageVector, description: String?, color: Color) {
    val modifier = Modifier.size(22.dp)
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiIcon(icon, description, modifier, tint = color)
        UiStyle.Miuix -> MiuixIcon(icon, description, modifier, tint = color)
        UiStyle.Material -> androidx.compose.material3.Icon(icon, description, modifier, tint = color)
    }
}

@Composable
private fun LandscapeLabel(text: String, color: Color, modifier: Modifier) {
    val size = 10.sp
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiText(text, modifier, color = color, fontSize = size, maxLines = 1, overflow = TextOverflow.Ellipsis)
        UiStyle.Miuix -> MiuixText(text, modifier, color = color, fontSize = size, maxLines = 1, overflow = TextOverflow.Ellipsis)
        UiStyle.Material -> androidx.compose.material3.Text(text, modifier, color = color, fontSize = size,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
