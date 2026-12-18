package me.weishu.kernelsu.ui.viewmodel

import android.os.Build
import android.os.SystemClock
import android.system.Os
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.BuildConfig
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.data.repository.ModuleRepositoryImpl
import me.weishu.kernelsu.data.repository.SettingsRepository
import me.weishu.kernelsu.data.repository.SettingsRepositoryImpl
import me.weishu.kernelsu.getKernelVersion
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.screen.home.HomeUiState
import me.weishu.kernelsu.ui.screen.home.HomeServiceMode
import me.weishu.kernelsu.ui.screen.home.SystemInfo
import me.weishu.kernelsu.ui.screen.home.getManagerVersion
import me.weishu.kernelsu.ui.util.checkNewVersion
import me.weishu.kernelsu.ui.util.getSELinuxStatusRaw
import me.weishu.kernelsu.ui.util.module.LatestVersionInfo
import me.weishu.kernelsu.ui.util.resolveDeviceName
import me.weishu.kernelsu.ui.util.rootAvailable
import me.weishu.kernelsu.ui.util.withNewRootShell

class HomeViewModel(
    private val settingsRepo: SettingsRepository = SettingsRepositoryImpl()
) : ViewModel() {

    private companion object {
        const val UPDATE_CHECK_INTERVAL_MILLIS = 60 * 60 * 1_000L
        const val UPDATE_RETRY_INTERVAL_MILLIS = 5 * 60 * 1_000L
    }

    private val _uiState = MutableStateFlow(buildState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()
    private val selectedServiceMode = MutableStateFlow(HomeServiceMode.read(ksuApp))
    internal val serviceMode = selectedServiceMode.asStateFlow()

    fun switchServiceMode() {
        val next = selectedServiceMode.value.other()
        next.save(ksuApp)
        selectedServiceMode.value = next
    }

    private var updateCheckJob: Job? = null
    private var nextUpdateCheckAt = 0L

    internal fun updateDashboardCounts(moduleCount: Int?, grantedAppCount: Int?) {
        _uiState.update { state ->
            if (!state.isManager) state else state.copy(
                previewModuleCount = moduleCount ?: state.previewModuleCount,
                grantedAppCount = grantedAppCount ?: state.grantedAppCount,
            )
        }
    }

    fun refresh() {
        refreshManagerUpdate()
        viewModelScope.launch {
            val baseState = withContext(Dispatchers.IO) {
                val state = buildState(recheckRoot = true)
                if (!state.isRootPreview) state else {
                    state.copy(
                        previewModuleCount = ModuleRepositoryImpl().getModules().getOrNull()?.size,
                    )
                }
            }
            _uiState.update {
                baseState.copy(
                    checkUpdateEnabled = it.checkUpdateEnabled,
                    managerUpdateChannel = it.managerUpdateChannel,
                    latestVersionInfo = it.latestVersionInfo,
                    previewModuleCount = if (baseState.isManager && it.isManager) it.previewModuleCount else baseState.previewModuleCount,
                    grantedAppCount = if (baseState.isManager && it.isManager) it.grantedAppCount else null,
                )
            }
        }
    }

    private fun refreshManagerUpdate() {
        val enabled = settingsRepo.checkUpdate
        val channel = settingsRepo.managerUpdateChannel
        val state = _uiState.value
        if (channel != state.managerUpdateChannel || enabled != state.checkUpdateEnabled) {
            updateCheckJob?.cancel()
            updateCheckJob = null
            nextUpdateCheckAt = 0
            _uiState.update {
                it.copy(
                    checkUpdateEnabled = enabled,
                    managerUpdateChannel = channel,
                    latestVersionInfo = LatestVersionInfo(),
                )
            }
        }
        if (!enabled || updateCheckJob?.isActive == true ||
            SystemClock.elapsedRealtime() < nextUpdateCheckAt
        ) return

        updateCheckJob = viewModelScope.launch {
            val latest = checkNewVersion(channel)
            if (!settingsRepo.checkUpdate || settingsRepo.managerUpdateChannel != channel) return@launch
            val interval = if (latest.versionCode > 0) {
                _uiState.update { it.copy(latestVersionInfo = latest) }
                UPDATE_CHECK_INTERVAL_MILLIS
            } else {
                UPDATE_RETRY_INTERVAL_MILLIS
            }
            nextUpdateCheckAt = SystemClock.elapsedRealtime() + interval
        }
    }

    private fun buildState(recheckRoot: Boolean = false): HomeUiState {
        val kernelVersion = getKernelVersion()
        val isManager = Natives.isManager
        val ksuVersion = if (isManager) Natives.version else null
        val kernelUAPIVersion = if (isManager) Natives.kernelUAPIVersion else null
        val managerUAPIVersion = Natives.managerUAPIVersion
        val lkmMode = ksuVersion?.let { if (kernelVersion.isGKI()) Natives.isLkmMode else null }
        val isRootAvailable = rootAvailable() || (recheckRoot && withNewRootShell { isRoot })
        val managerVersion = getManagerVersion(ksuApp)

        return HomeUiState(
            kernelVersion = kernelVersion,
            ksuVersion = ksuVersion,
            lkmMode = lkmMode,
            isLkmBundled = lkmMode == true && Natives.isLkmBundled,
            isManager = isManager,
            isManagerPrBuild = BuildConfig.IS_PR_BUILD,
            isKernelPrBuild = Natives.isPrBuild,
            requiresNewKernel = isManager && Natives.managerUAPIVersion > Natives.kernelUAPIVersion,
            requiresNewManager = isManager && Natives.managerUAPIVersion < Natives.kernelUAPIVersion,
            kernelUAPIVersion = kernelUAPIVersion,
            managerUAPIVersion = managerUAPIVersion,
            isRootAvailable = isRootAvailable,
            isSafeMode = Natives.isSafeMode,
            isLateLoadMode = Natives.isLateLoadMode,
            checkUpdateEnabled = settingsRepo.checkUpdate,
            managerUpdateChannel = settingsRepo.managerUpdateChannel,
            latestVersionInfo = LatestVersionInfo(),
            currentManagerVersionCode = managerVersion.versionCode,
            systemInfo = SystemInfo(
                kernelVersion = Os.uname().release,
                managerVersion = "${managerVersion.versionName} (${managerVersion.versionCode}-$managerUAPIVersion)",
                deviceModel = resolveDeviceName(),
                fingerprint = Build.FINGERPRINT,
                selinuxStatus = getSELinuxStatusRaw(),
                seccompStatus = runCatching {
                    Os.prctl(21 /* PR_GET_SECCOMP */, 0, 0, 0, 0)
                }.getOrDefault(-1),
            ),
        )
    }
}
