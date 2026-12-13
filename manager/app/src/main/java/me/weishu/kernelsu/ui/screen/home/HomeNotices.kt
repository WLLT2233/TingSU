package me.weishu.kernelsu.ui.screen.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.WarningLevel
import me.weishu.kernelsu.ui.component.dialog.rememberConfirmDialog
import me.weishu.kernelsu.ui.screen.appearance.AppearancePreferences

internal data class HomeUpdateNotice(
    val message: String,
    val icon: ImageVector,
    val onClick: (() -> Unit)?,
)

@Composable
internal fun homeUpdateNotices(
    state: HomeUiState,
    actions: HomeActions?,
    hideNotices: Boolean,
): List<HomeUpdateNotice> {
    if (hideNotices) return emptyList()
    val lkmUpdate = if (state.showLkmUpdate) {
        HomeUpdateNotice(
            message = stringResource(R.string.home_lkm_update_available),
            icon = Icons.Filled.Memory,
            onClick = actions?.onInstallClick,
        )
    } else null
    val upstreamUpdate = if (state.checkUpdateEnabled && state.hasUpdate) {
        val newVersion = state.latestVersionInfo
        val title = stringResource(R.string.module_changelog)
        val updateText = stringResource(R.string.view_upstream_release)
        val updateDialog = rememberConfirmDialog(onConfirm = { actions?.onOpenUrl(newVersion.downloadUrl) })
        HomeUpdateNotice(
            message = stringResource(R.string.upstream_version_available, newVersion.versionCode),
            icon = Icons.Filled.SystemUpdate,
            onClick = actions?.let { homeActions ->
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
            },
        )
    } else null
    return listOfNotNull(lkmUpdate, upstreamUpdate)
}

@Composable
internal fun HomeWarnings(state: HomeUiState, actions: HomeActions?, updates: List<HomeUpdateNotice>) {
    if (state.isRootPreview) {
        DashboardNotice(stringResource(R.string.home_root_preview), level = WarningLevel.Notice)
    }
    updates.forEach { update ->
        DashboardNotice(update.message, WarningLevel.Notice, update.icon, update.onClick)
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
    if (state.showRootWarning) {
        DashboardNotice(stringResource(id = R.string.grant_root_failed))
    }
}
