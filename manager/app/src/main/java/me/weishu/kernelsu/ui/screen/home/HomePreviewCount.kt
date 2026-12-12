package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.screen.appearance.AppearanceMaterialColors
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel

@Composable
internal fun HomePreviewCount(count: Int?, onOpenAppearance: () -> Unit) {
    AppearanceMaterialColors {
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(count?.toString() ?: "—", style = MaterialTheme.typography.headlineSmall)
                    Text(if (count == null) stringResource(R.string.home_preview_module_count_unknown)
                        else appearanceLabel(R.string.home_preview_module_count))
                }
                TextButton(onClick = onOpenAppearance) { Text(appearanceLabel(R.string.settings_theme)) }
            }
        }
    }
}
