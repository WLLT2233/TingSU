package me.weishu.kernelsu.ui.screen.superuser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.theme.COUITheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.AppIconImage
import me.weishu.kernelsu.ui.component.ScrollToTopOnChange
import me.weishu.kernelsu.ui.screen.appearance.AppearanceChoice
import me.weishu.kernelsu.ui.screen.appearance.AppearanceDialog
import me.weishu.kernelsu.ui.screen.appearance.AppearanceIconButton
import me.weishu.kernelsu.ui.screen.appearance.AppearancePanel
import me.weishu.kernelsu.ui.screen.appearance.AppearanceToggle
import me.weishu.kernelsu.ui.screen.appearance.CouiChoicePreference
import me.weishu.kernelsu.ui.screen.appearance.CouiManagementNotice
import me.weishu.kernelsu.ui.screen.appearance.CouiManagementSearch
import me.weishu.kernelsu.ui.screen.appearance.CouiPage
import me.weishu.kernelsu.ui.screen.appearance.CouiStatusTag
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel
import me.weishu.kernelsu.ui.viewmodel.AppSortType

@Composable
internal fun SuperUserPagerCoui(state: SuperUserUiState, actions: SuperUserActions, bottomInset: Dp) {
    var showOptions by rememberSaveable { mutableStateOf(false) }
    var expandedUid by rememberSaveable { mutableStateOf<Int?>(null) }
    val searching = state.searchStatus.searchText.isNotBlank()
    val groups = if (searching) state.searchResults else state.groupedApps
    val latestGroups by rememberUpdatedState(groups)
    val refreshing by rememberUpdatedState(state.isRefreshing)
    val listState = rememberLazyListState()
    ScrollToTopOnChange(
        listState, state.searchStatus.searchText, state.sortConfig, state.showSystemApps, state.showOnlyPrimaryUserApps,
        isBusy = { refreshing },
    ) { latestGroups }
    CouiPage(appearanceLabel(R.string.superuser), actions = {
        actions.onOpenSulog?.let {
            AppearanceIconButton(Icons.AutoMirrored.Rounded.ListAlt, stringResource(R.string.settings_sulog), it)
        }
        AppearanceIconButton(Icons.AutoMirrored.Rounded.Sort, stringResource(R.string.menu_sort)) { showOptions = true }
        AppearanceIconButton(Icons.Rounded.Refresh, stringResource(R.string.preview_refresh), actions.onRefresh)
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                CouiManagementSearch(state.searchStatus.searchText, actions.onSearchTextChange,
                    stringResource(R.string.preview_search_apps))
            }
            LazyColumn(
                Modifier.weight(1f),
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomInset + 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (state.appListOnly && state.error == null) item("preview") {
                    CouiManagementNotice(stringResource(R.string.preview_superuser_unavailable))
                }
                if (state.error != null || groups.isEmpty()) item("state") {
                    CouiManagementNotice(stringResource(when {
                        state.error != null -> R.string.preview_apps_unavailable
                        state.isRefreshing || !state.hasLoaded -> R.string.refresh_refresh
                        searching -> R.string.preview_no_matches
                        else -> R.string.preview_apps_empty
                    }))
                }
                items(groups, key = { it.uid }, contentType = { "app" }) { group ->
                    CouiAppGroup(
                        group, expandedUid == group.uid, state.appListOnly,
                        onExpand = { expandedUid = if (expandedUid == group.uid) null else group.uid },
                        onOpen = { actions.onOpenProfile(group) },
                    )
                }
            }
        }
    }
    if (showOptions) {
        AppearanceDialog(stringResource(R.string.menu_sort), onDismiss = { showOptions = false },
            confirmLabel = stringResource(android.R.string.ok), onConfirm = { showOptions = false }) {
            val labels = listOf(R.string.sort_by_name, R.string.sort_by_package_name, R.string.sort_by_install_time, R.string.sort_by_update_time)
            CouiChoicePreference(stringResource(R.string.menu_sort), null, labels.map { stringResource(it) },
                state.sortConfig.sortType.ordinal, { actions.onUpdateSortConfig(state.sortConfig.withType(AppSortType.entries[it])) })
            AppearanceToggle(stringResource(R.string.sort_reverse), state.sortConfig.reversed,
                { actions.onUpdateSortConfig(state.sortConfig.toggleReversed()) })
            AppearanceToggle(stringResource(R.string.show_system_apps), state.showSystemApps, { actions.onToggleShowSystemApps() })
            if (state.userIds.size > 1) AppearanceToggle(stringResource(R.string.show_only_primary_user_apps),
                state.showOnlyPrimaryUserApps, { actions.onToggleShowOnlyPrimaryUserApps() })
        }
    }
}

@Composable
private fun CouiAppGroup(group: GroupedApps, expanded: Boolean, appListOnly: Boolean, onExpand: () -> Unit, onOpen: () -> Unit) {
    val app = group.primary
    val groupHasChildren = group.apps.size > 1
    val open = if (appListOnly) null else onOpen
    val colors = COUITheme.colorScheme
    val userId = group.uid / 100000
    AppearancePanel(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                AppearanceChoice(
                    title = group.ownerName ?: app.label,
                    summary = if (groupHasChildren) stringResource(R.string.group_contains_apps, group.apps.size)
                        else app.displayIdentifier,
                    leading = { AppIconImage(Modifier.size(44.dp), app.packageInfo, app.label) },
                    onClick = open,
                )
            }
            if (groupHasChildren) {
                AppearanceIconButton(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    stringResource(if (expanded) R.string.module_description_collapse else R.string.expand),
                    onExpand,
                )
            }
        }
        if (userId != 0 || (!appListOnly && (group.anyAllowSu || group.shouldUmount || group.anyCustom))) {
            FlowRow(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!appListOnly) {
                    if (group.anyAllowSu) CouiStatusTag("ROOT", colors.success)
                    if (group.shouldUmount) CouiStatusTag("UMOUNT", colors.labelSecondary)
                    if (group.anyCustom) CouiStatusTag("CUSTOM")
                }
                if (userId != 0) CouiStatusTag("USER $userId", colors.labelSecondary)
            }
        }
        if (expanded && groupHasChildren) {
            group.apps.forEach { child ->
                AppearanceChoice(
                    child.label, child.displayIdentifier,
                    leading = { AppIconImage(Modifier.size(32.dp), child.packageInfo, child.label) },
                    onClick = open,
                )
            }
        }
    }
}
