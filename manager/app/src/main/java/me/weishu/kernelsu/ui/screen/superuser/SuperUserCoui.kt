package me.weishu.kernelsu.ui.screen.superuser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextField
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.AppIconImage
import me.weishu.kernelsu.ui.screen.appearance.AppearanceAction
import me.weishu.kernelsu.ui.screen.appearance.AppearanceChoice
import me.weishu.kernelsu.ui.screen.appearance.AppearanceDialog
import me.weishu.kernelsu.ui.screen.appearance.AppearanceIconButton
import me.weishu.kernelsu.ui.screen.appearance.AppearancePanel
import me.weishu.kernelsu.ui.screen.appearance.AppearanceToggle
import me.weishu.kernelsu.ui.screen.appearance.CouiChoicePreference
import me.weishu.kernelsu.ui.screen.appearance.CouiPage
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel
import me.weishu.kernelsu.ui.viewmodel.AppSortType

@Composable
internal fun SuperUserPagerCoui(state: SuperUserUiState, actions: SuperUserActions, bottomInset: Dp) {
    val query = rememberTextFieldState(state.searchStatus.searchText)
    LaunchedEffect(state.searchStatus.searchText) {
        val text = state.searchStatus.searchText
        if (query.text.toString() != text) query.setTextAndPlaceCursorAtEnd(text)
    }
    LaunchedEffect(query) {
        snapshotFlow { query.text.toString() }.collect(actions.onSearchTextChange)
    }
    var showOptions by rememberSaveable { mutableStateOf(false) }
    val searching = state.searchStatus.searchText.isNotBlank()
    val groups = if (searching) state.searchResults else state.groupedApps
    CouiPage(appearanceLabel(R.string.superuser), actions = {
        actions.onOpenSulog?.let { AppearanceAction(stringResource(R.string.settings_sulog), it) }
        AppearanceIconButton(Icons.Rounded.Settings, stringResource(R.string.settings)) { showOptions = true }
        AppearanceIconButton(Icons.Rounded.Refresh, stringResource(R.string.preview_refresh), actions.onRefresh)
    }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomInset + 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item("search") {
                TextField(state = query, modifier = Modifier.fillMaxWidth(), label = stringResource(R.string.preview_search_apps),
                    lineLimits = TextFieldLineLimits.SingleLine)
            }
            if (state.appListOnly) item("preview") { Text(stringResource(R.string.preview_superuser_unavailable)) }
            if (state.error != null || state.isRefreshing || groups.isEmpty()) item("state") {
                Text(stringResource(when {
                    state.error != null -> R.string.preview_apps_unavailable
                    state.isRefreshing || !state.hasLoaded -> R.string.refresh_refresh
                    searching -> R.string.preview_no_matches
                    else -> R.string.preview_apps_empty
                }))
            }
            items(groups, key = { it.uid }, contentType = { "app" }) { group ->
                val app = group.primary
                val summary = buildList {
                    add(app.displayIdentifier)
                    if (group.apps.size > 1) add(stringResource(R.string.group_contains_apps, group.apps.size))
                    if (!state.appListOnly) {
                        if (group.anyAllowSu) add("ROOT")
                        if (group.shouldUmount) add("UMOUNT")
                        if (group.anyCustom) add("CUSTOM")
                    }
                }.joinToString(" · ")
                AppearancePanel(Modifier.fillMaxWidth()) {
                    AppearanceChoice(group.ownerName ?: app.label, summary, leading = {
                        AppIconImage(Modifier.size(40.dp), app.packageInfo, app.label)
                    }, onClick = if (state.appListOnly) null else ({ actions.onOpenProfile(group) }))
                }
            }
        }
    }
    if (showOptions) {
        AppearanceDialog(stringResource(R.string.settings), onDismiss = { showOptions = false },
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
