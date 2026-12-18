package me.weishu.kernelsu.ui.screen.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.ManagerUpdateChannel

@Composable
internal fun managerUpdateChannelLabels(): List<String> = ManagerUpdateChannel.entries.map {
    stringResource(when (it) {
        ManagerUpdateChannel.Release -> R.string.settings_update_channel_release
        ManagerUpdateChannel.Beta -> R.string.settings_update_channel_beta
    })
}
