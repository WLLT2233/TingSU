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
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import me.weishu.kernelsu.BuildConfig
import me.weishu.kernelsu.R
import me.weishu.kernelsu.tingbridge.adb.AdbClient
import me.weishu.kernelsu.tingbridge.adb.AdbKey
import me.weishu.kernelsu.tingbridge.adb.AdbPairingClient
import me.weishu.kernelsu.ui.util.withNewRootShell
import rikka.parcelablelist.ParcelableListSlice
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuApiConstants
import rikka.shizuku.server.ServerConstants
import java.io.ByteArrayOutputStream
import java.io.File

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
        require(port in 1..65535 && isAdbPairingCode(code))
        withTimeout(15_000) {
            val key = runInterruptible(Dispatchers.IO) { AdbKey(context) }
            AdbPairingClient(port, code, key).runSocketOperation {
                check(start()) { context.getString(R.string.tingbridge_pair_rejected) }
            }
        }
    }

    suspend fun startWireless(context: Context, port: Int) = operation.withLock {
        check(isOwner && serviceUid.value == null)
        require(port in 1..65535)
        withTimeout(15_000) {
            val key = runInterruptible(Dispatchers.IO) { AdbKey(context) }
            AdbClient(port, key).runSocketOperation {
                connect()
                val output = ByteArrayOutputStream()
                shell(adbStarterCommand(launchCommand(context))) { bytes ->
                    if (output.size() < 4096) output.write(bytes, 0, minOf(4096 - output.size(), bytes.size))
                }
                val result = output.toString(Charsets.UTF_8.name()).trim()
                check(result.lineSequence().last() == "TINGSU_START_EXIT=0") {
                    result.substringBeforeLast("\nTINGSU_START_EXIT=").ifBlank {
                        context.getString(R.string.tingbridge_start_command_failed)
                    }
                }
            }
        }
        awaitStart(context, SHELL_UID)
    }

    suspend fun startRoot(context: Context) = operation.withLock {
        check(isOwner && serviceUid.value == null)
        withTimeout(12_000) {
            runInterruptible(Dispatchers.IO) {
                withNewRootShell(globalMnt = true) {
                    check(isRoot) { context.getString(R.string.tingbridge_no_root) }
                    val output = mutableListOf<String>()
                    val result = newJob().add("${launchCommand(context)} 2>&1").to(output).exec()
                    check(result.isSuccess) {
                        output.takeLast(6).joinToString("\n").ifBlank {
                            context.getString(R.string.tingbridge_start_command_failed)
                        }
                    }
                }
            }
        }
        awaitStart(context, ROOT_UID)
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

    private suspend fun awaitStart(context: Context, uid: Int) {
        val started = withTimeoutOrNull(15_000) { serviceUid.first { it != null } }
        check(started == uid) {
            context.getString(if (started == null) R.string.tingbridge_binder_missing else R.string.tingbridge_other_uid)
        }
    }

    fun usbCommand(context: Context): String = "adb shell \"${launchCommand(context)}\""

    private fun launchCommand(context: Context): String {
        val info = context.applicationInfo
        return listOf(
            File(info.nativeLibraryDir, "libtingbridge_starter.so").path,
            info.sourceDir,
            BuildConfig.APPLICATION_ID,
        ).joinToString(" ") { "'${it.replace("'", "'\\''")}'" }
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
