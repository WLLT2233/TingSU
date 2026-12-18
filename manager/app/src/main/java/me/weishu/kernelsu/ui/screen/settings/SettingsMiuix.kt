package me.weishu.kernelsu.ui.screen.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.ManagerUpdateChannel
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.screen.appearance.AppearancePanel
import me.weishu.kernelsu.ui.screen.appearance.AppearanceChoice
import me.weishu.kernelsu.ui.screen.appearance.AppearanceToggle
import me.weishu.kernelsu.ui.screen.appearance.CouiChoicePreference
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar as CouiTopAppBar
import io.github.suqi8.coui.kmp.basic.Scaffold as CouiScaffold
import me.weishu.kernelsu.ui.component.KsuIsValid
import me.weishu.kernelsu.ui.component.bottombar.LocalRailCenterObstructionStart
import me.weishu.kernelsu.ui.component.bottombar.LocalRailTitleAlpha
import me.weishu.kernelsu.ui.component.bottombar.miuixPageHorizontalInsets
import me.weishu.kernelsu.ui.component.bottombar.miuixPageTopBarInsets
import me.weishu.kernelsu.ui.component.dialog.rememberLoadingDialog
import me.weishu.kernelsu.ui.component.miuix.SendLogDialog
import me.weishu.kernelsu.ui.component.uninstalldialog.UninstallDialog
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.util.LocalPageBackdrop
import me.weishu.kernelsu.ui.util.overScrollTopAppBar
import me.weishu.kernelsu.ui.util.rememberBlurBackdrop
import me.weishu.kernelsu.ui.util.shouldShowSplitPane
import me.weishu.kernelsu.ui.util.isLandscapeWindow
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import me.weishu.kernelsu.ui.screen.appearance.appPageColor
import me.weishu.kernelsu.ui.screen.appearance.appBackgroundColor
import me.weishu.kernelsu.ui.screen.appearance.wallpaperBarColor
import me.weishu.kernelsu.ui.screen.appearance.LocalWallpaperBackdrop
import me.weishu.kernelsu.ui.screen.appearance.wallpaperGlassTopAlpha
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * @author weishu
 * @date 2023/1/1.
 */
@Composable
fun SettingPagerMiuix(
    uiState: SettingsUiState,
    actions: SettingsScreenActions,
    bottomInnerPadding: Dp,
) {
    val isCoui = LocalUiStyle.current == UiStyle.Coui
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = !isCoui && LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val loadingDialog = rememberLoadingDialog()
    val showUninstallDialog = rememberSaveable { mutableStateOf(false) }
    val showSendLogDialog = rememberSaveable { mutableStateOf(false) }

    val body: @Composable (PaddingValues) -> Unit = { innerPadding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                modifier = Modifier
                    .focusRestorer()
                    .fillMaxHeight()
                    .then(if (isCoui) Modifier else Modifier.scrollEndHaptic()
                        .overScrollTopAppBar(scrollBehavior)
                        .nestedScroll(scrollBehavior.nestedScrollConnection))
                    .padding(horizontal = if (isCoui) 16.dp else 12.dp),
                contentPadding = innerPadding,
                overscrollEffect = null,
            ) {
                item {
                    AppearancePanel(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        SettingsSwitch(
                            title = appearanceLabel(R.string.settings_check_update),
                            summary = stringResource(id = R.string.settings_check_update_summary),
                            checked = uiState.checkUpdate,
                            onCheckedChange = actions.onSetCheckUpdate
                        )
                        SettingsDropdown(
                            title = stringResource(R.string.settings_update_channel),
                            summary = stringResource(R.string.settings_update_channel_summary),
                            items = managerUpdateChannelLabels(),
                            selectedIndex = uiState.managerUpdateChannel.ordinal,
                            onSelectedIndexChange = { index ->
                                actions.onSetManagerUpdateChannel(ManagerUpdateChannel.entries[index])
                            }
                        )
                        KsuIsValid {
                            SettingsSwitch(
                                title = appearanceLabel(R.string.settings_module_check_update),
                                summary = stringResource(id = R.string.settings_check_update_summary),
                                checked = uiState.checkModuleUpdate,
                                onCheckedChange = actions.onSetCheckModuleUpdate
                            )
                        }
                    }

                    AppearancePanel(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        SettingsDropdown(
                            title = appearanceLabel(R.string.settings_ui_mode),
                            summary = stringResource(id = R.string.settings_ui_mode_summary),
                            items = UiStyle.entries.map { it.label },
                            selectedIndex = UiStyle.fromValue(uiState.uiMode).ordinal,
                            onSelectedIndexChange = actions.onSetUiModeIndex
                        )
                        SettingsNavigation(
                            title = appearanceLabel(R.string.settings_theme),
                            summary = stringResource(id = R.string.settings_theme_summary),
                            onClick = actions.onOpenTheme
                        )
                    }

                    KsuIsValid {
                        AppearancePanel(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth(),
                        ) {
                            val profileTemplate = appearanceLabel(R.string.settings_profile_template)
                            SettingsNavigation(
                                title = profileTemplate,
                                summary = stringResource(id = R.string.settings_profile_template_summary),
                                onClick = actions.onOpenProfileTemplate
                            )
                        }
                    }

                    KsuIsValid {
                        AppearancePanel(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth(),
                        ) {
                            val suCompatModeItems = listOf(
                                stringResource(id = R.string.settings_mode_enable_by_default),
                                stringResource(id = R.string.settings_mode_disable_until_reboot),
                                stringResource(id = R.string.settings_mode_disable_always),
                            )

                            val suSummary = when (uiState.suCompatStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_sucompat_summary)
                            }
                            SettingsDropdown(
                                title = stringResource(id = R.string.settings_sucompat),
                                summary = suSummary,
                                items = suCompatModeItems,
                                enabled = uiState.suCompatStatus == "supported",
                                selectedIndex = uiState.suCompatMode,
                                onSelectedIndexChange = actions.onSetSuCompatMode
                            )

                            val umountSummary = when (uiState.kernelUmountStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_kernel_umount_summary)
                            }
                            SettingsSwitch(
                                title = stringResource(id = R.string.settings_kernel_umount),
                                summary = umountSummary,
                                enabled = uiState.kernelUmountStatus == "supported",
                                checked = uiState.isKernelUmountEnabled,
                                onCheckedChange = actions.onSetKernelUmountEnabled
                            )

                            val selinuxHideSummary = when (uiState.selinuxHideStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_selinux_hide_summary)
                            }
                            SettingsSwitch(
                                title = stringResource(id = R.string.settings_selinux_hide),
                                summary = selinuxHideSummary,
                                enabled = uiState.selinuxHideStatus == "supported",
                                checked = uiState.isSelinuxHideEnabled,
                                onCheckedChange = actions.onSetSelinuxHideEnabled
                            )

                            val sulogSummary = when (uiState.sulogStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_sulog_summary)
                            }
                            SettingsSwitch(
                                title = stringResource(id = R.string.settings_sulog),
                                summary = sulogSummary,
                                enabled = uiState.sulogStatus == "supported",
                                checked = uiState.isSulogEnabled,
                                onCheckedChange = actions.onSetSulogEnabled
                            )

                            val adbRootSummary = when (uiState.adbRootStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_adb_root_summary)
                            }
                            SettingsSwitch(
                                title = stringResource(id = R.string.settings_adb_root),
                                summary = adbRootSummary,
                                enabled = uiState.adbRootStatus == "supported",
                                checked = uiState.isAdbRootEnabled,
                                onCheckedChange = actions.onSetAdbRootEnabled
                            )

                            val shellSuAdbOnlySummary = when (uiState.shellSuAdbOnlyStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_shell_su_adb_only_summary)
                            }
                            SettingsSwitch(
                                title = stringResource(id = R.string.settings_shell_su_adb_only),
                                summary = shellSuAdbOnlySummary,
                                enabled = uiState.shellSuAdbOnlyStatus == "supported",
                                checked = uiState.isShellSuAdbOnlyEnabled,
                                onCheckedChange = actions.onSetShellSuAdbOnlyEnabled
                            )
                            SettingsSwitch(
                                title = stringResource(id = R.string.settings_soft_reboot),
                                summary = stringResource(id = R.string.settings_soft_reboot_summary),
                                enabled = !uiState.isLateLoadMode,
                                checked = uiState.isLateLoadMode || uiState.useSoftReboot,
                                onCheckedChange = actions.onSetUseSoftReboot
                            )
                        }

                        AppearancePanel(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth(),
                        ) {
                            SettingsSwitch(
                                title = stringResource(id = R.string.settings_umount_modules_default),
                                summary = stringResource(id = R.string.settings_umount_modules_default_summary),
                                checked = uiState.isDefaultUmountModules,
                                onCheckedChange = actions.onSetDefaultUmountModules
                            )

                            SettingsSwitch(
                                title = stringResource(id = R.string.enable_web_debugging),
                                summary = stringResource(id = R.string.enable_web_debugging_summary),
                                checked = uiState.enableWebDebugging,
                                onCheckedChange = actions.onSetEnableWebDebugging
                            )
                            SettingsSwitch(
                                title = stringResource(id = R.string.settings_auto_jailbreak),
                                summary = stringResource(id = R.string.settings_auto_jailbreak_summary),
                                enabled = uiState.isLateLoadMode,
                                checked = uiState.autoJailbreak,
                                onCheckedChange = actions.onSetAutoJailbreak
                            )
                        }
                    }

                    if (uiState.isLkmMode) {
                        AppearancePanel(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth(),
                        ) {
                            val uninstall = stringResource(id = R.string.settings_uninstall)
                            SettingsNavigation(
                                title = uninstall,
                                enabled = !uiState.isLateLoadMode,
                                onClick = { showUninstallDialog.value = true },
                            )
                            UninstallDialog(
                                show = showUninstallDialog.value,
                                onDismissRequest = { showUninstallDialog.value = false }
                            )
                        }
                    }

                    AppearancePanel(
                        modifier = Modifier
                            .padding(vertical = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        SettingsNavigation(
                            title = stringResource(id = R.string.send_log),
                            onClick = { showSendLogDialog.value = true },
                        )
                        SendLogDialog(
                            show = showSendLogDialog.value,
                            onDismissRequest = { showSendLogDialog.value = false },
                            loadingDialog = loadingDialog
                        )
                        SettingsNavigation(title = stringResource(R.string.file_workspace_title), onClick = actions.onOpenFiles)
                        SettingsNavigation(title = stringResource(R.string.builtin_title), onClick = actions.onOpenBuiltinExtensions)
                        val about = appearanceLabel(R.string.about)
                        SettingsNavigation(
                            title = about,
                            onClick = actions.onOpenAbout,
                        )
                    }
                    Spacer(Modifier.height(bottomInnerPadding))
                }
            }
        }
    }
    if (isCoui) {
        CouiScaffold(
            containerColor = appPageColor(),
            topBar = { CouiTopAppBar(title = appearanceLabel(R.string.settings), color = wallpaperBarColor(appBackgroundColor())) },
            contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            content = body,
        )
    } else {
        Scaffold(
            containerColor = appPageColor(),
            topBar = {
                GlassTopAppBar(
                    expandable = !isLandscapeWindow() && !shouldShowSplitPane(),
                    titleAlpha = LocalRailTitleAlpha.current,
                    centerObstructionStart = LocalRailCenterObstructionStart.current(),
                    contentModifier = Modifier.miuixPageTopBarInsets(),
                    defaultWindowInsetsPadding = false,
                    backdrop = LocalWallpaperBackdrop.current ?: backdrop,
                    backgroundAlpha = wallpaperGlassTopAlpha(),
                    progressiveBlur = true,
                    title = appearanceLabel(R.string.settings),
                    scrollBehavior = scrollBehavior,
                )
            },
            popupHost = {},
            contentWindowInsets = miuixPageHorizontalInsets(),
            content = body,
        )
    }
}

@Composable
private fun SettingsSwitch(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) = AppearanceToggle(title, checked, onCheckedChange, summary, enabled)

@Composable
private fun SettingsNavigation(
    title: String,
    summary: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    if (LocalUiStyle.current == UiStyle.Coui) AppearanceChoice(title, summary, enabled = enabled, onClick = onClick)
    else ArrowPreference(title = title, summary = summary, enabled = enabled, onClick = onClick)
}

@Composable
private fun SettingsDropdown(
    title: String, summary: String, items: List<String>, selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit, enabled: Boolean = true,
) {
    if (LocalUiStyle.current == UiStyle.Coui) {
        CouiChoicePreference(title, summary, items, selectedIndex, onSelectedIndexChange, enabled)
    } else {
        GlassDropdownPreference(
            backdrop = LocalPageBackdrop.current, title = title, summary = summary, items = items,
            selectedIndex = selectedIndex, onSelectedIndexChange = onSelectedIndexChange, enabled = enabled,
        )
    }
}
