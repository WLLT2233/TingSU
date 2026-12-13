package me.weishu.kernelsu.ui.screen.module

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.FloatingActionButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Switch
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.Module
import me.weishu.kernelsu.data.model.ModuleUpdateInfo
import me.weishu.kernelsu.ui.component.ObserveAsEvents
import me.weishu.kernelsu.ui.component.ScrollToTopOnChange
import me.weishu.kernelsu.ui.component.dialog.rememberConfirmDialog
import me.weishu.kernelsu.ui.component.dialog.rememberLoadingDialog
import me.weishu.kernelsu.ui.screen.appearance.AppearanceAction
import me.weishu.kernelsu.ui.screen.appearance.AppearanceDialog
import me.weishu.kernelsu.ui.screen.appearance.AppearanceIconButton
import me.weishu.kernelsu.ui.screen.appearance.AppearanceToggle
import me.weishu.kernelsu.ui.screen.appearance.CouiManagementNotice
import me.weishu.kernelsu.ui.screen.appearance.CouiManagementSearch
import me.weishu.kernelsu.ui.screen.appearance.CouiPage
import me.weishu.kernelsu.ui.screen.appearance.CouiStatusTag
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel
import me.weishu.kernelsu.ui.theme.LocalModuleDescriptionMaxLines

@Composable
internal fun ModulePagerCoui(
    state: ModuleUiState,
    confirmation: ModuleConfirmDialogState?,
    events: Flow<ModuleEffect>,
    actions: ModuleActions,
    bottomInset: Dp,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loading = rememberLoadingDialog()
    val searching = state.searchStatus.searchText.isNotBlank()
    val modules = if (searching) state.searchResults else state.moduleList
    val latestModules by rememberUpdatedState(modules)
    val refreshing by rememberUpdatedState(state.isRefreshing)
    val listState = rememberLazyListState()
    ScrollToTopOnChange(listState, state.searchStatus.searchText, state.sortActionFirst, state.sortEnabledFirst,
        isBusy = { refreshing }) { latestModules }
    val pickZip = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents(), actions.onOpenFlash)
    var showSort by rememberSaveable { mutableStateOf(false) }
    val confirm = rememberConfirmDialog(
        onConfirm = {
            when (val request = confirmation?.request) {
                is ModuleConfirmRequest.Uninstall -> actions.onUninstallModule(request.module)
                is ModuleConfirmRequest.Update -> actions.onConfirmUpdate(request)
                null -> Unit
            }
        },
        onDismiss = actions.onDismissConfirmRequest,
    )
    LaunchedEffect(confirmation) {
        if (confirmation == null) confirm.hide() else confirm.showConfirm(
            title = confirmation.title, content = confirmation.content,
            markdown = confirmation.markdown, html = confirmation.html,
            confirm = confirmation.confirm, dismiss = confirmation.dismiss, restricted = confirmation.restricted,
        )
    }
    ObserveAsEvents(events) { event ->
        val message = when (event) {
            is ModuleEffect.Toast -> event.message
            is ModuleEffect.SnackBar -> event.message
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    CouiPage(
        title = appearanceLabel(R.string.module),
        actions = {
            if (actions.repositoryAvailable) {
                AppearanceIconButton(Icons.Rounded.CloudDownload, stringResource(R.string.module_repos), actions.onOpenRepo)
            }
            AppearanceIconButton(Icons.AutoMirrored.Rounded.Sort, stringResource(R.string.menu_sort)) { showSort = true }
            AppearanceIconButton(Icons.Rounded.Refresh, stringResource(R.string.preview_refresh), actions.onRefresh)
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { actions.onInstallClick { pickZip.launch("application/zip") } },
                modifier = Modifier.padding(bottom = bottomInset),
            ) {
                Icon(Icons.Rounded.Add, stringResource(R.string.module_install), Modifier.size(24.dp))
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            if (!state.magiskInstalled && !state.loadFailed) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    CouiManagementSearch(state.searchStatus.searchText, actions.onSearchTextChange,
                        stringResource(R.string.preview_search_modules))
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomInset + 80.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val status = state.installBlockedReason ?: when {
                    modules.isNotEmpty() -> null
                    state.isRefreshing || !state.hasLoaded -> R.string.refresh_refresh
                    searching -> R.string.preview_no_matches
                    else -> R.string.module_empty
                }
                if (status != null) item("state") {
                    CouiManagementNotice(stringResource(status))
                }
                if (!state.magiskInstalled && !state.loadFailed) {
                    items(modules, key = { "module:${it.id}" }, contentType = { "module" }) { module ->
                        val update = state.updateInfo[module.id] ?: ModuleUpdateInfo.Empty
                        ModuleCardCoui(
                            module, update, actions,
                            onUpdate = { scope.launch { loading.withLoading { actions.onRequestUpdateConfirmation(module, update) } } },
                        )
                    }
                }
            }
        }
    }

    if (showSort) {
        AppearanceDialog(stringResource(R.string.menu_sort), onDismiss = { showSort = false },
            confirmLabel = stringResource(android.R.string.ok), onConfirm = { showSort = false }) {
            AppearanceToggle(stringResource(R.string.module_sort_action_first), state.sortActionFirst, { actions.onToggleSortActionFirst() })
            AppearanceToggle(stringResource(R.string.module_sort_enabled_first), state.sortEnabledFirst, { actions.onToggleSortEnabledFirst() })
        }
    }
}

@Composable
private fun ModuleCardCoui(module: Module, update: ModuleUpdateInfo, actions: ModuleActions, onUpdate: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val decoration = if (module.remove) TextDecoration.LineThrough else TextDecoration.None
    val canOpen = actions.canManage && module.enabled && !module.remove && !module.update
    val colors = COUITheme.colorScheme
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(module.name.ifBlank { module.id },
                        style = COUITheme.textStyles.bodyL, fontWeight = FontWeight.SemiBold,
                        textDecoration = decoration, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${stringResource(R.string.module_version)}: ${module.version}", style = COUITheme.textStyles.bodyS,
                        textDecoration = decoration, color = colors.labelSecondary)
                    Text("${stringResource(R.string.module_author)}: ${module.author}", style = COUITheme.textStyles.bodyS,
                        textDecoration = decoration, color = colors.labelSecondary)
                }
                Switch(module.enabled, { actions.onToggleModule(module) }, enabled = actions.canManage && !module.update)
            }
            if (module.description.isNotBlank()) {
                val lines = LocalModuleDescriptionMaxLines.current.coerceAtLeast(1)
                var overflow by remember(module.description, lines) { mutableStateOf(false) }
                Text(module.description, maxLines = if (expanded) Int.MAX_VALUE else lines, overflow = TextOverflow.Ellipsis,
                    style = COUITheme.textStyles.bodyS, textDecoration = decoration, color = colors.labelSecondary,
                    onTextLayout = { if (!expanded) overflow = it.hasVisualOverflow })
                if (overflow || expanded) AppearanceAction(
                    stringResource(if (expanded) R.string.module_description_collapse else R.string.expand), { expanded = !expanded },
                )
            }
            val warning = module.preinitWarning()
            if (module.metamodule || module.update || warning != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (module.metamodule) CouiStatusTag("META")
                    if (module.update) CouiStatusTag(stringResource(R.string.reboot_to_apply))
                    if (warning != null) CouiStatusTag(stringResource(warning), colors.error)
                }
            }
            Spacer(Modifier.fillMaxWidth().height(Dp.Hairline).background(colors.divider))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (module.hasActionScript) AppearanceAction(stringResource(R.string.action), { actions.onExecuteModuleAction(module) }, canOpen)
                if (module.hasWebUi) AppearanceAction(stringResource(R.string.open), { actions.onOpenWebUi(module) }, canOpen)
                if (update.downloadUrl.isNotBlank()) AppearanceAction(stringResource(R.string.module_update), onUpdate, canOpen)
                AppearanceAction(stringResource(if (module.remove) R.string.undo else R.string.uninstall), {
                    if (module.remove) actions.onUndoUninstallModule(module) else actions.onRequestUninstallConfirmation(module)
                }, actions.canManage)
            }
        }
    }
}
