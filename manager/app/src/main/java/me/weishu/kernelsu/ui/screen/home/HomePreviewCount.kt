package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.R
import io.github.suqi8.coui.kmp.basic.Text as CouiText
import io.github.suqi8.coui.kmp.theme.COUITheme
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.screen.appearance.AppearanceCopy
import me.weishu.kernelsu.ui.screen.appearance.AppearancePanel
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun HomePreviewCount(count: Int?, onOpenModules: (() -> Unit)? = null) {
    AppearancePanel(Modifier.fillMaxWidth(), onClick = onOpenModules) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val number = count?.toString() ?: "—"
            when (LocalUiStyle.current) {
                UiStyle.Coui -> CouiText(number, style = COUITheme.textStyles.headlineM)
                UiStyle.Miuix -> MiuixText(number, style = MiuixTheme.textStyles.title2)
                UiStyle.Material -> Text(number, style = MaterialTheme.typography.headlineSmall)
            }
            AppearanceCopy(if (count == null) stringResource(R.string.home_preview_module_count_unknown)
                else appearanceLabel(R.string.home_preview_module_count))
            if (onOpenModules != null) AppearanceCopy(stringResource(R.string.home_open_modules), title = true)
        }
    }
}
