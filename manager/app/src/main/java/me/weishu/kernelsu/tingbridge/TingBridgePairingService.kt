package me.weishu.kernelsu.tingbridge

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import me.weishu.kernelsu.R
import me.weishu.kernelsu.tingbridge.adb.ADB_PAIRING_SERVICE
import me.weishu.kernelsu.tingbridge.adb.AdbInvalidPairingCodeException
import me.weishu.kernelsu.tingbridge.adb.localAdbPorts
import java.io.EOFException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.util.UUID

/** One explicit, foreground pairing session. Never retries codes automatically. */
internal class TingBridgePairingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private var discovery: Job? = null
    private var pairing: Job? = null
    private var port: Int? = null
    private var replyToken: String? = null
    private var reply: PendingIntent? = null

    override fun onCreate() {
        super.onCreate()
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.tingbridge_wireless), NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                setShowBadge(false)
                setAllowBubbles(false)
            },
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            SEARCH -> if (discovery == null && pairing == null) search()
            CANCEL -> stopSelf()
            REPLY -> {
                val currentPort = port
                if (currentPort == null || intent.getStringExtra(REPLY_TOKEN) != replyToken ||
                    intent.getIntExtra(PORT, -1) != currentPort
                ) {
                    // A notification action can start a fresh service after the old session died.
                    if (discovery == null && pairing == null) {
                        postForeground(notification(R.string.tingbridge_pair_expired).build())
                        finish(R.string.tingbridge_pair_expired)
                    }
                    return START_NOT_STICKY
                }
                val code = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(CODE)?.toString()?.trim().orEmpty()
                if (!isAdbPairingCode(code)) {
                    showInput(currentPort, R.string.tingbridge_invalid_code)
                } else {
                    pair(currentPort, code)
                }
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun search() {
        postForeground(notification(R.string.tingbridge_pair_searching, cancel = true).build())
        discovery = scope.launch {
            try {
                withTimeout(120_000) {
                    localAdbPorts(this@TingBridgePairingService, ADB_PAIRING_SERVICE).collect { found ->
                        // As in Shizuku, don't collapse an open direct-reply editor when
                        // the system gives a transient onServiceLost while the shade is open.
                        if (found == null || found == port) return@collect
                        port = found
                        showInput(found, R.string.tingbridge_pair_notification_hint)
                    }
                }
            } catch (_: TimeoutCancellationException) {
                finish(R.string.tingbridge_pair_search_timeout)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Local wireless debugging discovery failed", e)
                finish(R.string.tingbridge_pair_search_timeout)
            }
        }
    }

    // Adapted from RikkaApps/Shizuku's AdbPairingService. See the bundled source notice.
    private fun showInput(port: Int, message: Int) {
        clearReply()
        val token = UUID.randomUUID().toString()
        replyToken = token
        val request = Intent(this, TingBridgePairingService::class.java)
            .setAction(REPLY)
            .putExtra(PORT, port)
            .putExtra(REPLY_TOKEN, token)
        val input = PendingIntent.getForegroundService(this, REPLY_REQUEST, request,
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        reply = input
        val label = getString(R.string.tingbridge_pair_code)
        val action = Notification.Action.Builder(null, getString(R.string.tingbridge_pair_enter_code), input)
            .addRemoteInput(RemoteInput.Builder(CODE).setLabel(label).build())
            .setSemanticAction(Notification.Action.SEMANTIC_ACTION_REPLY)
            .build()
        notifications.notify(ID, notification(message, title = R.string.tingbridge_pair_found)
            .addAction(action).addAction(cancelAction()).build())
    }

    private fun pair(port: Int, code: String) {
        discovery?.cancel()
        clearReply()
        this.port = null
        postForeground(notification(R.string.tingbridge_pair_working, cancel = true).build())
        pairing = scope.launch {
            try {
                TingBridge.pairWireless(this@TingBridgePairingService, port, code)
                finish(R.string.tingbridge_paired)
            } catch (_: TimeoutCancellationException) {
                finish(R.string.tingbridge_pair_timeout)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val reason = when (e) {
                    is SocketTimeoutException -> R.string.tingbridge_pair_timeout
                    is ConnectException, is EOFException -> R.string.tingbridge_pair_expired
                    is AdbInvalidPairingCodeException -> R.string.tingbridge_pair_rejected
                    else -> R.string.tingbridge_pair_failed
                }
                Log.w(TAG, "Pairing failed", e)
                finish(reason)
            } catch (e: LinkageError) {
                Log.w(TAG, "Pairing implementation unavailable", e)
                finish(R.string.tingbridge_pair_failed)
            }
        }
    }

    private fun finish(message: Int) {
        clearReply()
        stopForeground(STOP_FOREGROUND_REMOVE)
        notifications.notify(RESULT, notification(message, active = false).build())
        stopSelf()
    }

    private fun postForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= 31) {
            startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST)
        } else {
            startForeground(ID, notification)
        }
    }

    private fun notification(
        message: Int,
        active: Boolean = true,
        title: Int = R.string.tingbridge_wireless,
        cancel: Boolean = false,
    ): Notification.Builder {
        val builder = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle(getString(title))
            .setContentText(getString(message))
            .setStyle(Notification.BigTextStyle().bigText(getString(message)))
            .setOngoing(active)
            .setAutoCancel(!active)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
        if (Build.VERSION.SDK_INT >= 31 && active) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        if (cancel) builder.addAction(cancelAction())
        return builder
    }

    private fun cancelAction(): Notification.Action {
        val intent = PendingIntent.getService(this, 0,
            Intent(this, TingBridgePairingService::class.java).setAction(CANCEL), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Action.Builder(null, getString(android.R.string.cancel), intent).build()
    }

    private fun clearReply() {
        reply?.cancel()
        reply = null
        replyToken = null
    }

    override fun onDestroy() {
        clearReply()
        scope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "TingBridge"
        private const val CHANNEL = "tingbridge_adb_pairing"
        private const val ID = 3740
        private const val RESULT = 3741
        private const val SEARCH = "tingbridge.search"
        private const val CANCEL = "tingbridge.cancel"
        private const val REPLY = "tingbridge.reply"
        private const val CODE = "pairing_code"
        private const val PORT = "pairing_port"
        private const val REPLY_TOKEN = "pairing_reply_token"
        private const val REPLY_REQUEST = 1

        fun start(context: Context) {
            val notifications = context.getSystemService(NotificationManager::class.java)
            check(notifications.areNotificationsEnabled() &&
                notifications.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE)
            notifications.cancel(RESULT)
            context.startForegroundService(Intent(context, TingBridgePairingService::class.java).setAction(SEARCH))
        }
    }
}
