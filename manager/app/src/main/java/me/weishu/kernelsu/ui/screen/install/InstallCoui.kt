package me.weishu.kernelsu.ui.screen.install

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.dialog.rememberConfirmDialog
import me.weishu.kernelsu.ui.screen.appearance.AppearanceAction
import me.weishu.kernelsu.ui.screen.appearance.AppearanceChoice
import me.weishu.kernelsu.ui.screen.appearance.AppearancePanel
import me.weishu.kernelsu.ui.screen.appearance.AppearanceToggle
import me.weishu.kernelsu.ui.screen.appearance.CouiChoicePreference
import me.weishu.kernelsu.ui.screen.appearance.CouiPage
import me.weishu.kernelsu.ui.screen.appearance.couiPageScroll
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel
import me.weishu.kernelsu.ui.util.LkmSelection

@Composable
internal fun InstallScreenCoui(state: InstallUiState, actions: InstallScreenActions) {
    val inactiveSlotDialog = rememberConfirmDialog(onConfirm = {
        actions.onSelectMethod(InstallMethod.DirectInstallToInactiveSlot)
    })
    val warningTitle = stringResource(android.R.string.dialog_alert_title)
    val warningBody = stringResource(R.string.install_inactive_slot_warning)
    CouiPage(appearanceLabel(R.string.install), onBack = actions.onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).navigationBarsPadding()
                .couiPageScroll().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppearancePanel(Modifier.fillMaxWidth()) {
                state.installMethodOptions.forEach { method ->
                    val selected = method.javaClass == state.installMethod?.javaClass
                    AppearanceToggle(stringResource(method.label), selected, {
                        when (method) {
                            is InstallMethod.SelectFile -> actions.onSelectBootImage()
                            is InstallMethod.DownloadFile -> actions.onDownloadFile()
                            is InstallMethod.DirectInstall -> actions.onSelectMethod(method)
                            is InstallMethod.DirectInstallToInactiveSlot -> inactiveSlotDialog.showConfirm(warningTitle, warningBody)
                        }
                    }, summary = method.summary)
                }
            }
            AppearancePanel(Modifier.fillMaxWidth()) {
                val remote = state.installMethod is InstallMethod.DownloadFile
                val partitions = if (remote) state.remoteDisplayPartitions else state.displayPartitions
                if (partitions.isNotEmpty()) {
                    CouiChoicePreference(
                        title = stringResource(R.string.install_select_partition),
                        summary = state.slotSuffix.takeIf { !remote && it.isNotBlank() },
                        items = partitions,
                        selectedIndex = if (remote) state.remotePartitionSelectionIndex else state.partitionSelectionIndex,
                        onSelect = actions.onSelectPartition,
                        enabled = state.canSelectPartition,
                    )
                }
                val lkm = state.lkmSelection as? LkmSelection.LkmUri
                AppearanceChoice(
                    stringResource(R.string.install_upload_lkm_file),
                    summary = lkm?.let { stringResource(R.string.selected_lkm, it.uri.lastPathSegment.orEmpty()) },
                    onClick = actions.onUploadLkm,
                )
                if (lkm != null) AppearanceAction(stringResource(android.R.string.cancel), actions.onClearLkm)
                if (state.canForceBackup) AppearanceToggle(
                    stringResource(R.string.install_force_backup), state.forceBackup, actions.onSelectForceBackup,
                    stringResource(R.string.install_force_backup_summary),
                )
            }
            AppearancePanel(Modifier.fillMaxWidth()) {
                AppearanceToggle(stringResource(R.string.advanced_options), state.advancedOptionsShown,
                    { actions.onAdvancedOptionsClicked() })
                if (state.advancedOptionsShown) {
                    AppearanceToggle(stringResource(R.string.allow_shell), state.allowShell, actions.onSelectAllowShell,
                        stringResource(R.string.allow_shell_summary))
                    AppearanceToggle(stringResource(R.string.enable_adb), state.enableAdb, actions.onSelectEnableAdb,
                        stringResource(R.string.enable_adb_summary))
                }
            }
            AppearanceAction(stringResource(R.string.install_next), actions.onNext, state.installMethod != null)
        }
    }
}
