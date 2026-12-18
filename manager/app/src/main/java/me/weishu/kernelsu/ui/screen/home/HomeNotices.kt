package me.weishu.kernelsu.ui.screen.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.ManagerUpdateChannel
import me.weishu.kernelsu.ui.component.WarningLevel
import me.weishu.kernelsu.ui.component.dialog.rememberConfirmDialog

internal data class HomeUpdateNotice(
    val label: String,
    val icon: ImageVector,
    val onClick: (() -> Unit)?,
)

@Composable
internal fun homeUpdateNotices(
    state: HomeUiState,
    actions: HomeActions?,
    hideNotices: Boolean,
    includeKernel: Boolean = true,
): List<HomeUpdateNotice> {
    if (hideNotices) return emptyList()
    val lkmUpdate = if (includeKernel && state.showLkmUpdate) {
        HomeUpdateNotice(
            label = stringResource(R.string.home_lkm_update_label),
            icon = Icons.Filled.Memory,
            onClick = actions?.onInstallClick,
        )
    } else null
    val managerUpdate = if (state.checkUpdateEnabled && state.hasUpdate) {
        val newVersion = state.latestVersionInfo
        val isBeta = state.managerUpdateChannel == ManagerUpdateChannel.Beta
        val title = stringResource(
            if (isBeta) R.string.home_manager_beta_update_title else R.string.home_manager_update_title,
            newVersion.versionName,
        )
        val updateText = stringResource(R.string.home_view_manager_release)
        val updateDialog = rememberConfirmDialog(onConfirm = { actions?.onOpenUrl(newVersion.downloadUrl) })
        HomeUpdateNotice(
            label = stringResource(
                if (isBeta) R.string.home_manager_beta_update_label else R.string.home_manager_update_label,
            ),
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
    return listOfNotNull(lkmUpdate, managerUpdate)
}

@Composable
internal fun HomeWarnings(state: HomeUiState, actions: HomeActions?) {
    if (state.isRootPreview) {
        DashboardNotice(stringResource(R.string.home_root_preview), level = WarningLevel.Notice)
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
