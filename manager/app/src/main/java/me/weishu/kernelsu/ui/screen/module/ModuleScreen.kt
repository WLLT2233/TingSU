package me.weishu.kernelsu.ui.screen.module

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.script.ScriptRepository
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.component.SearchStatus
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.screen.flash.FlashIt
import me.weishu.kernelsu.ui.screen.modulerepo.downloadFailureMessage
import me.weishu.kernelsu.ui.screen.scriptrun.ScriptRunArg
import me.weishu.kernelsu.ui.util.download
import me.weishu.kernelsu.ui.util.module.Shortcut
import me.weishu.kernelsu.ui.viewmodel.ModuleViewModel
import me.weishu.kernelsu.ui.webui.WebUIActivity

@Composable
fun ModulePager(
    bottomInnerPadding: Dp,
    isCurrentPage: Boolean = true,
    viewModel: ModuleViewModel = viewModel(),
    preview: Boolean = false,
) {
    val style = LocalUiStyle.current
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val resource = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val rawUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val uiState = rawUiState.withAccess(preview)
    val moduleActionsAllowed = uiState.canManage && !uiState.loadFailed && !uiState.magiskInstalled &&
        (!preview || !uiState.isSafeMode)
    val latestCanManage by rememberUpdatedState(uiState.canManage)
    val latestModuleActionsAllowed by rememberUpdatedState(moduleActionsAllowed)
    val installBlockedReason by rememberUpdatedState(uiState.installBlockedReason)
    fun reportInstallBlock(reason: Int) {
        viewModel.emitEffect(ModuleEffect.Toast(resource.getString(reason)))
    }

    val webUILauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { viewModel.refreshOnResume(checkUpdates = latestCanManage) }

    // Request notification permission for download progress notifications
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Download works regardless of result */ }
    val latestIsCurrentPage by rememberUpdatedState(isCurrentPage)
    val initialResumeHandled = rememberSaveable { mutableStateOf(false) }
    var notificationPermissionRequested by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(isCurrentPage, viewModel, preview) {
        if (isCurrentPage) {
            viewModel.refreshEnvironmentState(preview)
            viewModel.initializePreferences()
            val state = viewModel.uiState.value
            if (preview || (!state.hasLoaded && !state.isRefreshing)) {
                viewModel.refreshOnResume(checkUpdates = uiState.canManage)
            }
        } else {
            viewModel.dismissConfirmRequest()
            if (!rawUiState.searchStatus.isCollapsed()) {
                viewModel.updateSearchStatus(rawUiState.searchStatus.copy(searchText = "", current = SearchStatus.Status.COLLAPSED))
            }
        }
    }

    LaunchedEffect(isCurrentPage, uiState.canManage) {
        if (isCurrentPage && preview && uiState.canManage) viewModel.checkModuleUpdatesOnAccess()
        if (isCurrentPage && uiState.canManage && Build.VERSION.SDK_INT >= 33 && !notificationPermissionRequested) {
            notificationPermissionRequested = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (!uiState.canManage) viewModel.dismissConfirmRequest()
    }

    LifecycleResumeEffect(preview) {
        if (initialResumeHandled.value && latestIsCurrentPage) {
            viewModel.refreshEnvironmentState(preview)
            viewModel.refreshOnResume(checkUpdates = latestCanManage)
        }
        initialResumeHandled.value = true
        onPauseOrDispose {}
    }

    val actions = ModuleActions(
        shortcutsAvailable = !preview && moduleActionsAllowed,
        canManage = moduleActionsAllowed,
        repositoryAvailable = !preview || moduleActionsAllowed,
        onRefresh = {
            viewModel.refreshEnvironmentState(preview)
            viewModel.fetchModuleList(
                updateCheck = if (latestCanManage) ModuleViewModel.UpdateCheck.Force else ModuleViewModel.UpdateCheck.Skip,
            )
        },
        onSearchStatusChange = {
            viewModel.updateSearchStatus(it)
        },
        onSearchTextChange = { text ->
            viewModel.updateSearchText(text)
        },
        onClearSearch = {
            viewModel.updateSearchText("")
        },
        onInstallClick = { openPicker ->
            val reason = installBlockedReason
            if (reason == null) openPicker() else {
                reportInstallBlock(reason)
                if (preview) viewModel.refreshEnvironmentState(preview = true)
            }
        },
        onRequestUpdateConfirmation = { module, updateInfo ->
            val reason = installBlockedReason
            if (reason == null) {
                viewModel.requestUpdateConfirmation(module, updateInfo)
            } else {
                reportInstallBlock(reason)
            }
        },
        onRequestUninstallConfirmation = { module ->
            if (latestModuleActionsAllowed) viewModel.requestUninstallConfirmation(module)
        },
        onDismissConfirmRequest = {
            viewModel.dismissConfirmRequest()
        },
        onConfirmUpdate = confirmUpdate@{ request ->
            installBlockedReason?.let { reportInstallBlock(it); return@confirmUpdate }
            scope.launch {
                download(
                    url = request.downloadUrl,
                    fileName = request.fileName,
                    // Registry releases are size + SHA-256 checked, kept app-private and
                    // re-verified by the flash step; other updateJson sources are unchanged.
                    expected = request.expected,
                    onFailed = { failed ->
                        viewModel.emitEffect(
                            ModuleEffect.Toast(downloadFailureMessage(context, failed, request.fileName))
                        )
                    },
                    onDownloaded = { uri ->
                        if (installBlockedReason == null && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                            navigator.push(Route.Flash(FlashIt.FlashModules(listOf(uri))))
                            viewModel.markNeedRefresh()
                        }
                    },
                    onDownloading = {
                        viewModel.emitEffect(
                            ModuleEffect.Toast(
                                resource.getString(R.string.module_downloading).format(request.module.name)
                            )
                        )
                    },
                )
            }
            viewModel.dismissConfirmRequest()
        },
        onOpenRepo = {
            if (!preview || latestModuleActionsAllowed) navigator.push(Route.ModuleRepo)
        },
        onToggleSortActionFirst = {
            viewModel.toggleSortActionFirst()
        },
        onToggleSortEnabledFirst = {
            viewModel.toggleSortEnabledFirst()
        },
        onOpenWebUi = openWebUi@{ module ->
            if (!latestModuleActionsAllowed) return@openWebUi
            webUILauncher.launch(
                Intent(context, WebUIActivity::class.java)
                    .setData(
                        Shortcut.buildShortcutUri(module.id, ShortcutType.WebUI)
                    )
            )
        },
        onToggleModule = { module ->
            if (latestModuleActionsAllowed) viewModel.toggleModule(module)
        },
        onUninstallModule = { module ->
            if (latestModuleActionsAllowed) viewModel.uninstallModule(module)
        },
        onUndoUninstallModule = { module ->
            if (latestModuleActionsAllowed) viewModel.undoUninstallModule(module)
        },
        onOpenFlash = openFlash@{ uris ->
            if (uris.isEmpty()) return@openFlash
            installBlockedReason?.let { reportInstallBlock(it); return@openFlash }
            if (preview && uris.isNotEmpty()) {
                // Preview only opens the existing module installer, not the generic one-shot runner.
                navigator.push(Route.Flash(FlashIt.FlashModules(uris)))
                viewModel.markNeedRefresh()
            } else if (uris.size == 1) {
                // A one-shot script ZIP is offered to be run instead (or installed anyway).
                scope.launch {
                    val script = ScriptRepository.peekOneshot(uris.first())
                    if (script != null) {
                        navigator.push(
                            Route.ScriptRun(ScriptRunArg(uris.first(), offerInstall = true, displayName = script.name))
                        )
                    } else {
                        navigator.push(Route.Flash(FlashIt.FlashModules(uris)))
                    }
                    viewModel.markNeedRefresh()
                }
            } else if (uris.isNotEmpty()) {
                navigator.push(Route.Flash(FlashIt.FlashModules(uris)))
                viewModel.markNeedRefresh()
            }
        },
        onExecuteModuleAction = { module ->
            if (latestModuleActionsAllowed) {
                navigator.push(Route.ExecuteModuleAction(module.id))
                viewModel.markNeedRefresh()
            }
        },
    )

    val confirm = uiState.confirmDialogState.takeIf { moduleActionsAllowed }
    when (style) {
        UiStyle.Coui, UiStyle.Miuix -> CompositionLocalProvider(LocalUiStyle provides UiStyle.Miuix) {
            ModulePagerMiuix(
                uiState = uiState,
                confirmDialogState = confirm,
                moduleEvent = viewModel.moduleEvent,
                actions = actions,
                bottomInnerPadding = bottomInnerPadding,
            )
        }

        UiStyle.Material -> ModulePagerMaterial(
            uiState = uiState,
            confirmDialogState = confirm,
            moduleEvent = viewModel.moduleEvent,
            actions = actions,
            bottomInnerPadding = bottomInnerPadding,
        )
    }
}
