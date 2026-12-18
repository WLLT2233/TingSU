package me.weishu.kernelsu.files

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.storage.StorageManager
import androidx.core.content.FileProvider
import com.topjohnwu.superuser.io.SuFile
import com.topjohnwu.superuser.io.SuFileInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.screen.home.HomeServiceMode
import me.weishu.kernelsu.ui.util.withNewRootShell
import rikka.shizuku.Shizuku
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal const val WORKSPACE_PAGE_SIZE = 256
private const val MAX_STAGED_BYTES = 512L * 1024 * 1024
private const val MAX_DIRECTORY_ENTRIES = 16_384

internal enum class WorkspaceBackend(val label: Int) {
    Shared(R.string.workspace_access_shared),
    Root(R.string.workspace_access_root),
    Bridge(R.string.home_shizuku);

    companion object {
        fun preferred(mode: HomeServiceMode) = when (mode) {
            HomeServiceMode.Su -> Root
            HomeServiceMode.Bridge -> Bridge
        }
    }
}

internal data class WorkspaceEntry(val name: String, val directory: Boolean)
internal data class WorkspaceVolume(val path: String, val title: String)

internal fun listWorkspaceDirectory(dir: File): List<WorkspaceEntry> {
    val files = dir.listFiles() ?: throw IOException("Cannot read ${dir.path}")
    return files.asSequence().map { WorkspaceEntry(it.name, it.isDirectory) }.sortedWith(
        compareByDescending<WorkspaceEntry> { it.directory }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            .thenBy { it.name },
    ).toList()
}

internal fun workspaceParent(path: String, boundary: String): String? =
    File(path).parent?.takeIf { parent -> path != boundary &&
        (boundary == "/" || parent == boundary || parent.startsWith("$boundary/")) }

internal class WorkspaceAccessError(val label: Int) : IOException()

internal class WorkspaceStorage(private val context: Context) {
    private val bridgeOperation = Mutex()
    val sharedRoot: String get() = Environment.getExternalStorageDirectory().absolutePath

    fun sharedVolumes(): List<WorkspaceVolume> {
        val manager = context.getSystemService(StorageManager::class.java)
        return manager?.storageVolumes.orEmpty().mapNotNull { volume ->
            volume.directory?.let { WorkspaceVolume(it.absolutePath, volume.getDescription(context)) }
        }.distinctBy { it.path }
    }

    fun requestBridgePermission() {
        if (!Shizuku.pingBinder()) throw WorkspaceAccessError(R.string.workspace_bridge_off)
        Shizuku.requestPermission(PERMISSION_REQUEST)
    }

    private fun checkBridgePermission() {
        if (!Shizuku.pingBinder()) throw WorkspaceAccessError(R.string.workspace_bridge_off)
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            throw WorkspaceAccessError(R.string.workspace_bridge_grant)
        }
    }

    private fun sharedFile(path: String): File {
        if (!Environment.isExternalStorageManager()) throw WorkspaceAccessError(R.string.workspace_shared_grant)
        val roots = (listOf(sharedRoot) + sharedVolumes().map { it.path }).distinct()
        val file = File(path).canonicalFile
        if (roots.none { file.toPath().startsWith(File(it).canonicalFile.toPath()) }) {
            throw WorkspaceAccessError(R.string.workspace_outside_shared)
        }
        return file
    }

    suspend fun list(backend: WorkspaceBackend, path: String): List<WorkspaceEntry> = when (backend) {
        WorkspaceBackend.Shared -> withContext(Dispatchers.IO) { listWorkspaceDirectory(sharedFile(path)) }
        WorkspaceBackend.Root -> withContext(Dispatchers.IO) {
            withNewRootShell(globalMnt = true) {
                if (!isRoot) throw WorkspaceAccessError(R.string.workspace_no_root)
                val dir = SuFile(path).apply { shell = this@withNewRootShell }
                listWorkspaceDirectory(dir)
            }
        }
        WorkspaceBackend.Bridge -> useBridge { service ->
            buildList {
                while (size < MAX_DIRECTORY_ENTRIES) {
                    val page = service.listPage(path, size)
                    addAll(page.map { WorkspaceEntry(it.substring(1), it.startsWith('D')) })
                    if (page.size < WORKSPACE_PAGE_SIZE) break
                }
            }
        }
    }

    suspend fun stage(backend: WorkspaceBackend, path: String): Uri = when (backend) {
        WorkspaceBackend.Shared -> withContext(Dispatchers.IO) {
            val file = sharedFile(path)
            check(file.isFile) { "Not a regular file" }
            file.inputStream().use { cache(it, File(path).name) }
        }
        WorkspaceBackend.Root -> withContext(Dispatchers.IO) {
            withNewRootShell(globalMnt = true) {
                if (!isRoot) throw WorkspaceAccessError(R.string.workspace_no_root)
                val file = SuFile(path).apply { shell = this@withNewRootShell }
                check(file.isFile) { "Not a regular file" }
                SuFileInputStream.open(file).use { cache(it, File(path).name) }
            }
        }
        WorkspaceBackend.Bridge -> useBridge { service ->
            ParcelFileDescriptor.AutoCloseInputStream(service.openFile(path)).use { cache(it, File(path).name) }
        }
    }

    private fun cache(input: InputStream, name: String): Uri {
        val staging = File(context.cacheDir, "workspace")
        val expiry = System.currentTimeMillis() - 86_400_000L
        staging.listFiles()?.filter { it.lastModified() < expiry }?.forEach { it.deleteRecursively() }
        val folder = File(staging, UUID.randomUUID().toString())
        check(folder.mkdirs())
        val file = File(folder, name)
        try {
            file.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_STAGED_BYTES) throw WorkspaceAccessError(R.string.workspace_too_large)
                    output.write(buffer, 0, read)
                }
            }
            return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (e: Exception) {
            file.delete()
            folder.delete()
            throw e
        }
    }

    private suspend fun <T> useBridge(block: (IWorkspaceFiles) -> T): T = bridgeOperation.withLock {
        withContext(Dispatchers.Main.immediate) { withBridgeOnMain(block) }
    }

    private suspend fun <T> withBridgeOnMain(block: (IWorkspaceFiles) -> T): T {
        checkBridgePermission()
        val args = Shizuku.UserServiceArgs(ComponentName(context, ShizukuWorkspaceService::class.java))
            .processNameSuffix("workspace").tag("workspace-files").daemon(false)
        var connection: ServiceConnection? = null
        return try {
            val service = withTimeoutOrNull(8_000) {
                suspendCancellableCoroutine<IWorkspaceFiles> { continuation ->
                    val callback = object : ServiceConnection {
                        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                            if (continuation.isActive) continuation.resume(IWorkspaceFiles.Stub.asInterface(binder))
                        }
                        override fun onServiceDisconnected(name: ComponentName) {
                            if (continuation.isActive) continuation.resumeWithException(IOException("Shizuku file service disconnected"))
                        }
                    }
                    connection = callback
                    Shizuku.bindUserService(args, callback)
                }
            } ?: throw WorkspaceAccessError(R.string.workspace_bridge_off)
            withContext(Dispatchers.IO) { block(service) }
        } finally {
            val bound = connection
            if (bound != null) {
                try {
                    Shizuku.unbindUserService(args, bound, false)
                } catch (_: RuntimeException) {
                    // Shizuku may already have died while the request was running.
                }
            }
        }
    }

    companion object {
        const val PERMISSION_REQUEST = 570
    }
}
