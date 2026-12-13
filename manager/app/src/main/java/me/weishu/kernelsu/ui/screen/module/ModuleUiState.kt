package me.weishu.kernelsu.ui.screen.module

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.Module
import me.weishu.kernelsu.data.model.ModuleUpdateInfo
import me.weishu.kernelsu.data.registry.ExpectedFile
import me.weishu.kernelsu.ui.component.SearchStatus

sealed interface ModuleConfirmRequest {
    data class Update(
        val module: Module,
        val downloadUrl: String,
        val fileName: String,
        /** Set when the update is a registry release: size + SHA-256 are enforced. */
        val expected: ExpectedFile? = null,
    ) : ModuleConfirmRequest

    data class Uninstall(
        val module: Module,
    ) : ModuleConfirmRequest
}

@Immutable
data class ModuleConfirmDialogState(
    val request: ModuleConfirmRequest,
    val title: String,
    val content: String? = null,
    val markdown: Boolean = false,
    val html: Boolean = false,
    /** Registry-hosted content: render with JavaScript off and network locked to the registry. */
    val restricted: Boolean = false,
    val confirm: String? = null,
    val dismiss: String? = null,
)

sealed interface ModuleEffect {
    data class Toast(
        val message: String,
    ) : ModuleEffect

    data class SnackBar(
        val message: String,
    ) : ModuleEffect
}

// Null state means the device has not finished checking the existing preview access.
@Immutable
data class PreviewModuleAccess(@param:StringRes @get:StringRes val error: Int?)

@Immutable
data class ModuleUiState(
    val isRefreshing: Boolean = false,
    // True after a successful read, including a valid empty module list.
    val hasLoaded: Boolean = false,
    val loadFailed: Boolean = false,
    val modules: List<Module> = emptyList(),
    val moduleList: List<Module> = emptyList(),
    val updateInfo: Map<String, ModuleUpdateInfo> = emptyMap(),
    val searchStatus: SearchStatus = SearchStatus(""),
    val searchResults: List<Module> = emptyList(),
    val sortEnabledFirst: Boolean = false,
    val sortActionFirst: Boolean = false,
    val checkModuleUpdate: Boolean = true,
    val isSafeMode: Boolean = false,
    val magiskInstalled: Boolean = false,
    val confirmDialogState: ModuleConfirmDialogState? = null,
    val canManage: Boolean = true,
    val previewAccess: PreviewModuleAccess? = null,
    val isPreview: Boolean = false,
) {
    @get:StringRes
    val installBlockedReason: Int?
        get() = when {
            isSafeMode -> R.string.safe_mode_module_disabled
            magiskInstalled -> R.string.module_magisk_conflict
            isPreview && previewAccess?.error != null -> previewAccess.error
            loadFailed -> R.string.preview_modules_unavailable
            isPreview && (previewAccess == null || !hasLoaded) -> R.string.module_access_pending
            !canManage -> R.string.module_backend_unavailable
            else -> null
        }

    internal fun withAccess(preview: Boolean): ModuleUiState = copy(
        isPreview = preview,
        canManage = !preview || (previewAccess != null && previewAccess.error == null && hasLoaded && !isSafeMode),
    )
}

@Immutable
data class ModuleActions(
    val shortcutsAvailable: Boolean = true,
    val canManage: Boolean = true,
    val repositoryAvailable: Boolean = true,
    val onRefresh: () -> Unit,
    val onSearchStatusChange: (SearchStatus) -> Unit,
    val onSearchTextChange: (String) -> Unit,
    val onClearSearch: () -> Unit,
    val onInstallClick: (() -> Unit) -> Unit,
    val onRequestUpdateConfirmation: suspend (Module, ModuleUpdateInfo) -> Unit,
    val onRequestUninstallConfirmation: (Module) -> Unit,
    val onDismissConfirmRequest: () -> Unit,
    val onConfirmUpdate: (ModuleConfirmRequest.Update) -> Unit,
    val onOpenRepo: () -> Unit,
    val onToggleSortActionFirst: () -> Unit,
    val onToggleSortEnabledFirst: () -> Unit,
    val onOpenWebUi: (Module) -> Unit,
    val onToggleModule: (Module) -> Unit,
    val onUninstallModule: (Module) -> Unit,
    val onUndoUninstallModule: (Module) -> Unit,
    val onOpenFlash: (List<Uri>) -> Unit,
    val onExecuteModuleAction: (Module) -> Unit,
)
