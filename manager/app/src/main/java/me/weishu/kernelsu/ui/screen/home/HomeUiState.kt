package me.weishu.kernelsu.ui.screen.home

import android.content.Context
import androidx.core.content.edit
import androidx.compose.runtime.Immutable
import me.weishu.kernelsu.KernelVersion
import me.weishu.kernelsu.data.model.ManagerUpdateChannel
import me.weishu.kernelsu.ui.util.module.LatestVersionInfo

internal enum class HomeServiceMode {
    Su, Bridge;

    fun other() = if (this == Su) Bridge else Su

    fun save(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(MODE, name) }
    }

    companion object {
        private const val PREFS = "home_service"
        private const val MODE = "mode"

        fun read(context: Context): HomeServiceMode {
            val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(MODE, null)
            return entries.firstOrNull { it.name == stored } ?: Su
        }
    }
}

@Immutable
data class HomeUiState(
    val kernelVersion: KernelVersion,
    val ksuVersion: Int?,
    val managerUAPIVersion: Int,
    val kernelUAPIVersion: Int?,
    val lkmMode: Boolean?,
    val isLkmBundled: Boolean,
    val isManager: Boolean,
    val isManagerPrBuild: Boolean,
    val isKernelPrBuild: Boolean,
    val requiresNewKernel: Boolean,
    val requiresNewManager: Boolean,
    val isRootAvailable: Boolean,
    val isSafeMode: Boolean,
    val isLateLoadMode: Boolean,
    val checkUpdateEnabled: Boolean,
    val latestVersionInfo: LatestVersionInfo,
    val currentManagerVersionCode: Long,
    val systemInfo: SystemInfo,
    val managerUpdateChannel: ManagerUpdateChannel = ManagerUpdateChannel.Release,
    val previewModuleCount: Int? = null,
    val grantedAppCount: Int? = null,
) {
    val isRootPreview: Boolean
        get() = !isManager && isRootAvailable

    val isSELinuxPermissive: Boolean
        get() = systemInfo.selinuxStatus == "Permissive"

    val showGkiWarning: Boolean
        get() = ksuVersion != null && lkmMode == false

    val showLkmUpdate: Boolean
        get() = isManager &&
                lkmMode == true &&
                isLkmBundled &&
                canInstallKernelUpdate &&
                ksuVersion?.toLong() != currentManagerVersionCode &&
                !requiresNewKernel &&
                !requiresNewManager

    // Jailbreak mode runs on locked bootloaders, so flashing a boot image would brick the device.
    val canInstallKernelUpdate: Boolean
        get() = lkmMode == true && !isLateLoadMode

    val showCustomLkmBadge: Boolean
        get() = lkmMode == true && !isLkmBundled

    val showRootWarning: Boolean
        get() = ksuVersion != null && !isRootAvailable

    val showManagerPrBuildWarning: Boolean
        get() = isManager && isManagerPrBuild

    val showKernelPrBuildWarning: Boolean
        get() = isManager && !isManagerPrBuild && isKernelPrBuild

    val hasUpdate: Boolean
        get() = latestVersionInfo.versionCode > currentManagerVersionCode
}


@Immutable
data class HomeActions(
    val onInstallClick: () -> Unit,
    val onOpenUrl: (String) -> Unit,
    val onJailbreakClick: () -> Unit = {},
    val onOpenModules: (() -> Unit)? = null,
    val onOpenSuperUsers: (() -> Unit)? = null,
)
