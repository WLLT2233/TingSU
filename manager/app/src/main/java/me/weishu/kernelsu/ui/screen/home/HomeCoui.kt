package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.theme.COUITheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.rebootlistpopup.RebootListPopupCoui
import me.weishu.kernelsu.ui.screen.appearance.AppearancePreferences
import me.weishu.kernelsu.ui.screen.appearance.appPageColor
import me.weishu.kernelsu.ui.screen.appearance.appBackgroundColor
import me.weishu.kernelsu.ui.screen.appearance.wallpaperBarColor
import me.weishu.kernelsu.ui.screen.appearance.HomeDisplayItem
import me.weishu.kernelsu.ui.screen.appearance.StatusStickerLayer
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel
import me.weishu.kernelsu.ui.screen.appearance.homeInfoGroupsShown

@Composable
internal fun HomePagerCoui(state: HomeUiState, actions: HomeActions, bottomInnerPadding: Dp) {
    val prefs = AppearancePreferences.get(LocalContext.current)
    Scaffold(
        containerColor = appPageColor(),
        topBar = { SmallTopAppBar(title = appearanceLabel(R.string.app_name),
            color = wallpaperBarColor(appBackgroundColor()), actions = { RebootListPopupCoui() }) },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (prefs.compactHome) 6.dp else 12.dp),
            ) {
                StatusCardCoui(state, actions)
                HomeWarnings(state, actions, prefs)
                InfoCardCoui(state.systemInfo, prefs.homeDisplay)
                Spacer(Modifier.height(bottomInnerPadding))
            }
        }
    }
}

@Composable
internal fun StatusCardCoui(state: HomeUiState, actions: HomeActions? = null) {
    val working = state.ksuVersion != null
    val supported = state.kernelVersion.isGKI()
    val title = when {
        working -> buildString {
            append(appearanceLabel(R.string.home_working))
            if (state.isSafeMode) append(" [${appearanceLabel(R.string.safe_mode)}]")
            if (state.isLateLoadMode) append(" [${stringResource(R.string.jailbreak_mode)}]")
        }
        supported -> appearanceLabel(R.string.home_not_installed)
        else -> appearanceLabel(R.string.home_unsupported)
    }
    val summary = when {
        working -> listOfNotNull(
            stringResource(R.string.home_working_version, "${state.ksuVersion}-${state.kernelUAPIVersion}"),
            state.lkmMode?.let { if (it) "LKM" else "GKI" },
            if (state.showCustomLkmBadge) appearanceLabel(R.string.home_lkm_custom) else null,
        ).joinToString(" · ")
        supported -> appearanceLabel(R.string.home_click_to_install)
        else -> stringResource(R.string.home_unsupported_reason)
    }
    Card(Modifier.fillMaxWidth(), onClick = actions?.onInstallClick?.takeUnless { state.isLateLoadMode }) {
        StatusStickerLayer {
            BasicComponent(
                title = title,
                summary = summary,
                startAction = {
                    Icon(
                        if (working) Icons.Rounded.CheckCircleOutline else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (working) COUITheme.colorScheme.success else COUITheme.colorScheme.labelSecondary,
                    )
                },
                endActions = if (!working && supported && state.isSELinuxPermissive && actions != null) {
                    { TextButton(stringResource(R.string.home_jailbreak), onClick = actions.onJailbreakClick) }
                } else null,
            )
        }
    }
}

@Composable
internal fun InfoCardCoui(info: SystemInfo, display: Set<HomeDisplayItem>) {
    val groups = homeInfoGroupsShown(display)
    if (groups.isEmpty()) return
    val selinux = stringResource(when (info.selinuxStatus) {
        "Enforcing" -> R.string.selinux_status_enforcing
        "Permissive" -> R.string.selinux_status_permissive
        "Disabled" -> R.string.selinux_status_disabled
        else -> R.string.selinux_status_unknown
    })
    val seccomp = stringResource(when (info.seccompStatus) {
        -1 -> R.string.seccomp_status_not_supported
        0 -> R.string.seccomp_status_disabled
        1 -> R.string.seccomp_status_strict
        2 -> R.string.seccomp_status_filter
        else -> R.string.seccomp_status_unknown
    })
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        groups.forEach { fields ->
            Card(Modifier.fillMaxWidth()) {
                fields.forEach { field ->
                    BasicComponent(
                        title = appearanceLabel(field.title),
                        summary = homeDisplayValue(field, info, selinux, seccomp),
                    )
                }
            }
        }
    }
}
