package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.screen.appearance.AppearanceMaterialColors
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel

@Composable
internal fun HomePreviewCount(count: Int?) {
    AppearanceMaterialColors {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text(count?.toString() ?: "—", style = MaterialTheme.typography.headlineSmall)
                Text(if (count == null) stringResource(R.string.home_preview_module_count_unknown)
                    else appearanceLabel(R.string.home_preview_module_count))
            }
        }
    }
}
