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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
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
import me.weishu.kernelsu.ui.screen.appearance.LocalWallpaperBackdrop
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.blur

@Composable
internal fun LandscapeNavigation(
    navigationBadge: NavigationBadgeState,
    insets: WindowInsets,
    position: LandscapeNavPosition,
    floating: Boolean,
    pageBackdrop: LayerBackdrop?,
    onToggle: () -> Unit,
) {
    val pager = LocalMainPagerState.current
    val style = LocalUiStyle.current
    val top = position == LandscapeNavPosition.Top
    val (selectedBg, selectedFg, normalFg) = when (style) {
        UiStyle.Coui -> with(COUITheme.colorScheme) { Triple(containerTheme, labelPrimary, labelSecondary) }
        UiStyle.Miuix -> with(MiuixTheme.colorScheme) { Triple(primaryContainer, onPrimaryContainer, onSurface) }
        UiStyle.Material -> with(MaterialTheme.colorScheme) { Triple(secondaryContainer, onSecondaryContainer, onSurfaceVariant) }
    }
    val shape = RoundedCornerShape(if (style == UiStyle.Material) 20.dp else 14.dp)
    val barShape = RoundedCornerShape(26.dp)
    val base = when (style) {
        UiStyle.Coui -> COUITheme.colorScheme.bar
        UiStyle.Material -> MaterialTheme.colorScheme.surfaceContainerHigh
        UiStyle.Miuix -> appBackgroundColor()
    }
    val barColor = wallpaperBarColor(base, bottom = !top)
    val backdrop = (LocalWallpaperBackdrop.current ?: pageBackdrop).takeIf { floating && LocalEnableBlur.current }
    val horizontalSurface = if (floating) {
        Modifier.shadow(4.dp, barShape)
            .clip(barShape)
            .then(if (backdrop == null) Modifier else Modifier.drawBackdrop(
                backdrop = backdrop,
                shape = { barShape },
                effects = { blur(20.dp.toPx(), 20.dp.toPx()) },
                onDrawSurface = { drawRect(base.copy(alpha = 0.78f)) },
            ))
            .then(if (backdrop == null) Modifier.background(base) else Modifier)
            .border(1.dp, normalFg.copy(alpha = 0.15f), barShape)
    } else Modifier.background(barColor)
    val toggle = @Composable {
        val (labelId, icon) = when (position.next()) {
            LandscapeNavPosition.Side -> R.string.landscape_nav_use_side to Icons.AutoMirrored.Rounded.ViewSidebar
            LandscapeNavPosition.Top -> R.string.landscape_nav_use_top to Icons.Rounded.VerticalAlignTop
            LandscapeNavPosition.Bottom -> R.string.landscape_nav_use_bottom to Icons.Rounded.VerticalAlignBottom
        }
        val label = stringResource(labelId)
        Box(
            Modifier.size(48.dp).clip(shape).clickable(role = Role.Button, onClickLabel = label, onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            LandscapeIcon(icon, label, normalFg)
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
    if (position != LandscapeNavPosition.Side) {
        val edge = if (top) WindowInsetsSides.Top else WindowInsetsSides.Bottom
        Box(
            Modifier.fillMaxWidth()
                .then(if (floating) Modifier else Modifier.background(barColor))
                .windowInsetsPadding(insets.only(edge + WindowInsetsSides.Horizontal))
                .padding(horizontal = if (floating) 16.dp else 0.dp, vertical = if (floating) 8.dp else 0.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                Modifier.widthIn(max = 600.dp).fillMaxWidth().then(horizontalSurface)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(Modifier.weight(1f).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    pager.destinations.forEachIndexed { index, destination -> tab(index, destination, Modifier.weight(1f)) }
                }
                toggle()
            }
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
