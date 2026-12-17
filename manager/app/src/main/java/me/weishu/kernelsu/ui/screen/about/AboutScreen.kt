package me.weishu.kernelsu.ui.screen.about

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.dropUnlessResumed
import me.weishu.kernelsu.BuildConfig
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.util.toManagerDisplayVersion

@Composable
fun AboutScreen() {
    val navigator = LocalNavigator.current
    val uriHandler = LocalUriHandler.current
    val upstreamVersion = stringResource(R.string.about_kernelsu_base_version, BuildConfig.KERNELSU_BASE_VERSION)
    val state = AboutUiState(
        title = appearanceLabel(R.string.about),
        appName = stringResource(R.string.app_name),
        versionText = "${BuildConfig.VERSION_NAME.toManagerDisplayVersion()}\n$upstreamVersion",
        links = listOf(LinkInfo(
            stringResource(R.string.about_source_code, "GitHub"),
            "https://github.com/WLLT2233/TingSU",
        )),
    )
    val actions = AboutScreenActions(
        onBack = dropUnlessResumed { navigator.pop() },
        onOpenLink = uriHandler::openUri,
    )

    when (LocalUiStyle.current) {
        UiStyle.Coui -> AboutScreenCoui(state, actions)
        UiStyle.Miuix -> AboutScreenMiuix(state, actions)
        UiStyle.Material -> AboutScreenMaterial(state, actions)
    }
}
