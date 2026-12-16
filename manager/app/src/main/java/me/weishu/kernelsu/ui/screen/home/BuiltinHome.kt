package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.builtin.BuiltinExtensions
import me.weishu.kernelsu.data.builtin.SuiStatus
import me.weishu.kernelsu.data.builtin.ZygiskStatus
import me.weishu.kernelsu.ui.screen.appearance.AppearanceAction
import me.weishu.kernelsu.ui.screen.appearance.AppearanceCopy
import me.weishu.kernelsu.ui.screen.appearance.AppearancePanel
import me.weishu.kernelsu.ui.screen.appearance.AppearanceToggle

internal enum class HomeServiceMode { Su, Bridge, Builtin }

@Composable
internal fun HomeServiceSwitch(mode: HomeServiceMode, onChange: (HomeServiceMode) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppearanceAction(stringResource(R.string.tingbridge_su), { onChange(HomeServiceMode.Su) }, enabled = mode != HomeServiceMode.Su)
        AppearanceAction(stringResource(R.string.tingbridge_name), { onChange(HomeServiceMode.Bridge) }, enabled = mode != HomeServiceMode.Bridge)
        AppearanceAction(stringResource(R.string.builtin_title), { onChange(HomeServiceMode.Builtin) }, enabled = mode != HomeServiceMode.Builtin)
    }
}

@Composable
internal fun BuiltinHome() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var zygisk by remember { mutableStateOf<ZygiskStatus?>(null) }
    var sui by remember { mutableStateOf<SuiStatus?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    fun runAction(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = context.getString(R.string.builtin_error, e.localizedMessage ?: e.javaClass.simpleName)
            } finally {
                busy = false
                refresh++
            }
        }
    }

    LaunchedEffect(refresh) {
        try {
            zygisk = BuiltinExtensions.zygiskStatus()
            sui = BuiltinExtensions.suiStatus()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = context.getString(R.string.builtin_error, e.localizedMessage ?: e.javaClass.simpleName)
        }
    }

    val zygiskStatus = zygisk
    val suiStatus = sui
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppearancePanel(Modifier.fillMaxWidth()) {
            val zygiskSummary = when {
                busy -> stringResource(R.string.builtin_working)
                zygiskStatus == null -> stringResource(R.string.builtin_loading)
                zygiskStatus.standaloneProvider != null -> stringResource(R.string.builtin_zygisk_standalone, zygiskStatus.standaloneProvider)
                !zygiskStatus.enabled -> stringResource(R.string.builtin_zygisk_off)
                zygiskStatus.monitorRunning -> stringResource(R.string.builtin_zygisk_running, zygiskStatus.version)
                else -> stringResource(R.string.builtin_zygisk_pending, zygiskStatus.version)
            }
            AppearanceToggle(
                title = stringResource(R.string.builtin_zygisk),
                summary = zygiskSummary,
                checked = zygiskStatus?.enabled == true,
                enabled = !busy && zygiskStatus != null && zygiskStatus.standaloneProvider == null,
                onChange = { runAction { BuiltinExtensions.setZygisk(it) } },
            )
        }
        AppearancePanel(Modifier.fillMaxWidth()) {
            val suiSummary = when {
                busy -> stringResource(R.string.builtin_working)
                suiStatus == null -> stringResource(R.string.builtin_loading)
                !suiStatus.enabled && !suiStatus.installed -> stringResource(R.string.builtin_sui_off)
                !suiStatus.enabled -> stringResource(R.string.builtin_sui_disabled)
                suiStatus.state == "enabled" || suiStatus.state == "enabled_external_unverified" ->
                    stringResource(R.string.builtin_sui_running, suiStatus.payloadVersion)
                suiStatus.state == "enabled_pending_reboot" -> stringResource(R.string.builtin_sui_pending)
                else -> stringResource(R.string.builtin_sui_unavailable, suiStatus.reason.ifEmpty { suiStatus.state })
            }
            AppearanceToggle(
                title = stringResource(R.string.builtin_sui),
                summary = suiSummary,
                checked = suiStatus?.enabled == true,
                enabled = !busy && suiStatus != null,
                onChange = { runAction { BuiltinExtensions.setSui(it) } },
            )
            FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppearanceAction(
                    stringResource(R.string.builtin_sui_repair),
                    { runAction { BuiltinExtensions.repairSui() } },
                    enabled = !busy && suiStatus != null,
                )
                AppearanceAction(
                    stringResource(R.string.builtin_refresh),
                    { refresh++ },
                    enabled = !busy,
                )
            }
            if (suiStatus != null) {
                AppearanceCopy(
                    stringResource(
                        R.string.builtin_sui_zygisk,
                        if (suiStatus.zygiskEnabled) stringResource(R.string.builtin_on) else stringResource(R.string.builtin_off),
                        if (suiStatus.daemonHealthy) stringResource(R.string.builtin_on) else stringResource(R.string.builtin_off),
                    ),
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }
        message?.let { AppearanceCopy(it, Modifier.padding(horizontal = 16.dp)) }
    }
}
