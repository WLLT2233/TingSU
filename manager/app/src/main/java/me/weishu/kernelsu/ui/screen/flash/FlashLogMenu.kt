package me.weishu.kernelsu.ui.screen.flash

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import me.weishu.kernelsu.R

@Composable
internal fun FlashLogMenu(
    enabled: Boolean,
    actions: FlashScreenActions,
    anchor: @Composable (onClick: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        anchor { if (enabled) expanded = true }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.flash_share_log)) }, onClick = {
                expanded = false
                actions.onShareLog()
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.save_log)) }, onClick = {
                expanded = false
                actions.onSaveLog()
            })
        }
    }
}
