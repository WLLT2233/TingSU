package me.weishu.kernelsu.ui.screen.appearance

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.screen.home.HomeUiState

internal enum class AppearanceSection(@param:StringRes val label: Int) {
    Colors(R.string.appearance_colors), Labels(R.string.appearance_actions), Home(R.string.appearance_home),
    Navigation(R.string.settings_theme_group_navigation), Interface(R.string.settings_theme_group_interface),
    Details(R.string.module),
}

@Composable
internal fun AppearanceTabs(selected: AppearanceSection, onSelect: (AppearanceSection) -> Unit) {
    AppearanceMaterialColors {
        Column(Modifier.fillMaxWidth()) {
            AppearanceSection.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { section ->
                        FilterChip(selected == section, { onSelect(section) }, { Text(stringResource(section.label)) },
                            modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceSwitch(title: Int, checked: Boolean, onChange: (Boolean) -> Unit, summary: Int? = null,
    enabled: Boolean = true) {
    ListItem(headlineContent = { Text(appearanceLabel(title)) },
        supportingContent = summary?.let { { Text(stringResource(it)) } },
        trailingContent = { Switch(checked, onChange, enabled = enabled) })
}

@Composable
internal fun AppearanceControls(section: AppearanceSection, homeState: HomeUiState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = AppearancePreferences.get(context)
    val navigator = LocalNavigator.current
    AppearanceMaterialColors {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (section) {
                AppearanceSection.Labels -> Card {
                    ListItem(headlineContent = { Text(appearanceLabel(R.string.appearance_icons)) },
                        modifier = Modifier.clickable { navigator.push(Route.AppearanceIcons) })
                    ListItem(headlineContent = { Text(appearanceLabel(R.string.appearance_text)) },
                        modifier = Modifier.clickable { navigator.push(Route.AppearanceText) })
                }
                AppearanceSection.Home -> {
                    Card {
                        AppearanceSwitch(R.string.appearance_complete_status, prefs.completeStatus, prefs::updateCompleteStatus)
                        AppearanceSwitch(R.string.appearance_hide_notices, prefs.hideNotices, prefs::updateHideNotices,
                            R.string.appearance_hide_notices_summary)
                    }
                    StickerEditor(prefs, homeState) { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                }
                else -> Unit
            }
        }
    }
}

private val textGroups = listOf(
    R.string.appearance_home_group to listOf(R.string.app_name, R.string.home_working,
        R.string.home_not_installed, R.string.home_click_to_install, R.string.home_unsupported,
        R.string.home_lkm_custom, R.string.safe_mode, R.string.home_kernel, R.string.home_manager_version,
        R.string.home_device_model, R.string.home_fingerprint, R.string.home_selinux_status,
        R.string.home_seccomp_status, R.string.home_preview_module_count),
    R.string.appearance_navigation_group to listOf(R.string.home, R.string.superuser, R.string.module,
        R.string.settings, R.string.settings_theme, R.string.appearance_text, R.string.appearance_icons,
        R.string.about, R.string.install, R.string.settings_profile_template, R.string.module_repos),
    R.string.appearance_settings_group to listOf(R.string.settings_ui_mode, R.string.settings_check_update,
        R.string.settings_module_check_update, R.string.settings_enable_predictive_back,
        R.string.settings_enable_swipe_dismiss, R.string.settings_page_scale,
        R.string.settings_navigation_badge, R.string.appearance_complete_status, R.string.appearance_hide_notices)
)

@Composable
internal fun AppearanceTextScreen() {
    val context = LocalContext.current
    val prefs = AppearancePreferences.get(context)
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var reset by rememberSaveable { mutableStateOf(false) }
    AppearancePage(R.string.appearance_text,
        actions = { IconButton(onClick = { reset = true }) {
            Icon(Icons.Rounded.Restore, stringResource(R.string.appearance_reset_text))
        } }, overlay = {
            if (reset) AlertDialog(
            onDismissRequest = { reset = false },
            title = { Text(stringResource(R.string.appearance_reset_text)) },
            confirmButton = { TextButton(onClick = { prefs.resetLabels(); reset = false }) { Text(stringResource(android.R.string.ok)) } },
            dismissButton = { TextButton(onClick = { reset = false }) { Text(stringResource(android.R.string.cancel)) } },
            )
            editing?.let { id ->
                val key = context.resources.getResourceEntryName(id)
                var value by rememberSaveable(id) { mutableStateOf(prefs.getLabel(key).orEmpty()) }
                AlertDialog(
                    onDismissRequest = { editing = null },
                    title = { Text(stringResource(id)) },
                    text = { OutlinedTextField(value, { value = it.take(160) }, singleLine = true,
                        placeholder = { Text(stringResource(id)) }) },
                    confirmButton = { TextButton(onClick = { prefs.setLabel(key, value); editing = null }) {
                        Text(stringResource(android.R.string.ok))
                    } },
                    dismissButton = { TextButton(onClick = { editing = null }) { Text(stringResource(android.R.string.cancel)) } },
                )
            }
        }
    ) {
        textGroups.forEach { (section, labels) ->
            item {
                Text(stringResource(section), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(4.dp))
                Card {
                    labels.forEach { id ->
                        ListItem(headlineContent = { Text(appearanceLabel(id)) }, supportingContent = {
                            Text(stringResource(R.string.appearance_default_text, stringResource(id)))
                        }, modifier = Modifier.clickable { editing = id })
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppearanceIconScreen() {
    val context = LocalContext.current
    val prefs = AppearancePreferences.get(context)
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    fun notify(id: Int) { Toast.makeText(context, id, Toast.LENGTH_SHORT).show() }
    val importZip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !importing) scope.launch {
            importing = true
            try {
                val remaining = AppearancePreferences.MAX_CUSTOM_ICONS - prefs.customIcons.size
                val names = withContext(Dispatchers.IO) { runCatching { importIcons(context, uri, remaining) }.getOrNull() }
                if (names.isNullOrEmpty()) notify(R.string.appearance_import_failed)
                else prefs.updateCustomIcons(prefs.customIcons + names)
            } finally {
                importing = false
            }
        }
    }
    fun applyIcon(icon: Int, themed: Boolean) {
        if (runCatching { setLauncherIcon(context, icon, themed) }.isSuccess) prefs.setIcon(icon, themed)
        else notify(R.string.appearance_launcher_unsupported)
    }
    AppearancePage(R.string.appearance_icons) {
        item { Card {
            AppearanceSwitch(R.string.appearance_themed_icons, prefs.themedIcon, {
                applyIcon(prefs.launcherIcon, it)
            }, R.string.appearance_themed_icons_summary, enabled = Build.VERSION.SDK_INT >= 33)
        } }
        item { Card {
            Text(stringResource(R.string.appearance_builtin_icons), Modifier.padding(14.dp),
                style = MaterialTheme.typography.titleMedium)
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(R.string.appearance_default_icon, R.string.appearance_classic_icon).forEachIndexed { index, label ->
                    FilterChip(prefs.launcherIcon == index, { applyIcon(index, prefs.themedIcon) },
                        label = { Text(stringResource(label)) },
                        leadingIcon = {
                            val drawable = if (index == 0) R.drawable.ic_launcher_foreground else R.drawable.ic_launcher_classic_foreground
                            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(drawable), null, Modifier.size(28.dp))
                        })
                }
            }
        } }
        item { Card {
            val enabled = !importing && prefs.customIcons.size < AppearancePreferences.MAX_CUSTOM_ICONS
            ListItem(headlineContent = { Text(stringResource(R.string.appearance_import_icons)) },
                supportingContent = { Text(stringResource(R.string.appearance_import_icons_summary)) },
                modifier = Modifier.clickable(enabled = enabled) {
                    importZip.launch(arrayOf("application/zip", "application/x-zip", "application/x-zip-compressed", "application/octet-stream"))
                })
        } }
        item { Card {
            if (prefs.customIcons.isEmpty()) ListItem(headlineContent = { Text(stringResource(R.string.appearance_no_icons)) })
            prefs.customIcons.forEachIndexed { index, name ->
                ListItem(headlineContent = { Text(stringResource(R.string.appearance_icon_number, index + 1)) },
                    leadingContent = { AppearanceImage(name, Modifier.size(46.dp)) },
                    supportingContent = { Text(stringResource(R.string.appearance_shortcut)) },
                    modifier = Modifier.clickable {
                        if (!runCatching { pinCustomIcon(context, name) }.getOrDefault(false)) {
                            notify(R.string.appearance_launcher_unsupported)
                        }
                    })
            }
            Text(stringResource(R.string.appearance_shortcut_summary), Modifier.padding(14.dp),
                style = MaterialTheme.typography.bodySmall)
        } }
    }
}

@Composable
private fun AppearancePage(
    @StringRes title: Int,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    overlay: @Composable () -> Unit = {},
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    val navigator = LocalNavigator.current
    AppearanceMaterialColors {
        Scaffold(topBar = {
            TopAppBar(title = { Text(appearanceLabel(title)) },
                navigationIcon = { IconButton(onClick = { navigator.pop() }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(android.R.string.cancel))
                } }, actions = actions)
        }, contentWindowInsets = WindowInsets.safeDrawing) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        }
        overlay()
    }
}
