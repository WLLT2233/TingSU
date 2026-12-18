package me.weishu.kernelsu.ui.screen.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.suqi8.coui.kmp.basic.TextField as CouiTextField
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.tingbridge.TingBridge
import me.weishu.kernelsu.tingbridge.TingBridgeClient
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.screen.appearance.AppearanceAction
import me.weishu.kernelsu.ui.screen.appearance.AppearanceChoice
import me.weishu.kernelsu.ui.screen.appearance.AppearanceCopy
import me.weishu.kernelsu.ui.screen.appearance.AppearanceDialog
import me.weishu.kernelsu.ui.screen.appearance.AppearancePanel
import me.weishu.kernelsu.ui.screen.appearance.AppearanceToggle
import me.weishu.kernelsu.ui.screen.appearance.currentAppearance
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.util.isLandscapeWindow
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField

private enum class BridgeDialog { Start, Wireless, Usb }

@Composable
internal fun TingBridgeHome(state: HomeUiState, actions: HomeActions) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val uid by TingBridge.runningUid.collectAsStateWithLifecycle()
    val identity = stringResource(if (uid == 0) R.string.tingbridge_root else R.string.tingbridge_adb)
    var dialog by remember { mutableStateOf<BridgeDialog?>(null) }
    var pendingClient by remember(uid) { mutableStateOf<TingBridgeClient?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var clients by remember(uid) { mutableStateOf<List<TingBridgeClient>>(emptyList()) }
    var loaded by remember(uid) { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }

    fun runAction(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            try {
                action()
            } catch (_: TimeoutCancellationException) {
                message = context.getString(R.string.tingbridge_wait_timeout)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = context.getString(R.string.tingbridge_error, e.localizedMessage ?: e.javaClass.simpleName)
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(uid, refresh) {
        if (uid != null) {
            try {
                clients = TingBridge.clients(context)
                loaded = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = context.getString(R.string.tingbridge_error, e.localizedMessage ?: e.javaClass.simpleName)
            }
        }
    }

    val prefs = currentAppearance()
    val spacing = if (prefs.compactHome) 6.dp else 12.dp
    val statusSummary = when {
        busy -> stringResource(R.string.tingbridge_working)
        uid != null -> stringResource(R.string.tingbridge_active, identity)
        !TingBridge.isOwner -> stringResource(R.string.tingbridge_owner_only)
        else -> stringResource(R.string.tingbridge_start_hint)
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(spacing)) {
        DashboardTitle(!isLandscapeWindow(), prefs.homeTitleImage, stringResource(R.string.home_shizuku))
        HomeStatusHero(
            state,
            updates = homeUpdateNotices(state, actions, prefs.hideNotices, includeKernel = false),
            layout = prefs.homeLayout,
            bridge = BridgeHomeStatus(
                running = uid != null,
                title = stringResource(if (uid != null) R.string.home_working else R.string.tingbridge_off),
                description = statusSummary,
                identity = identity.takeIf { uid != null },
                onStart = if (TingBridge.isOwner && !busy && uid == null) ({ dialog = BridgeDialog.Start }) else null,
            ),
        )
        AppearanceAction(stringResource(R.string.file_workspace_title), { navigator.push(Route.FileWorkspace()) })
        AppearancePanel(Modifier.fillMaxWidth()) {
            AppearanceToggle(
                title = stringResource(R.string.tingbridge_status),
                summary = when {
                    !TingBridge.isOwner -> stringResource(R.string.tingbridge_owner_only)
                    busy -> stringResource(R.string.tingbridge_working)
                    uid == null -> stringResource(R.string.tingbridge_off)
                    else -> stringResource(R.string.tingbridge_active, identity)
                },
                checked = uid != null,
                enabled = TingBridge.isOwner && !busy,
                onChange = { if (it) dialog = BridgeDialog.Start else runAction { TingBridge.stop() } },
            )
            message?.let { AppearanceCopy(it, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
        }
        val activeUid = uid
        if (activeUid != null) {
            AppearancePanel(Modifier.fillMaxWidth()) {
                AppearanceChoice(
                    title = stringResource(R.string.tingbridge_apps),
                    summary = stringResource(R.string.tingbridge_refresh),
                    onClick = { refresh++ },
                )
                if (loaded && clients.isEmpty()) {
                    AppearanceCopy(stringResource(R.string.tingbridge_apps_empty), Modifier.padding(16.dp))
                }
                for (client in clients) {
                    AppearanceToggle(
                        title = client.label,
                        summary = client.packageName,
                        checked = client.allowed,
                        enabled = !busy,
                        onChange = { allowed ->
                            if (allowed) pendingClient = client
                            else runAction {
                                TingBridge.setAllowed(client, activeUid, false)
                                refresh++
                            }
                        },
                    )
                }
            }
            pendingClient?.let { client ->
                AppearanceDialog(
                    title = stringResource(R.string.tingbridge_permission_title),
                    onDismiss = { pendingClient = null },
                    confirmLabel = stringResource(R.string.tingbridge_allow),
                    cancelLabel = stringResource(R.string.tingbridge_deny),
                    onConfirm = {
                        pendingClient = null
                        runAction {
                            TingBridge.setAllowed(client, activeUid, true)
                            refresh++
                        }
                    },
                ) {
                    AppearanceCopy(stringResource(R.string.tingbridge_permission_message, client.label, client.packageName, identity))
                }
            }
        }
        DashboardInformation(state.systemInfo, prefs.homeDisplay, spacing)
    }

    when (dialog) {
        BridgeDialog.Start -> AppearanceDialog(
            title = stringResource(R.string.tingbridge_start),
            onDismiss = { dialog = null },
            confirmLabel = stringResource(R.string.tingbridge_close),
            onConfirm = { dialog = null },
        ) {
            AppearanceChoice(stringResource(R.string.tingbridge_start_root), enabled = state.isRootAvailable, onClick = {
                dialog = null
                runAction { TingBridge.startRoot(context) }
            })
            AppearanceChoice(stringResource(R.string.tingbridge_wireless), onClick = { dialog = BridgeDialog.Wireless })
            AppearanceChoice(stringResource(R.string.tingbridge_usb), onClick = { dialog = BridgeDialog.Usb })
        }
        BridgeDialog.Usb -> AppearanceDialog(
            title = stringResource(R.string.tingbridge_usb),
            onDismiss = { dialog = null },
            confirmLabel = stringResource(R.string.tingbridge_usb_copy),
            cancelLabel = stringResource(R.string.tingbridge_close),
            onConfirm = {
                val command = TingBridge.usbCommand(context)
                context.getSystemService<ClipboardManager>()?.setPrimaryClip(ClipData.newPlainText("TingBridge", command))
                dialog = null
            },
        ) {
            AppearanceCopy(stringResource(R.string.tingbridge_usb_details))
            AppearanceCopy(TingBridge.usbCommand(context))
        }
        BridgeDialog.Wireless -> WirelessBridgeDialog(
            busy = busy,
            error = message,
            onClose = { dialog = null },
            onPair = { port, code ->
                runAction {
                    TingBridge.pairWireless(context, port, code)
                    message = context.getString(R.string.tingbridge_paired)
                }
            },
            onStart = { port ->
                dialog = null
                runAction { TingBridge.startWireless(context, port) }
            },
        )
        null -> Unit
    }
}

@Composable
private fun WirelessBridgeDialog(
    busy: Boolean,
    error: String?,
    onClose: () -> Unit,
    onPair: (Int, String) -> Unit,
    onStart: (Int) -> Unit,
) {
    val context = LocalContext.current
    val pairPort = rememberTextFieldState()
    val code = rememberTextFieldState()
    val startPort = rememberTextFieldState()
    var validation by remember { mutableStateOf<Int?>(null) }

    fun portOf(field: TextFieldState): Int? = field.text.toString().toIntOrNull()?.takeIf { it in 1..65535 }
    AppearanceDialog(
        title = stringResource(R.string.tingbridge_wireless),
        onDismiss = onClose,
        confirmLabel = stringResource(R.string.tingbridge_close),
        onConfirm = onClose,
    ) {
        AppearanceAction(stringResource(R.string.tingbridge_developer_settings), {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        })
        AppearanceCopy(stringResource(R.string.tingbridge_pair_details))
        BridgeNumberField(stringResource(R.string.tingbridge_pair_port), pairPort)
        BridgeNumberField(stringResource(R.string.tingbridge_pair_code), code)
        AppearanceAction(stringResource(R.string.tingbridge_pair), {
            val port = portOf(pairPort)
            val pairingCode = code.text.toString()
            validation = when {
                port == null -> R.string.tingbridge_invalid_port
                pairingCode.length != 6 || !pairingCode.all { it in '0'..'9' } -> R.string.tingbridge_invalid_code
                else -> null
            }
            if (validation == null && port != null) onPair(port, pairingCode)
        }, enabled = !busy)
        AppearanceCopy(stringResource(R.string.tingbridge_wireless_details))
        BridgeNumberField(stringResource(R.string.tingbridge_connect_port), startPort)
        AppearanceAction(stringResource(R.string.tingbridge_start), {
            val port = portOf(startPort)
            validation = if (port == null) R.string.tingbridge_invalid_port else null
            if (port != null) onStart(port)
        }, enabled = !busy)
        validation?.let { AppearanceCopy(stringResource(it)) }
        error?.let { AppearanceCopy(it) }
        if (busy) AppearanceCopy(stringResource(R.string.tingbridge_working))
    }
}

@Composable
private fun BridgeNumberField(label: String, state: TextFieldState) {
    val keyboard = KeyboardOptions(keyboardType = KeyboardType.Number)
    Column(Modifier.fillMaxWidth()) {
        AppearanceCopy(label)
        when (LocalUiStyle.current) {
            UiStyle.Coui -> CouiTextField(state = state, lineLimits = TextFieldLineLimits.SingleLine, keyboardOptions = keyboard)
            UiStyle.Miuix -> MiuixTextField(state = state, lineLimits = TextFieldLineLimits.SingleLine, keyboardOptions = keyboard)
            UiStyle.Material -> OutlinedTextField(state = state, lineLimits = TextFieldLineLimits.SingleLine, keyboardOptions = keyboard)
        }
    }
}
