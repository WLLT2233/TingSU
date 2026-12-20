package me.weishu.kernelsu.ui.screen.home

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import me.weishu.kernelsu.R
import me.weishu.kernelsu.tingbridge.TingBridge
import me.weishu.kernelsu.tingbridge.TingBridgeClient
import me.weishu.kernelsu.tingbridge.TingBridgePairingService
import me.weishu.kernelsu.tingbridge.adb.ADB_CONNECT_SERVICE
import me.weishu.kernelsu.tingbridge.adb.localAdbPorts
import me.weishu.kernelsu.ui.screen.appearance.AppearanceAction
import me.weishu.kernelsu.ui.screen.appearance.AppearanceChoice
import me.weishu.kernelsu.ui.screen.appearance.AppearanceCopy
import me.weishu.kernelsu.ui.screen.appearance.AppearanceDialog
import me.weishu.kernelsu.ui.screen.appearance.AppearancePanel
import me.weishu.kernelsu.ui.screen.appearance.AppearanceToggle
import me.weishu.kernelsu.ui.screen.appearance.currentAppearance
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Route
import java.net.SocketTimeoutException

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

    fun runAction(timeout: Int = R.string.tingbridge_wait_timeout, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            try {
                action()
            } catch (_: TimeoutCancellationException) {
                message = context.getString(timeout)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = if (e is SocketTimeoutException) context.getString(timeout)
                else context.getString(R.string.tingbridge_error, e.localizedMessage ?: e.javaClass.simpleName)
            } catch (e: LinkageError) {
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
        DashboardTitle(false, prefs.homeTitleImage)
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
            onStart = {
                runAction(R.string.tingbridge_wireless_timeout) {
                    val servicePort = try {
                        withTimeoutOrNull(5_000) { localAdbPorts(context, ADB_CONNECT_SERVICE).filterNotNull().first() }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                    checkNotNull(servicePort) { context.getString(R.string.tingbridge_connect_not_found) }
                    TingBridge.startWireless(context, servicePort)
                    dialog = null
                }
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
    onStart: () -> Unit,
) {
    val context = LocalContext.current
    var validation by remember { mutableStateOf<Int?>(null) }
    var pairAfterPermission by rememberSaveable { mutableStateOf(false) }

    fun openSettings() {
        try {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        } catch (_: Exception) {
            validation = R.string.tingbridge_open_settings_failed
        }
    }

    fun startNotificationPairing() {
        try {
            TingBridgePairingService.start(context)
            openSettings()
        } catch (_: Exception) {
            validation = R.string.tingbridge_pair_notification_permission
        }
    }

    fun missingPermissions(pairing: Boolean) = buildList {
        if (Build.VERSION.SDK_INT >= 37 &&
            context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED
        ) add(Manifest.permission.ACCESS_LOCAL_NETWORK)
        if (pairing && Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) add(Manifest.permission.POST_NOTIFICATIONS)
    }

    val requestAccess = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val missing = missingPermissions(pairAfterPermission)
        validation = when {
            Manifest.permission.ACCESS_LOCAL_NETWORK in missing -> R.string.tingbridge_local_network_permission
            missing.isNotEmpty() -> R.string.tingbridge_pair_notification_permission
            else -> null
        }
        if (validation == null) {
            if (pairAfterPermission) startNotificationPairing() else onStart()
        }
    }

    fun wirelessAction(pairing: Boolean) {
        validation = null
        val missing = missingPermissions(pairing)
        if (missing.isNotEmpty()) {
            pairAfterPermission = pairing
            requestAccess.launch(missing.toTypedArray())
        } else {
            if (pairing) startNotificationPairing() else onStart()
        }
    }

    AppearanceDialog(
        title = stringResource(R.string.tingbridge_wireless),
        onDismiss = onClose,
        confirmLabel = stringResource(R.string.tingbridge_close),
        onConfirm = onClose,
    ) {
        AppearanceAction(stringResource(R.string.tingbridge_pair), { wirelessAction(true) }, enabled = !busy)
        AppearanceCopy(stringResource(R.string.tingbridge_pair_notification_hint))
        AppearanceAction(stringResource(R.string.tingbridge_start), { wirelessAction(false) }, enabled = !busy)
        AppearanceAction(stringResource(R.string.tingbridge_developer_settings), ::openSettings, enabled = !busy)
        validation?.let { AppearanceCopy(stringResource(it)) }
        error?.let { AppearanceCopy(it) }
        if (busy) AppearanceCopy(stringResource(R.string.tingbridge_working))
    }
}
