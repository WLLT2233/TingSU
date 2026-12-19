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
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.builtin.BuiltinExtensions
import me.weishu.kernelsu.data.builtin.SuiStatus
import me.weishu.kernelsu.data.builtin.ZygiskStatus
import me.weishu.kernelsu.data.builtin.SuiDisplay
import me.weishu.kernelsu.data.builtin.ZygiskDisplay
import me.weishu.kernelsu.data.builtin.display
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.screen.appearance.AppearanceAction
import me.weishu.kernelsu.ui.screen.appearance.AppearanceChoice
import me.weishu.kernelsu.ui.screen.appearance.AppearanceCopy
import me.weishu.kernelsu.ui.screen.appearance.AppearancePanel
import me.weishu.kernelsu.ui.screen.appearance.AppearancePage
import me.weishu.kernelsu.ui.screen.appearance.AppearanceToggle

@Composable
internal fun BuiltinExtensionsScreen() = AppearancePage(R.string.builtin_title) {
    item { BuiltinExtensionsContent(nyaDetails = false) }
}

@Composable
internal fun NyaZygiskScreen() = AppearancePage(R.string.builtin_zygisk) {
    item { BuiltinExtensionsContent(nyaDetails = true) }
}

@Composable
private fun BuiltinExtensionsContent(nyaDetails: Boolean) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    var zygisk by remember { mutableStateOf<ZygiskStatus?>(null) }
    var sui by remember { mutableStateOf<SuiStatus?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var zygiskError by remember { mutableStateOf<String?>(null) }
    var suiError by remember { mutableStateOf<String?>(null) }
    var querying by remember { mutableStateOf(true) }

    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }

    fun runAction(action: suspend () -> Unit) {
        if (busy || querying) return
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

    LaunchedEffect(refresh, busy) {
        if (busy) return@LaunchedEffect
        querying = true
        zygiskError = null
        suiError = null
        zygisk = null
        sui = null
        try {
            coroutineScope {
                val zygiskQuery = async { queryStatus { BuiltinExtensions.zygiskStatus() } }
                val suiQuery = if (nyaDetails) null else async { queryStatus { BuiltinExtensions.suiStatus() } }
                zygiskQuery.await().onSuccess { zygisk = it }.onFailure { zygiskError = it.localizedMessage ?: it.javaClass.simpleName }
                suiQuery?.await()?.onSuccess { sui = it }?.onFailure { suiError = it.localizedMessage ?: it.javaClass.simpleName }
            }
        } finally {
            querying = false
        }
    }

    val zygiskStatus = zygisk
    val suiStatus = sui
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppearancePanel(Modifier.fillMaxWidth()) {
            val zygiskSummary = when {
                busy -> stringResource(R.string.builtin_working)
                zygiskError != null -> stringResource(R.string.builtin_status_error, zygiskError.orEmpty())
                zygiskStatus == null -> stringResource(R.string.builtin_loading)
                else -> when (zygiskStatus.display()) {
                    ZygiskDisplay.External -> stringResource(
                        R.string.builtin_zygisk_standalone,
                        zygiskStatus.externalProviders.joinToString().ifEmpty { zygiskStatus.standaloneProvider.orEmpty() },
                    )
                    ZygiskDisplay.Off -> stringResource(R.string.builtin_zygisk_off)
                    ZygiskDisplay.Stopping -> stringResource(R.string.builtin_zygisk_stopping)
                    ZygiskDisplay.Starting -> stringResource(R.string.builtin_zygisk_starting)
                    ZygiskDisplay.Running -> stringResource(R.string.builtin_zygisk_running, zygiskStatus.version)
                    ZygiskDisplay.Unverified -> stringResource(R.string.builtin_zygisk_unverified)
                }
            }
            if (nyaDetails) {
                AppearanceToggle(
                    title = stringResource(R.string.builtin_zygisk_enabled),
                    summary = zygiskSummary,
                    checked = zygiskStatus?.enabled == true,
                    enabled = !busy && !querying && zygiskStatus != null &&
                        (zygiskStatus.enabled || zygiskStatus.display() != ZygiskDisplay.External),
                    onChange = { runAction { BuiltinExtensions.setZygisk(it) } },
                )
                FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppearanceAction(stringResource(R.string.builtin_refresh), { refresh++ }, enabled = !busy && !querying)
                    AppearanceAction(
                        stringResource(R.string.builtin_zygisk_retry),
                        { runAction { BuiltinExtensions.rearmZygisk() } },
                        enabled = !busy && !querying && zygiskStatus?.active == true,
                    )
                }
            } else {
                AppearanceChoice(
                    title = stringResource(R.string.builtin_zygisk),
                    summary = zygiskSummary,
                    onClick = { navigator.push(Route.NyaZygisk) },
                )
            }
        }
        if (nyaDetails) {
            NyaZygiskDiagnostics(zygiskStatus)
            message?.let { AppearanceCopy(it, Modifier.padding(horizontal = 16.dp)) }
            return@Column
        }
        AppearancePanel(Modifier.fillMaxWidth()) {
            val suiSummary = when {
                busy -> stringResource(R.string.builtin_working)
                suiError != null -> stringResource(R.string.builtin_status_error, suiError.orEmpty())
                suiStatus == null -> stringResource(R.string.builtin_loading)
                else -> when (suiStatus.display()) {
                    SuiDisplay.Running -> stringResource(R.string.builtin_sui_running, suiStatus.payloadVersion)
                    SuiDisplay.Unverified -> stringResource(R.string.builtin_sui_unverified)
                    SuiDisplay.Pending -> stringResource(
                        if (suiStatus.reason == "payload_update_pending") {
                            R.string.builtin_sui_update_pending
                        } else {
                            R.string.builtin_sui_pending
                        },
                    )
                    SuiDisplay.Disabled -> stringResource(R.string.builtin_sui_disabled)
                    SuiDisplay.NotInstalled -> stringResource(R.string.builtin_sui_off)
                    SuiDisplay.Error -> stringResource(
                        R.string.builtin_sui_unavailable,
                        listOf(suiStatus.reason.ifEmpty { suiStatus.state }, suiStatus.conflicts.joinToString())
                            .filter { it.isNotEmpty() }.joinToString(" · "),
                    )
                }
            }
            AppearanceToggle(
                title = stringResource(R.string.builtin_sui),
                summary = suiSummary,
                checked = suiStatus?.enabled == true,
                enabled = !busy && !querying && suiStatus != null,
                onChange = { runAction { BuiltinExtensions.setSui(it) } },
            )
            FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppearanceAction(
                    stringResource(R.string.builtin_sui_repair),
                    { runAction { BuiltinExtensions.repairSui() } },
                    enabled = !busy && !querying && suiStatus != null && suiStatus.conflicts.isEmpty(),
                )
                AppearanceAction(
                    stringResource(R.string.builtin_refresh),
                    { refresh++ },
                    enabled = !busy && !querying,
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

@Composable
private fun NyaZygiskDiagnostics(status: ZygiskStatus?) {
    val inset = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    AppearancePanel(Modifier.fillMaxWidth()) {
        AppearanceCopy(stringResource(R.string.builtin_zygisk_runtime), inset, title = true)
        if (status != null) {
            val unknown = stringResource(R.string.builtin_zygisk_unknown)
            AppearanceCopy(stringResource(R.string.builtin_zygisk_version, status.version.ifBlank { unknown }), inset)
            AppearanceCopy(
                stringResource(
                    R.string.builtin_zygisk_monitor,
                    stringResource(if (status.monitorRunning) R.string.builtin_on else R.string.builtin_off),
                ),
                inset,
            )
            status.zygotes.toSortedMap().forEach { (key, value) ->
                val abi = key.removePrefix("zygote_").removeSuffix("_status")
                val state = stringResource(when (value) {
                    "injected" -> R.string.builtin_zygisk_injected
                    "not_injected" -> R.string.builtin_zygisk_not_injected
                    else -> R.string.builtin_zygisk_unknown
                })
                AppearanceCopy(stringResource(R.string.builtin_zygisk_abi, abi, state), inset)
            }
        }
    }
    AppearancePanel(Modifier.fillMaxWidth()) {
        AppearanceCopy(stringResource(R.string.builtin_zygisk_modules), inset, title = true)
        AppearanceCopy(stringResource(R.string.builtin_zygisk_modules_hint), inset)
        if (status != null) {
            if (status.modulesByAbi.isEmpty()) {
                AppearanceCopy(stringResource(R.string.builtin_zygisk_modules_unavailable), inset)
            }
            status.modulesByAbi.forEach { (abi, modules) ->
                val empty = stringResource(R.string.builtin_zygisk_modules_empty)
                AppearanceCopy(stringResource(R.string.builtin_zygisk_abi, abi, modules.joinToString().ifEmpty { empty }), inset)
            }
        }
    }
}

private suspend fun <T> queryStatus(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}
