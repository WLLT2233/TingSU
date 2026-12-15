package me.weishu.kernelsu.tingbridge

import android.content.Context
import android.content.pm.PackageInfo
import android.os.DeadObjectException
import android.os.Parcel
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import me.weishu.kernelsu.BuildConfig
import me.weishu.kernelsu.tingbridge.adb.AdbClient
import me.weishu.kernelsu.tingbridge.adb.AdbKey
import me.weishu.kernelsu.tingbridge.adb.AdbPairingClient
import me.weishu.kernelsu.ui.util.getRootShell
import rikka.parcelablelist.ParcelableListSlice
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuApiConstants
import rikka.shizuku.server.ServerConstants

internal data class TingBridgeClient(
    val label: String,
    val packageName: String,
    val uid: Int,
    val installation: Long,
    val allowed: Boolean,
)

internal object TingBridge {
    private const val ROOT_UID = 0
    private const val SHELL_UID = 2000
    private const val UIDS_PER_USER = 100_000
    private const val ALLOWED = 1 shl 1
    private const val PERMISSION_MASK = ALLOWED or (1 shl 2)

    private val operation = Mutex()
    private val serviceUid = MutableStateFlow<Int?>(null)
    val runningUid = serviceUid.asStateFlow()
    val isOwner = Process.myUid() / UIDS_PER_USER == 0

    init {
        Shizuku.addBinderReceivedListenerSticky {
            serviceUid.value = runCatching { Shizuku.getUid() }.getOrNull()
        }
        Shizuku.addBinderDeadListener { serviceUid.value = null }
    }

    suspend fun pairWireless(context: Context, port: Int, code: String) = operation.withLock {
        check(isOwner)
        require(port in 1..65535 && code.length == 6 && code.all { it in '0'..'9' })
        withContext(Dispatchers.IO) {
            AdbPairingClient(port, code, AdbKey(context)).use { check(it.start()) { "Wireless pairing was rejected" } }
        }
    }

    suspend fun startWireless(context: Context, port: Int) = operation.withLock {
        check(isOwner && serviceUid.value == null)
        require(port in 1..65535)
        withContext(Dispatchers.IO) {
            AdbClient(port, AdbKey(context)).use { client ->
                client.connect()
                client.shell(launchCommand(context)) {}
            }
        }
        awaitStart(SHELL_UID)
    }

    suspend fun startRoot(context: Context) = operation.withLock {
        check(isOwner && serviceUid.value == null)
        withContext(Dispatchers.IO) {
            val shell = getRootShell(globalMnt = true)
            check(shell.isRoot) { "Root was not granted" }
            check(shell.newJob().add(launchCommand(context)).exec().isSuccess) { "Root start failed" }
        }
        awaitStart(ROOT_UID)
    }

    suspend fun stop() = operation.withLock {
        withContext(Dispatchers.IO) {
            try {
                Shizuku.exit()
            } catch (e: RuntimeException) {
                if (e.cause !is DeadObjectException) throw e
            }
        }
        withTimeout(8_000) { serviceUid.first { it == null } }
    }

    private suspend fun awaitStart(uid: Int) {
        withTimeout(15_000) { serviceUid.first { it == uid } }
    }

    fun usbCommand(context: Context): String = "adb shell \"${launchCommand(context)}\""

    private fun launchCommand(context: Context): String {
        val apk = context.applicationInfo.sourceDir.replace("'", "'\\''")
        return "CLASSPATH='$apk' /system/bin/setsid /system/bin/app_process /system/bin " +
            "--nice-name=${BuildConfig.APPLICATION_ID}:tingbridge rikka.shizuku.server.ShizukuService " +
            "</dev/null >/dev/null 2>&1 &"
    }

    suspend fun clients(context: Context): List<TingBridgeClient> = withContext(Dispatchers.IO) {
        val server = Shizuku.getBinder() ?: return@withContext emptyList()
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(ShizukuApiConstants.BINDER_DESCRIPTOR)
            data.writeInt(-1)
            check(server.transact(ServerConstants.BINDER_TRANSACTION_getApplications, data, reply, 0))
            reply.readException()
            @Suppress("UNCHECKED_CAST")
            val result = ParcelableListSlice.CREATOR.createFromParcel(reply) as ParcelableListSlice<PackageInfo>
            result.list.orEmpty().mapNotNull { pkg ->
                val application = pkg.applicationInfo ?: return@mapNotNull null
                val allowed = Shizuku.getFlagsForUid(application.uid, PERMISSION_MASK) and ALLOWED != 0
                TingBridgeClient(
                    application.loadLabel(context.packageManager).toString(),
                    pkg.packageName,
                    application.uid,
                    pkg.firstInstallTime,
                    allowed,
                )
            }.sortedWith(compareBy({ !it.allowed }, { it.label.lowercase() }, { it.packageName }))
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    suspend fun setAllowed(client: TingBridgeClient, uid: Int, allowed: Boolean) = operation.withLock {
        withContext(Dispatchers.IO) {
            check(serviceUid.value == uid)
            val server = Shizuku.getBinder() ?: error("TingBridge is stopped")
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                data.writeInterfaceToken(ShizukuApiConstants.BINDER_DESCRIPTOR)
                data.writeInt(client.uid)
                data.writeString(client.packageName)
                data.writeLong(client.installation)
                data.writeBoolean(allowed)
                check(server.transact(ServerConstants.BINDER_TRANSACTION_setAppPermission, data, reply, 0))
                reply.readException()
            } finally {
                data.recycle()
                reply.recycle()
            }
        }
    }
}
