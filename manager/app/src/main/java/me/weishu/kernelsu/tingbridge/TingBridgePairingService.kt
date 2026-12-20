package me.weishu.kernelsu.tingbridge

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.app.Service
import android.content.Context
import android.content.Intent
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

/** One explicit, foreground pairing session. Never retries codes automatically. */
internal class TingBridgePairingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private var discovery: Job? = null
    private var pairing: Job? = null
    private var port: Int? = null
    private var generation = 0
    private var reply: PendingIntent? = null

    override fun onCreate() {
        super.onCreate()
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.tingbridge_wireless), NotificationManager.IMPORTANCE_HIGH),
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            SEARCH -> if (discovery == null && pairing == null) search()
            CANCEL -> stopSelf()
            REPLY -> {
                val currentPort = port
                if (currentPort == null || intent.getIntExtra(GENERATION, -1) != generation) {
                    if (discovery == null && pairing == null) stopSelf()
                    return START_NOT_STICKY
                }
                val code = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(CODE)?.toString()?.trim().orEmpty()
                if (!isAdbPairingCode(code)) {
                    showInput(R.string.tingbridge_invalid_code)
                } else {
                    pair(currentPort, code)
                }
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun search() {
        startForeground(ID, notification(R.string.tingbridge_pair_searching).build())
        discovery = scope.launch {
            try {
                withTimeout(120_000) {
                    localAdbPorts(this@TingBridgePairingService, ADB_PAIRING_SERVICE).collect { found ->
                        if (found == port) return@collect
                        clearReply()
                        port = found
                        if (found == null) {
                            notifications.notify(ID, notification(R.string.tingbridge_pair_searching).build())
                        } else {
                            showInput(R.string.tingbridge_pair_notification_hint)
                        }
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

    private fun showInput(message: Int) {
        clearReply()
        val request = Intent(this, TingBridgePairingService::class.java)
            .setAction(REPLY)
            .putExtra(GENERATION, ++generation)
        val input = PendingIntent.getService(this, generation, request, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_ONE_SHOT)
        reply = input
        val label = getString(R.string.tingbridge_pair_code)
        val action = Notification.Action.Builder(null, label, input)
            .addRemoteInput(RemoteInput.Builder(CODE).setLabel(label).build())
            .build()
        notifications.notify(ID, notification(message).addAction(action).build())
    }

    private fun pair(port: Int, code: String) {
        discovery?.cancel()
        clearReply()
        this.port = null
        notifications.notify(ID, notification(R.string.tingbridge_pair_working).build())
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

    private fun notification(message: Int, active: Boolean = true): Notification.Builder {
        val builder = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle(getString(R.string.tingbridge_wireless))
            .setContentText(getString(message))
            .setStyle(Notification.BigTextStyle().bigText(getString(message)))
            .setOngoing(active)
            .setAutoCancel(!active)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
        if (active) {
            val cancel = PendingIntent.getService(this, 0,
                Intent(this, TingBridgePairingService::class.java).setAction(CANCEL), PendingIntent.FLAG_IMMUTABLE)
            builder.addAction(Notification.Action.Builder(null, getString(android.R.string.cancel), cancel).build())
        }
        return builder
    }

    private fun clearReply() {
        reply?.cancel()
        reply = null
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
        private const val GENERATION = "pairing_generation"

        fun start(context: Context) {
            val notifications = context.getSystemService(NotificationManager::class.java)
            check(notifications.areNotificationsEnabled() &&
                notifications.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE)
            notifications.cancel(RESULT)
            context.startForegroundService(Intent(context, TingBridgePairingService::class.java).setAction(SEARCH))
        }
    }
}
