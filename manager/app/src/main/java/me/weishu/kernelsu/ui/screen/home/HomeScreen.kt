package me.weishu.kernelsu.ui.screen.home

import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.magica.MagicaService
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.component.dialog.rememberLoadingDialog
import me.weishu.kernelsu.ui.navigation3.Navigator
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.screen.appearance.AppearanceIconButton
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel
import me.weishu.kernelsu.ui.viewmodel.HomeViewModel
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun HomePager(
    navigator: Navigator,
    bottomInnerPadding: Dp,
    isCurrentPage: Boolean = true,
    viewModel: HomeViewModel,
    onOpenModules: (() -> Unit)? = null,
    onOpenSuperUsers: (() -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val loadingDialog = rememberLoadingDialog()
    val scope = rememberCoroutineScope()
    val serviceMode by viewModel.serviceMode.collectAsStateWithLifecycle()
    val modeState = rememberSaveableStateHolder()
    if (isCurrentPage) {
        LifecycleResumeEffect(viewModel) {
            viewModel.refresh()
            onPauseOrDispose { }
        }
    }

    val actions = HomeActions(
        onInstallClick = { navigator.push(Route.Install) },
        onOpenUrl = uriHandler::openUri,
        onOpenModules = onOpenModules,
        onOpenSuperUsers = onOpenSuperUsers,
        onJailbreakClick = {
            loadingDialog.showLoading()
            context.startService(Intent(context, MagicaService::class.java))
            // Manager will be force-stopped and restarted by late-load on success.
            // If that doesn't happen within timeout, jailbreak likely failed.
            scope.launch(Dispatchers.IO) {
                delay(30_000.milliseconds)
                withContext(Dispatchers.Main) {
                    loadingDialog.hide()
                    Toast.makeText(context, R.string.jailbreak_timeout, Toast.LENGTH_LONG).show()
                }
            }
        },
    )

    CompositionLocalProvider(LocalHomePageActive provides isCurrentPage) {
        val pageTitle = if (serviceMode == HomeServiceMode.Bridge) stringResource(R.string.home_shizuku)
            else appearanceLabel(R.string.app_name)
        val switchMode: @Composable () -> Unit = {
            AppearanceIconButton(
                Icons.Rounded.SwapHoriz,
                stringResource(if (serviceMode == HomeServiceMode.Su) R.string.home_switch_to_shizuku else R.string.home_switch_to_su),
                viewModel::switchServiceMode,
            )
        }
        val dashboard: @Composable (Dp) -> Unit = { viewportHeight ->
            when (serviceMode) {
                HomeServiceMode.Bridge -> TingBridgeHome(uiState, actions)
                HomeServiceMode.Su -> HomeDashboard(uiState, actions, Modifier.padding(top = 8.dp),
                    canvasHeight = (viewportHeight - bottomInnerPadding - 56.dp).coerceAtLeast(120.dp))
            }
        }
        modeState.SaveableStateProvider(serviceMode.name) {
            when (LocalUiStyle.current) {
                UiStyle.Coui -> HomePagerCoui(bottomInnerPadding, pageTitle, switchMode, dashboard)
                UiStyle.Miuix -> HomePagerMiuix(bottomInnerPadding, pageTitle, switchMode, dashboard)
                UiStyle.Material -> HomePagerMaterial(bottomInnerPadding, pageTitle, switchMode, dashboard)
            }
        }
    }
}
