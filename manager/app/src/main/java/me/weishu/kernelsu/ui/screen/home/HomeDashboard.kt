package me.weishu.kernelsu.ui.screen.home

import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.suqi8.coui.kmp.basic.Icon as CouiIcon
import io.github.suqi8.coui.kmp.basic.Text as CouiText
import io.github.suqi8.coui.kmp.theme.COUITheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.screen.appearance.currentAppearance
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.component.WarningLevel
import me.weishu.kernelsu.ui.screen.appearance.AppearanceAction
import me.weishu.kernelsu.ui.screen.appearance.AppearancePreferences
import me.weishu.kernelsu.ui.screen.appearance.HomeDisplayItem
import me.weishu.kernelsu.ui.screen.appearance.HomeLayout
import me.weishu.kernelsu.ui.screen.appearance.CustomHomeCard
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.screen.appearance.HomeTitleImage
import me.weishu.kernelsu.ui.screen.appearance.LocalWallpaperBackdrop
import me.weishu.kernelsu.ui.screen.appearance.StatusStickerLayer
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel
import me.weishu.kernelsu.ui.screen.appearance.hasAppWallpaper
import me.weishu.kernelsu.ui.screen.appearance.homeInfoGroupsShown
import me.weishu.kernelsu.ui.screen.appearance.rememberAppearanceBitmap
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.util.isLandscapeWindow
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

private data class DashboardColors(
    val surface: Color, val text: Color, val secondary: Color, val accent: Color,
    val hero: Color, val heroText: Color, val success: Color, val error: Color,
    val notInstalled: Color, val notInstalledText: Color,
    val unsupported: Color, val unsupportedText: Color,
)

@Composable
private fun dashboardColors(): DashboardColors = when (LocalUiStyle.current) {
    UiStyle.Coui -> with(COUITheme.colorScheme) {
        val miuix = MiuixTheme.colorScheme
        DashboardColors(card, labelPrimary, labelSecondary, primary, secondaryContainer, miuix.onSecondaryContainer,
            success, error, miuix.surfaceContainer, miuix.onSurfaceContainer, miuix.errorContainer, miuix.onErrorContainer)
    }
    UiStyle.Miuix -> with(MiuixTheme.colorScheme) {
        DashboardColors(surfaceContainer, onSurface, onSurfaceVariantSummary, primary,
            secondaryContainer, onSecondaryContainer, Color(0xFF36D167), error,
            surfaceContainer, onSurfaceContainer, errorContainer, onErrorContainer)
    }
    UiStyle.Material -> with(MaterialTheme.colorScheme) {
        DashboardColors(surfaceContainerHigh, onSurface, onSurfaceVariant, primary,
            secondaryContainer, onSecondaryContainer, Color(0xFF36D167), error,
            errorContainer, onErrorContainer, errorContainer, onErrorContainer)
    }
}

@Composable
internal fun HomeDashboard(
    state: HomeUiState,
    actions: HomeActions?,
    modifier: Modifier = Modifier,
    showTitle: Boolean = !isLandscapeWindow(),
    allowCardEditing: Boolean = actions != null,
    canvasHeight: Dp = 560.dp,
) {
    val prefs = currentAppearance()
    val spacing = if (prefs.compactHome) 6.dp else 12.dp
    val updates = homeUpdateNotices(state, actions, prefs.hideNotices)
    val layout = prefs.homeLayout
    val custom = layout == HomeLayout.Custom
    val readings = if (layout.showsDeviceStats || custom) {
        rememberDeviceReadings(preview = actions == null)
    } else null
    val hero: @Composable (Modifier, Boolean) -> Unit = { size, narrow ->
        HomeStatusHero(state, actions, size, updates, layout, narrow)
    }
    val stats: @Composable (Boolean) -> Unit = { stacked -> DashboardStats(state, actions, prefs, spacing, stacked) }
    val info: @Composable (Boolean) -> Unit = { combined ->
        DashboardInformation(state.systemInfo, prefs.homeDisplay, spacing, combineGroups = combined)
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
        if (!custom) DashboardTitle(showTitle, prefs.homeTitleImage)
        when (layout) {
            HomeLayout.Custom -> {
                CustomDashboardCards(prefs, canvasHeight, allowCardEditing) { card, narrow, editing ->
                    when (card) {
                        CustomHomeCard.Status -> HomeStatusHero(
                            state, actions.takeUnless { editing }, updates = updates.map { if (editing) it.copy(onClick = null) else it },
                            layout = layout, narrow = narrow,
                        )
                        CustomHomeCard.Title -> DashboardTitle(showText = true, prefs.homeTitleImage)
                        CustomHomeCard.Counts -> DashboardStats(state, actions.takeUnless { editing }, prefs, spacing)
                        CustomHomeCard.System -> info(true)
                        CustomHomeCard.Readings -> if (readings != null) DeviceReadingsCard(readings, showBars = true)
                        CustomHomeCard.Files -> {
                            if (actions != null && !editing) {
                                val navigator = LocalNavigator.current
                                AppearanceAction(stringResource(R.string.file_workspace_title),
                                    { navigator.push(Route.FileWorkspace()) })
                            } else {
                                AppearanceAction(stringResource(R.string.file_workspace_title), {}, enabled = false)
                            }
                        }
                    }
                }
                HomeWarnings(state, actions)
            }
            HomeLayout.TingSu -> {
                hero(Modifier, false)
                HomeWarnings(state, actions)
                stats(false)
                info(false)
            }
            HomeLayout.Circle -> {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    hero(Modifier.widthIn(max = 460.dp), false)
                }
                stats(false)
                HomeWarnings(state, actions)
                info(true)
            }
            HomeLayout.Grid -> {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth >= 365.dp && hasDashboardCounts(state, prefs)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing), verticalAlignment = Alignment.CenterVertically) {
                            hero(Modifier.weight(1.45f), true)
                            Column(Modifier.weight(1f)) { stats(true) }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                            hero(Modifier, false)
                            stats(false)
                        }
                    }
                }
                HomeWarnings(state, actions)
                info(false)
            }
            HomeLayout.Focus -> {
                hero(Modifier, false)
                HomeWarnings(state, actions)
                info(true)
                if (readings != null) DeviceReadingsCard(readings, showBars = false)
                stats(false)
            }
            HomeLayout.Dashboard -> {
                ResponsiveHomeColumns(spacing, wide = 620.dp,
                    primary = {
                        hero(Modifier, false)
                        HomeWarnings(state, actions)
                        stats(false)
                    }, secondary = { info(false) },
                )
            }
            HomeLayout.Stats -> {
                hero(Modifier, false)
                HomeWarnings(state, actions)
                ResponsiveHomeColumns(spacing, wide = 560.dp,
                    primary = { if (readings != null) DeviceReadingsCard(readings, showBars = true) },
                    secondary = { stats(false); info(true) },
                )
            }
        }
    }
}

@Composable
private fun ResponsiveHomeColumns(spacing: Dp, wide: Dp, primary: @Composable () -> Unit, secondary: @Composable () -> Unit) {
    val gaps = Arrangement.spacedBy(spacing)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= wide) {
            Row(horizontalArrangement = gaps) {
                Column(Modifier.weight(1f), verticalArrangement = gaps) { primary() }
                Column(Modifier.weight(1f), verticalArrangement = gaps) { secondary() }
            }
        } else {
            Column(verticalArrangement = gaps) { primary(); secondary() }
        }
    }
}

@Composable
internal fun DashboardTitle(showText: Boolean, image: HomeTitleImage, label: String = appearanceLabel(R.string.app_name)) {
    val bitmap = if (image.enabled) rememberAppearanceBitmap(image.filename) else null
    val opacity = image.opacity(isInDarkTheme())
    if (bitmap == null || opacity <= 0f) {
        if (showText) DashboardText(label, 32, dashboardColors().text, Modifier.padding(horizontal = 6.dp))
        return
    }
    val shift = with(LocalDensity.current) { image.offset.dp.toPx() }
    Row(Modifier.fillMaxWidth().clipToBounds().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (showText) DashboardText(label, 32, dashboardColors().text, Modifier.weight(1f))
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier.weight(if (showText) 0.7f else 1f).height(if (showText) 58.dp else 38.dp)
                .graphicsLayer { translationX = shift },
            alignment = if (showText) Alignment.CenterEnd else Alignment.Center,
            contentScale = ContentScale.Inside,
            alpha = opacity,
            colorFilter = if (image.dim > 0f) ColorFilter.tint(Color.Black.copy(alpha = image.dim), BlendMode.SrcAtop) else null,
        )
    }
}

internal data class BridgeHomeStatus(
    val running: Boolean,
    val title: String,
    val description: String,
    val identity: String?,
    val onStart: (() -> Unit)?,
)

@Composable
internal fun HomeStatusHero(
    state: HomeUiState,
    actions: HomeActions? = null,
    modifier: Modifier = Modifier,
    updates: List<HomeUpdateNotice> = emptyList(),
    layout: HomeLayout = HomeLayout.TingSu,
    narrow: Boolean = false,
    cardModifier: Modifier = Modifier,
    bridge: BridgeHomeStatus? = null,
) {
    val prefs = currentAppearance()
    val colors = dashboardColors()
    val working = bridge?.running ?: (state.ksuVersion != null)
    val supported = bridge != null || state.kernelVersion.isGKI()
    val notInstalled = !working && supported
    val style = LocalUiStyle.current
    val landscape = isLandscapeWindow()
    val dark = isInDarkTheme()
    val dynamicMiuix = working && style == UiStyle.Miuix && MiuixTheme.isDynamicColor
    val statusColor = when {
        dynamicMiuix -> MiuixTheme.colorScheme.primary
        working -> if (dark) Color(0xFF98DDB0) else Color(0xFF19643B)
        supported -> colors.notInstalledText
        else -> colors.error
    }
    val statusImage = if (working) rememberAppearanceBitmap(prefs.statusBackground) else null
    val hasWallpaper = hasAppWallpaper() || statusImage != null
    val heroInk = when {
        notInstalled -> colors.notInstalledText
        hasWallpaper -> Color.White
        dynamicMiuix -> MiuixTheme.colorScheme.onSecondaryContainerVariant
        working -> if (dark) Color(0xFFE1F3E7) else Color(0xFF183B26)
        else -> colors.unsupportedText
    }
    val statusWash = when {
        dynamicMiuix -> MiuixTheme.colorScheme.secondaryContainerVariant
        working -> if (dark) Color(0xFF1A3825) else Color(0xFFDFFAE4)
        supported -> colors.notInstalled
        else -> colors.unsupported
    }
    val heroWash = when {
        !hasWallpaper || notInstalled -> statusWash
        else -> lerp(Color(0xFF10141B), statusWash, if (dark) 0.42f else 0.24f)
    }
    val circular = layout == HomeLayout.Circle
    val heroHeight = when {
        prefs.compactHome -> 112.dp
        narrow -> 172.dp
        circular -> 224.dp
        layout == HomeLayout.Focus -> 124.dp
        layout == HomeLayout.Stats -> 114.dp
        layout == HomeLayout.Dashboard -> 136.dp
        landscape -> 132.dp
        else -> 184.dp
    }
    val title = bridge?.title ?: when {
        working -> appearanceLabel(R.string.home_working)
        supported -> appearanceLabel(R.string.home_not_installed)
        else -> appearanceLabel(R.string.home_unsupported)
    }
    val description = bridge?.description ?: when {
        working -> stringResource(R.string.home_working_version, "${state.ksuVersion}-${state.kernelUAPIVersion}")
        supported -> appearanceLabel(R.string.home_click_to_install)
        else -> stringResource(R.string.home_unsupported_reason)
    }
    val install = if (bridge != null) bridge.onStart else actions?.onInstallClick?.takeUnless { state.isLateLoadMode }
    val showJailbreakIcon = bridge == null && working && state.isLateLoadMode
    val cardFill = if (notInstalled || !hasWallpaper) {
        Modifier.background(heroWash)
    } else {
        Modifier.background(
            Brush.verticalGradient(listOf(
                heroWash.copy(alpha = if (hasWallpaper) 0.30f else 1f),
                heroWash.copy(alpha = if (hasWallpaper) 0.82f else 0.92f),
            )),
        )
    }
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        DashboardHeroFrame(Modifier.fillMaxWidth().then(cardModifier), cardFill, tilted = working && style != UiStyle.Material, onClick = install,
            clickLabel = if (bridge == null) R.string.install else R.string.tingbridge_start) {
            if (statusImage != null) {
                Image(statusImage, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = prefs.statusBackgroundDim)))
            }
            StatusStickerLayer {
                Box(Modifier.matchParentSize()) {
                    if (!circular) DashboardIcon(
                        if (working) Icons.Rounded.CheckCircleOutline else Icons.Rounded.ErrorOutline,
                        statusColor.copy(alpha = if (hasWallpaper) 0.72f else 0.58f),
                        Modifier.align(Alignment.BottomEnd).offset(14.dp, 15.dp)
                            .size(if (heroHeight < 150.dp) 96.dp else 126.dp),
                    )
                    if (showJailbreakIcon) {
                        DashboardIcon(
                            Icons.Rounded.LockOpen,
                            heroInk,
                            Modifier.align(Alignment.TopEnd).padding(top = 16.dp, end = 18.dp).size(18.dp),
                            contentDescription = stringResource(R.string.jailbreak_mode),
                        )
                    }
                }
                Column(
                    Modifier.fillMaxWidth()
                        .heightIn(min = heroHeight)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalAlignment = if (circular) Alignment.CenterHorizontally else Alignment.Start,
                ) {
                    if (working || updates.isNotEmpty()) {
                        FlowRow(
                            Modifier.fillMaxWidth().padding(end = if (showJailbreakIcon) 26.dp else 0.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            val center = Modifier.align(Alignment.CenterVertically)
                            if (bridge != null) {
                                bridge.identity?.let { DashboardTag(it, heroInk, hasWallpaper, center) }
                            } else if (working) {
                                state.lkmMode?.let { DashboardTag(if (it) "LKM" else "GKI", heroInk, hasWallpaper, center) }
                                if (state.showCustomLkmBadge) DashboardTag(appearanceLabel(R.string.home_lkm_custom), heroInk, hasWallpaper, center)
                                val warningInk = if (hasWallpaper) Color(0xFFFFC4BF) else colors.error
                                if (state.isSafeMode) DashboardTag(appearanceLabel(R.string.safe_mode), warningInk, hasWallpaper, center)
                            }
                            updates.forEach { update ->
                                DashboardUpdateReminder(update, heroInk, hasWallpaper && !notInstalled)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp).weight(1f))
                    if (circular) {
                        Box(Modifier.size(if (prefs.compactHome) 42.dp else 68.dp).background(heroInk.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center) {
                            DashboardIcon(if (working) Icons.Rounded.CheckCircleOutline else Icons.Rounded.ErrorOutline,
                                heroInk, Modifier.size(if (prefs.compactHome) 27.dp else 42.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Column(Modifier.padding(end = if (narrow || circular) 0.dp else 30.dp),
                        horizontalAlignment = if (circular) Alignment.CenterHorizontally else Alignment.Start) {
                        val textAlign = if (circular) TextAlign.Center else TextAlign.Start
                        DashboardText(title, if (narrow || heroHeight < 150.dp) 24 else 30, heroInk, weight = FontWeight.SemiBold, alignment = textAlign)
                        DashboardText(description, 14, heroInk.copy(alpha = 0.9f), alignment = textAlign)
                        if (layout == HomeLayout.Dashboard && bridge == null) {
                            if (HomeDisplayItem.KernelVersion in prefs.homeDisplay) {
                                DashboardText(state.systemInfo.kernelVersion, 12, heroInk)
                            }
                            if (HomeDisplayItem.SELinux in prefs.homeDisplay) {
                                DashboardText(selinuxLabel(state.systemInfo.selinuxStatus), 12, heroInk)
                            }
                        }
                        if (bridge == null && !working && supported && state.isSELinuxPermissive && actions != null) {
                            AppearanceAction(stringResource(R.string.home_jailbreak), actions.onJailbreakClick)
                        }
                    }
                    if (circular) Spacer(Modifier.height(8.dp).weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DashboardHeroFrame(
    modifier: Modifier,
    background: Modifier,
    tilted: Boolean,
    onClick: (() -> Unit)?,
    clickLabel: Int,
    content: @Composable () -> Unit,
) {
    if (tilted) {
        Card(
            modifier = modifier,
            cornerRadius = 22.dp,
            colors = CardDefaults.defaultColors(color = Color.Transparent),
            onClick = onClick,
            showIndication = onClick != null,
            pressFeedbackType = PressFeedbackType.Tilt,
        ) {
            Box(Modifier.fillMaxWidth().then(background)) { content() }
        }
    } else {
        Box(
            modifier.clip(RoundedCornerShape(22.dp)).then(background)
                .then(if (onClick == null) Modifier else Modifier.clickable(
                    onClickLabel = stringResource(clickLabel),
                    role = Role.Button,
                    onClick = onClick,
                )),
        ) { content() }
    }
}

@Composable
private fun DashboardUpdateReminder(update: HomeUpdateNotice, color: Color, overImage: Boolean) {
    val shape = RoundedCornerShape(8.dp)
    val background = if (overImage) Color.Black.copy(alpha = 0.48f) else color.copy(alpha = 0.08f)
    Box(
        Modifier.heightIn(min = 48.dp).clip(shape)
            .then(if (update.onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = update.onClick)),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.background(background, shape).padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DashboardIcon(update.icon, color, Modifier.size(16.dp))
            DashboardText(update.label, 12, color, weight = FontWeight.Medium)
        }
    }
}

@Composable
private fun DashboardStats(
    state: HomeUiState,
    actions: HomeActions?,
    prefs: AppearancePreferences,
    spacing: Dp,
    stacked: Boolean = false,
) {
    val showUsers = state.isManager || state.isRootPreview || state.grantedAppCount != null
    val showModules = HomeDisplayItem.ModuleCount in prefs.homeDisplay &&
        (state.isManager || state.isRootPreview || state.previewModuleCount != null)
    if (!showUsers && !showModules) return
    val items: @Composable (Modifier) -> Unit = { size ->
        if (showUsers) DashboardStat(
            state.grantedAppCount,
            appearanceLabel(R.string.superuser),
            size,
            onClick = actions?.onOpenSuperUsers,
        )
        if (showModules) DashboardStat(
            state.previewModuleCount,
            if (state.isRootPreview && state.previewModuleCount == null) stringResource(R.string.home_preview_module_count_unknown)
            else appearanceLabel(R.string.home_preview_module_count),
            size,
            onClick = actions?.onOpenModules,
            actionLabel = if (state.isRootPreview && actions?.onOpenModules != null) stringResource(R.string.home_open_modules) else null,
        )
    }
    if (stacked) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
            items(Modifier.fillMaxWidth())
        }
    } else {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(spacing)) {
            items(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

private fun hasDashboardCounts(state: HomeUiState, prefs: AppearancePreferences): Boolean =
    state.isManager || state.isRootPreview || state.grantedAppCount != null ||
        HomeDisplayItem.ModuleCount in prefs.homeDisplay && state.previewModuleCount != null

@Composable
private fun DashboardStat(count: Int?, label: String, modifier: Modifier, onClick: (() -> Unit)?, actionLabel: String? = null) {
    val colors = dashboardColors()
    Column(
        modifier.heightIn(min = 86.dp).dashboardSurface(colors.surface, onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        DashboardText(count?.toString() ?: "\u2014", 27, colors.text, weight = FontWeight.Medium)
        DashboardText(label, 13, colors.secondary)
        if (actionLabel != null) DashboardText(actionLabel, 12, colors.accent)
    }
}

@Composable
private fun selinuxLabel(status: String) = stringResource(when (status) {
        "Enforcing" -> R.string.selinux_status_enforcing
        "Permissive" -> R.string.selinux_status_permissive
        "Disabled" -> R.string.selinux_status_disabled
        else -> R.string.selinux_status_unknown
})

@Composable
internal fun DashboardInformation(info: SystemInfo, display: Set<HomeDisplayItem>, spacing: Dp, combineGroups: Boolean = false) {
    val colors = dashboardColors()
    val selinux = selinuxLabel(info.selinuxStatus)
    val seccomp = stringResource(when (info.seccompStatus) {
        -1 -> R.string.seccomp_status_not_supported
        0 -> R.string.seccomp_status_disabled
        1 -> R.string.seccomp_status_strict
        2 -> R.string.seccomp_status_filter
        else -> R.string.seccomp_status_unknown
    })
    val groups = homeInfoGroupsShown(display).let {
        if (combineGroups && it.isNotEmpty()) listOf(it.flatten()) else it
    }
    if (groups.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
        groups.forEach { fields ->
            Column(Modifier.fillMaxWidth().dashboardSurface(colors.surface).padding(horizontal = 15.dp)) {
                fields.forEachIndexed { index, field ->
                    if (index > 0) {
                        Spacer(Modifier.fillMaxWidth().height(Dp.Hairline).background(colors.secondary.copy(alpha = 0.3f)))
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DashboardText(appearanceLabel(field.title), 14, colors.text, Modifier.weight(0.37f), FontWeight.Medium)
                        DashboardText(homeDisplayValue(field, info, selinux, seccomp), 13, colors.secondary,
                            Modifier.weight(0.63f), alignment = TextAlign.End)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceReadingsCard(readings: HomeDeviceReadings, showBars: Boolean) {
    val context = LocalContext.current
    val colors = dashboardColors()
    val unknown = "\u2014"
    val locale = LocalConfiguration.current.locales[0] ?: java.util.Locale.getDefault()
    val battery = readings.batteryFraction?.let {
        java.text.NumberFormat.getPercentInstance(locale).format(it)
    } ?: unknown
    val temperature = readings.batteryTemperature?.let { stringResource(R.string.home_metric_temperature_value, it) } ?: unknown
    val ram = readings.ram?.let {
        stringResource(R.string.home_metric_usage_value, Formatter.formatShortFileSize(context, it.used),
            Formatter.formatShortFileSize(context, it.total))
    } ?: unknown
    val storage = readings.storage?.let {
        stringResource(R.string.home_metric_usage_value, Formatter.formatShortFileSize(context, it.used),
            Formatter.formatShortFileSize(context, it.total))
    } ?: unknown
    Column(
        Modifier.fillMaxWidth().dashboardSurface(colors.surface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DashboardText(stringResource(R.string.home_device_stats), 17, colors.text, weight = FontWeight.SemiBold)
        DeviceReadingRow(stringResource(R.string.home_metric_battery), battery, readings.batteryFraction.takeIf { showBars })
        DeviceReadingRow(stringResource(R.string.home_metric_battery_temperature), temperature)
        DeviceReadingRow(stringResource(R.string.home_metric_memory), ram, readings.ram?.fraction.takeIf { showBars })
        DeviceReadingRow(stringResource(R.string.home_metric_storage), storage, readings.storage?.fraction.takeIf { showBars })
    }
}

@Composable
private fun DeviceReadingRow(label: String, value: String, progress: Float? = null) {
    val colors = dashboardColors()
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            DashboardText(label, 13, colors.secondary, Modifier.weight(0.55f))
            DashboardText(value, 13, colors.text, Modifier.weight(0.45f), alignment = TextAlign.End)
        }
        if (progress != null) {
            Box(
                Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(colors.accent.copy(alpha = 0.2f)),
            ) {
                Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(CircleShape).background(colors.accent))
            }
        }
    }
}

@Composable
internal fun DashboardNotice(
    message: String,
    level: WarningLevel = WarningLevel.Error,
    icon: ImageVector = if (level == WarningLevel.Notice) Icons.Rounded.Info else Icons.Rounded.ErrorOutline,
    onClick: (() -> Unit)? = null,
) {
    val colors = dashboardColors()
    val tint = if (level == WarningLevel.Notice) colors.accent else colors.error
    Row(
        Modifier.fillMaxWidth().dashboardSurface(colors.surface, onClick).padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(30.dp).background(tint.copy(alpha = 0.14f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) { DashboardIcon(icon, tint, Modifier.size(17.dp)) }
        DashboardText(message, 13, colors.text, Modifier.weight(1f))
        if (onClick != null) DashboardIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tint, Modifier.size(16.dp))
    }
}

@Composable
private fun Modifier.dashboardSurface(color: Color, click: (() -> Unit)? = null): Modifier {
    val shape = RoundedCornerShape(18.dp)
    val backdrop = LocalWallpaperBackdrop.current.takeIf { LocalEnableBlur.current }
    val fill = if (backdrop == null) {
        Modifier.background(color.copy(alpha = if (hasAppWallpaper()) 0.85f else 1f))
    } else {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = { blur(14.dp.toPx(), 14.dp.toPx()) },
            onDrawSurface = { drawRect(color.copy(alpha = 0.72f)) },
        )
    }
    return clip(shape).then(fill)
        .then(if (click == null) Modifier else Modifier.clickable(role = Role.Button, onClick = click))
}

@Composable
private fun DashboardTag(label: String, color: Color, overImage: Boolean, modifier: Modifier = Modifier) {
    val background = if (overImage) Color.Black.copy(alpha = 0.58f) else color.copy(alpha = 0.13f)
    DashboardText(label, 12, color,
        modifier.background(background, RoundedCornerShape(7.dp)).padding(horizontal = 7.dp, vertical = 3.dp),
        weight = FontWeight.SemiBold)
}

@Composable
private fun DashboardText(
    text: String, size: Int, color: Color, modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal, alignment: TextAlign = TextAlign.Start,
) {
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiText(text, modifier, color = color, fontSize = size.sp, fontWeight = weight, textAlign = alignment)
        UiStyle.Miuix -> MiuixText(text, modifier, color = color, fontSize = size.sp, fontWeight = weight, textAlign = alignment)
        UiStyle.Material -> androidx.compose.material3.Text(text, modifier, color = color, fontSize = size.sp,
            fontWeight = weight, textAlign = alignment)
    }
}

@Composable
private fun DashboardIcon(icon: ImageVector, color: Color, modifier: Modifier, contentDescription: String? = null) {
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiIcon(icon, contentDescription, modifier, tint = color)
        UiStyle.Miuix -> MiuixIcon(icon, contentDescription, modifier, tint = color)
        UiStyle.Material -> androidx.compose.material3.Icon(icon, contentDescription, modifier, tint = color)
    }
}
