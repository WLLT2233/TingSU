package me.weishu.kernelsu.ui.component.rebootlistpopup

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.suqi8.coui.kmp.window.WindowDialog
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.KsuIsValid
import me.weishu.kernelsu.ui.screen.appearance.AppearanceChoice
import me.weishu.kernelsu.ui.screen.appearance.AppearanceIconButton

@Composable
internal fun RebootListPopupCoui() {
    KsuIsValid {
        var show by rememberSaveable { mutableStateOf(false) }
        val onReboot = rememberRebootAction()
        val title = stringResource(R.string.reboot)
        AppearanceIconButton(Icons.Rounded.PowerSettingsNew, title) { show = true }
        if (show) {
            WindowDialog(show = true, title = title, onDismissRequest = { show = false }) {
                getRebootListOption().forEach { option ->
                    AppearanceChoice(stringResource(option.labelRes), onClick = {
                        show = false
                        onReboot(option.reason)
                    })
                }
            }
        }
    }
}
