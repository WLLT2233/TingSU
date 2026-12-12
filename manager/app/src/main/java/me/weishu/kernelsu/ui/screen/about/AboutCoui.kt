package me.weishu.kernelsu.ui.screen.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.theme.COUITheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.screen.appearance.AppearanceChoice
import me.weishu.kernelsu.ui.screen.appearance.AppearancePage
import me.weishu.kernelsu.ui.screen.appearance.AppearancePanel

@Composable
internal fun AboutScreenCoui(state: AboutUiState, actions: AboutScreenActions) {
    AppearancePage(R.string.about, onBack = actions.onBack) {
        item {
            AppearancePanel(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Image(
                        painterResource(R.drawable.ic_launcher_foreground), null,
                        Modifier.size(88.dp).clip(RoundedCornerShape(22.dp))
                            .background(colorResource(R.color.ic_launcher_background)),
                    )
                    Text(state.appName, style = COUITheme.textStyles.bodyL)
                    Text(state.versionText, style = COUITheme.textStyles.bodyS, textAlign = TextAlign.Center)
                }
            }
        }
        item {
            AppearancePanel(Modifier.fillMaxWidth()) {
                state.links.forEach { link ->
                    AppearanceChoice(link.fullText, onClick = { actions.onOpenLink(link.url) })
                }
            }
        }
    }
}
