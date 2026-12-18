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
import me.weishu.kernelsu.ui.util.withNewRootShell
import rikka.shizuku.Shizuku
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipFile
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal const val WORKSPACE_PAGE_SIZE = 256
private const val MAX_STAGED_BYTES = 512L * 1024 * 1024
private const val MAX_DIRECTORY_ENTRIES = 16_384

internal enum class WorkspaceBackend(val label: Int) {
    Shared(R.string.workspace_access_shared),
    Root(R.string.workspace_access_root),
    Bridge(R.string.home_shizuku),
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

    private fun sharedCandidate(path: String): File? = try { sharedFile(path) } catch (_: IOException) { null }

    suspend fun list(backend: WorkspaceBackend, path: String): List<WorkspaceEntry> {
        if (backend != WorkspaceBackend.Shared) {
            withContext(Dispatchers.IO) {
                sharedCandidate(path)?.let { file ->
                    try { listWorkspaceDirectory(file) } catch (_: IOException) { null }
                }
            }?.let { return it }
        }
        return listWith(backend, path)
    }

    private suspend fun listWith(backend: WorkspaceBackend, path: String): List<WorkspaceEntry> = when (backend) {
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

    private suspend fun <T> read(backend: WorkspaceBackend, path: String, reader: (InputStream) -> T): T {
        if (backend != WorkspaceBackend.Shared) {
            val fromShared = withContext(Dispatchers.IO) {
                val file = sharedCandidate(path)?.takeIf { it.isFile } ?: return@withContext null
                val stream = try { file.inputStream() } catch (_: IOException) { return@withContext null }
                stream.use(reader)
            }
            if (fromShared != null) return fromShared
        }
        return readWith(backend, path, reader)
    }

    private suspend fun <T> readWith(backend: WorkspaceBackend, path: String, reader: (InputStream) -> T): T = when (backend) {
        WorkspaceBackend.Shared -> withContext(Dispatchers.IO) {
            val file = sharedFile(path)
            check(file.isFile) { "Not a regular file" }
            file.inputStream().use(reader)
        }
        WorkspaceBackend.Root -> withContext(Dispatchers.IO) {
            withNewRootShell(globalMnt = true) {
                if (!isRoot) throw WorkspaceAccessError(R.string.workspace_no_root)
                val file = SuFile(path).apply { shell = this@withNewRootShell }
                check(file.isFile) { "Not a regular file" }
                SuFileInputStream.open(file).use(reader)
            }
        }
        WorkspaceBackend.Bridge -> useBridge { service ->
            ParcelFileDescriptor.AutoCloseInputStream(service.openFile(path)).use(reader)
        }
    }

    suspend fun stage(backend: WorkspaceBackend, path: String): Uri = read(backend, path) {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cache(it, File(path).name))
    }

    suspend fun previewText(backend: WorkspaceBackend, path: String): WorkspaceText = read(backend, path, ::readWorkspaceText)

    suspend fun previewZip(backend: WorkspaceBackend, path: String): List<WorkspaceZipEntry> = read(backend, path) {
        val local = cache(it, "preview.zip")
        try {
            ZipFile(local).use { zip ->
                zip.entries().asSequence().take(2_001).map { entry ->
                    WorkspaceZipEntry(entry.name, entry.isDirectory, entry.size)
                }.toList()
            }
        } finally {
            local.delete()
            local.parentFile?.delete()
        }
    }

    suspend fun operate(backend: WorkspaceBackend, operation: WorkspaceOperation, path: String, value: String = ""): WorkspaceCommandResult {
        return when (backend) {
            WorkspaceBackend.Shared -> withContext(Dispatchers.IO) {
                val target = sharedFile(path)
                val commandPath = if (operation == WorkspaceOperation.Rename || operation == WorkspaceOperation.Mode) {
                    val parent = sharedFile(File(path).parent ?: throw IOException("Cannot change storage root"))
                    File(parent, File(path).name).path
                } else target.path
                val command = operation.command(commandPath, value)
                runWorkspaceCommand(command)
            }
            WorkspaceBackend.Bridge -> useBridge { service ->
                val reply = service.operate(operation.name, path, value)
                WorkspaceCommandResult(reply.getInt("code"), reply.getString("output").orEmpty())
            }
            WorkspaceBackend.Root -> withContext(Dispatchers.IO) {
                val command = operation.command(path, value)
                withNewRootShell(globalMnt = true) {
                    if (!isRoot) throw WorkspaceAccessError(R.string.workspace_no_root)
                    val result = newJob().add(command.joinToString(" ", transform = ::workspaceShellQuote) + " 2>&1 </dev/null")
                        .to(ArrayList(), null).exec()
                    WorkspaceCommandResult(result.code, result.out.joinToString("\n").take(32_768))
                }
            }
        }
    }

    private fun cache(input: InputStream, name: String): File {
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
            return file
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
            .processNameSuffix("workspace").tag("workspace-files-v2").daemon(false)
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
