package me.weishu.kernelsu.ui.screen.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.WarningLevel
import me.weishu.kernelsu.ui.component.dialog.rememberConfirmDialog
import me.weishu.kernelsu.ui.screen.appearance.AppearancePreferences

@Composable
private fun UpdateCard(
    state: HomeUiState,
    actions: HomeActions?,
) {
    val newVersion = state.latestVersionInfo
    val title = stringResource(id = R.string.module_changelog)
    val updateText = stringResource(id = R.string.view_upstream_release)
    val updateDialog = rememberConfirmDialog(onConfirm = { actions?.onOpenUrl(newVersion.downloadUrl) })

    AnimatedVisibility(
        visible = state.hasUpdate,
        enter = fadeIn() + expandVertically(),
        exit = shrinkVertically() + fadeOut()
    ) {
        val openRelease: (() -> Unit)? = actions?.let { homeActions ->
            {
                if (newVersion.changelog.isEmpty()) {
                    homeActions.onOpenUrl(newVersion.downloadUrl)
                } else {
                    updateDialog.showConfirm(
                        title = title,
                        content = newVersion.changelog,
                        markdown = true,
                        confirm = updateText,
                    )
                }
            }
        }
        DashboardNotice(
            message = stringResource(id = R.string.upstream_version_available, newVersion.versionCode),
            level = WarningLevel.Notice,
            icon = Icons.Filled.SystemUpdate,
            onClick = openRelease,
        )
    }
}

@Composable
internal fun HomeWarnings(state: HomeUiState, actions: HomeActions?, appearance: AppearancePreferences) {
    if (state.isRootPreview) {
        DashboardNotice(stringResource(R.string.home_root_preview), level = WarningLevel.Notice)
    }
    if (state.checkUpdateEnabled && !appearance.hideNotices) {
        UpdateCard(state = state, actions = actions)
    }
    if (state.showManagerPrBuildWarning) {
        DashboardNotice(stringResource(id = R.string.home_pr_build_warning), level = WarningLevel.Notice)
    } else if (state.showKernelPrBuildWarning) {
        DashboardNotice(stringResource(id = R.string.home_pr_kernel_warning), level = WarningLevel.Notice)
    }
    if (state.showGkiWarning) {
        DashboardNotice(stringResource(id = R.string.home_gki_warning), level = WarningLevel.Notice)
    }
    if (state.requiresNewKernel) {
        DashboardNotice(
            stringResource(
                id = if (state.canInstallKernelUpdate) R.string.require_kernel_version else R.string.require_kernel_version_gki
            ),
            onClick = actions?.onInstallClick?.takeIf { state.canInstallKernelUpdate }
        )
    }
    if (state.requiresNewManager) {
        DashboardNotice(
            stringResource(
                id = R.string.require_manager_version
            )
        )
    }
    if (state.showLkmUpdate && !appearance.hideNotices) {
        DashboardNotice(
            message = stringResource(R.string.home_lkm_update_available),
            level = WarningLevel.Notice,
            icon = Icons.Filled.SystemUpdate,
            onClick = actions?.onInstallClick,
        )
    }
    if (state.showRootWarning) {
        DashboardNotice(stringResource(id = R.string.grant_root_failed))
    }
}
