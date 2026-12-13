package me.weishu.kernelsu.ui.screen.flash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.InfiniteProgressIndicator
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.window.WindowDialog
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.KeyEventBlocker
import me.weishu.kernelsu.ui.screen.appearance.AppearanceAction
import me.weishu.kernelsu.ui.screen.appearance.AppearanceChoice
import me.weishu.kernelsu.ui.screen.appearance.CouiPage

@Composable
internal fun FlashScreenCoui(state: FlashUiState, actions: FlashScreenActions) {
    val flashing = state.flashingStatus == FlashingStatus.FLASHING
    val title = stringResource(when (state.flashingStatus) {
        FlashingStatus.FLASHING -> R.string.flashing
        FlashingStatus.SUCCESS -> R.string.flash_success
        FlashingStatus.FAILED -> R.string.flash_failed
    })
    val scroll = rememberScrollState()
    var following by rememberSaveable { mutableStateOf(true) }
    var showLogOptions by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.text, scroll.maxValue, following) {
        if (following) scroll.scrollTo(scroll.maxValue)
    }
    val countdown = rememberJailbreakWarningCountdown(state.showJailbreakWarning)
    if (state.showJailbreakWarning) {
        WindowDialog(
            show = true, title = stringResource(android.R.string.dialog_alert_title),
            onDismissRequest = actions.onDismissJailbreakWarning,
        ) {
            KeyEventBlocker { it.key == Key.VolumeDown || it.key == Key.VolumeUp }
            Text(stringResource(R.string.jailbreak_flash_warning))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppearanceAction(stringResource(android.R.string.cancel), actions.onDismissJailbreakWarning)
                AppearanceAction(
                    if (countdown > 0) stringResource(R.string.jailbreak_flash_warning_countdown, countdown)
                    else stringResource(R.string.install_next), actions.onConfirmJailbreakWarning, countdown == 0,
                )
            }
        }
    }
    CouiPage(title, onBack = actions.onBack.takeUnless { flashing }, actions = {
        if (state.text.isNotEmpty()) {
            AppearanceAction(stringResource(R.string.save_log), { showLogOptions = true })
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            SelectionContainer(Modifier.weight(1f).verticalScroll(scroll)) {
                Text(state.text, fontFamily = FontFamily.Monospace, style = COUITheme.textStyles.bodyS)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (flashing || state.actionInProgress) InfiniteProgressIndicator()
                AppearanceAction(stringResource(if (following) R.string.flash_stop_auto_scroll else R.string.flash_auto_scroll),
                    { following = !following })
                if (!flashing) {
                    val reboot = state.flashingStatus == FlashingStatus.SUCCESS && state.showRebootAction
                    AppearanceAction(stringResource(if (reboot) state.rebootLabelRes else R.string.close),
                        if (reboot) actions.onReboot else actions.onClose, enabled = !state.actionInProgress)
                }
            }
        }
    }
    if (showLogOptions) {
        WindowDialog(show = true, title = stringResource(R.string.save_log), onDismissRequest = { showLogOptions = false }) {
            AppearanceChoice(stringResource(R.string.save_log), onClick = { showLogOptions = false; actions.onSaveLog() })
            AppearanceChoice(stringResource(R.string.flash_share_log), onClick = { showLogOptions = false; actions.onShareLog() })
        }
    }
}
