package me.weishu.kernelsu.files

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Binder
import android.os.Environment
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.os.storage.StorageManager
import androidx.core.content.FileProvider
import com.topjohnwu.superuser.io.SuFile
import com.topjohnwu.superuser.io.SuFileInputStream
import com.topjohnwu.superuser.io.SuFileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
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
import java.io.OutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal const val WORKSPACE_PAGE_SIZE = 256
private const val MAX_STAGED_BYTES = 512L * 1024 * 1024
private const val MAX_DIRECTORY_ENTRIES = 16_384
private val workspaceThumbnails = Dispatchers.IO.limitedParallelism(3)

internal enum class WorkspaceBackend(val label: Int) {
    Shared(R.string.workspace_access_shared),
    Root(R.string.workspace_access_root),
    Bridge(R.string.home_shizuku),
}

internal data class WorkspaceEntry(
    val name: String,
    val directory: Boolean,
    val bytes: Long = 0L,
    val modified: Long = 0L,
)
internal data class WorkspaceVolume(val path: String, val title: String)
internal data class WorkspaceBookmark(val path: String, val directory: Boolean)

internal fun listWorkspaceDirectory(dir: File): List<WorkspaceEntry> {
    val files = dir.listFiles() ?: throw IOException("Cannot read ${dir.path}")
    return files.asSequence().map { WorkspaceEntry(it.name, it.isDirectory, it.length(), it.lastModified()) }.sortedWith(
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
    private val bookmarkPreferences by lazy { context.getSharedPreferences("workspace", Context.MODE_PRIVATE) }
    val sharedRoot: String get() = Environment.getExternalStorageDirectory().absolutePath

    fun bookmarks(): List<WorkspaceBookmark> {
        val folders = bookmarkPreferences.getStringSet("bookmarks", emptySet()).orEmpty()
        val files = bookmarkPreferences.getStringSet("file_bookmarks", emptySet()).orEmpty()
        return folders.map { WorkspaceBookmark(it, true) }.plus(files.map { WorkspaceBookmark(it, false) })
            .distinctBy { it.path }.sortedBy { it.path }
    }

    fun addBookmark(path: String, directory: Boolean = true) {
        val key = if (directory) "bookmarks" else "file_bookmarks"
        val other = if (directory) "file_bookmarks" else "bookmarks"
        bookmarkPreferences.edit()
            .putStringSet(key, bookmarkPreferences.getStringSet(key, emptySet()).orEmpty() + path)
            .putStringSet(other, bookmarkPreferences.getStringSet(other, emptySet()).orEmpty() - path)
            .apply()
    }

    fun removeBookmark(path: String) {
        val edit = bookmarkPreferences.edit()
        for (key in listOf("bookmarks", "file_bookmarks")) {
            edit.putStringSet(key, bookmarkPreferences.getStringSet(key, emptySet()).orEmpty() - path)
        }
        edit.apply()
    }

    fun sharedVolumes(): List<WorkspaceVolume> {
        val manager = context.getSystemService(StorageManager::class.java)
        return manager?.storageVolumes.orEmpty().mapNotNull { volume ->
            volume.directory?.let { WorkspaceVolume(it.absolutePath, volume.getDescription(context)) }
        }.distinctBy { it.path }
    }

    suspend fun searchShared(directory: String, query: String, hidden: Boolean): WorkspaceSearchResult =
        withContext(Dispatchers.IO) {
            searchWorkspaceDirectory(sharedFile(directory).toPath(), query, hidden)
        }

    fun requestBridgePermission() {
        val issue = bridgeAccessIssue() ?: return
        if (issue != R.string.workspace_bridge_grant) throw WorkspaceAccessError(issue)
        try {
            Shizuku.requestPermission(PERMISSION_REQUEST)
        } catch (_: IllegalStateException) {
            // The service can disconnect while opening the permission prompt.
            throw WorkspaceAccessError(R.string.workspace_bridge_off)
        }
    }

    fun bridgeAccessIssue(): Int? = try {
        when {
            !Shizuku.pingBinder() -> R.string.workspace_bridge_off
            Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> R.string.workspace_bridge_grant
            else -> null
        }
    } catch (_: RuntimeException) {
        // Binder may disappear between pingBinder() and the permission check.
        R.string.workspace_bridge_off
    }

    private fun checkBridgePermission() {
        bridgeAccessIssue()?.let { throw WorkspaceAccessError(it) }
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

    // Callers already run on Dispatchers.IO. Keep the same shared path boundary
    // as stream access even when opening an archive directly by file descriptor.
    internal fun readableSharedFile(path: String): File? = sharedCandidate(path)?.takeIf { it.isFile && it.canRead() }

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

    suspend fun summary(backend: WorkspaceBackend, path: String): WorkspaceDirectorySummary {
        val entries = list(backend, path)
        val storage = withContext(Dispatchers.IO) {
            runCatching { StatFs(path).let { it.availableBytes to it.totalBytes } }.getOrDefault(0L to 0L)
        }
        return WorkspaceDirectorySummary(
            files = entries.count { !it.directory },
            directories = entries.count { it.directory },
            bytes = entries.sumOf { it.bytes },
            availableBytes = storage.first,
            totalBytes = storage.second,
        )
    }

    suspend fun deleteSummary(backend: WorkspaceBackend, paths: List<String>): WorkspaceDeleteSummary =
        workspaceBatchPaths(paths).fold(WorkspaceDeleteSummary(0, 0, 0)) { totals, path ->
            val item = parseWorkspaceDeleteSummary(operate(backend, WorkspaceOperation.DeleteSummary, path).requireSuccess())
            WorkspaceDeleteSummary(totals.bytes + item.bytes, totals.files + item.files, totals.directories + item.directories)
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
                    addAll(page.map {
                        val fields = it.split(':', limit = 4)
                        WorkspaceEntry(fields[3], fields[0] == "D", fields[1].toLong(), fields[2].toLong())
                    })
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

    suspend fun stageFile(backend: WorkspaceBackend, path: String): File = read(backend, path) { cache(it, File(path).name) }

    suspend fun stage(backend: WorkspaceBackend, path: String): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", stageFile(backend, path))

    suspend fun editText(backend: WorkspaceBackend, path: String): WorkspaceTextDocument =
        readWith(backend, path) { stream ->
            val snapshot = cache(stream, "editor")
            try {
                indexWorkspaceText(snapshot)
            } catch (e: Exception) {
                snapshot.delete()
                snapshot.parentFile?.delete()
                throw e
            }
        }

    suspend fun previewImage(backend: WorkspaceBackend, path: String): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        read(backend, path) { BitmapFactory.decodeStream(it, null, bounds); Unit }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException(context.getString(R.string.workspace_read_failed))
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return read(backend, path) { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException(context.getString(R.string.workspace_read_failed))
    }

    suspend fun sharedThumbnail(path: String, edge: Int): Bitmap? = withContext(workspaceThumbnails) {
        val file = readableSharedFile(path) ?: return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > edge * 2) sample *= 2
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    suspend fun previewZip(backend: WorkspaceBackend, path: String): List<WorkspaceZipEntry> =
        WorkspaceArchives(this, context.cacheDir).preview(backend, path)

    suspend fun operate(backend: WorkspaceBackend, operation: WorkspaceOperation, path: String, value: String = ""): WorkspaceCommandResult {
        if (operation == WorkspaceOperation.Compress || operation == WorkspaceOperation.Extract) {
            WorkspaceArchives(this, context.cacheDir).apply {
                if (operation == WorkspaceOperation.Compress) compress(backend, path, value)
                else extract(backend, path, value)
            }
            return WorkspaceCommandResult(0, "")
        }
        return when (backend) {
            WorkspaceBackend.Shared -> withContext(Dispatchers.IO) {
                val file = File(path)
                val commandPath = when (operation) {
                    WorkspaceOperation.Rename, WorkspaceOperation.Mode, WorkspaceOperation.Delete,
                    WorkspaceOperation.DeleteSummary, WorkspaceOperation.Properties, WorkspaceOperation.Ownership, WorkspaceOperation.Modified,
                    WorkspaceOperation.Copy, WorkspaceOperation.Move, WorkspaceOperation.EditCommit -> {
                        val parent = file.parentFile
                        if (operation == WorkspaceOperation.Properties &&
                            (path == sharedRoot || sharedVolumes().any { it.path == path })) {
                            sharedFile(path).path
                        } else File(sharedFile(parent?.path ?: throw IOException("Cannot change storage root")), file.name).path
                    }
                    else -> sharedFile(path).path
                }
                val commandValue = when (operation) {
                    WorkspaceOperation.Copy, WorkspaceOperation.Move, WorkspaceOperation.Extract,
                    WorkspaceOperation.Compress -> sharedFile(value).path
                    else -> value
                }
                val command = operation.command(commandPath, commandValue)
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

    internal suspend fun <T> readArchiveFile(backend: WorkspaceBackend, path: String, reader: (InputStream) -> T): T =
        read(backend, path, reader)

    suspend fun <T> withScript(backend: WorkspaceBackend, path: String, arguments: List<String>, busybox: Boolean, shell: Boolean,
        block: suspend (WorkspaceScriptSession) -> T): T = withContext(Dispatchers.IO) {
        require(!busybox || backend == WorkspaceBackend.Root)
        fun command(target: String) = if (shell) workspaceInteractiveCommand(target) else
            workspaceScriptCommand(target, arguments, busybox)
        suspend fun useScript(session: WorkspaceScriptSession, setup: (WorkspaceScriptSession) -> Unit = {}): T = try {
            setup(session)
            block(session)
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { session.stop() }
        }

        when (backend) {
            WorkspaceBackend.Shared -> {
                useScript(LocalWorkspaceScriptSession(ProcessBuilder(command(sharedFile(path).path)).redirectErrorStream(true).start()))
            }
            WorkspaceBackend.Root -> {
                val command = command(path)
                val ksud = File(context.applicationInfo.nativeLibraryDir, "libksud.so").path
                val process = ProcessBuilder(ksud, "debug", "su", "-g").redirectErrorStream(true).start()
                useScript(LocalWorkspaceScriptSession(process)) { session ->
                    session.input.write(workspaceRootScriptBootstrap(command).toByteArray(Charsets.UTF_8))
                    session.input.flush()
                }
            }
            WorkspaceBackend.Bridge -> withContext(Dispatchers.Main.immediate) {
                withBridgeOnMain { service ->
                    val stdin = ParcelFileDescriptor.createPipe()
                    try {
                        val stdout = ParcelFileDescriptor.createPipe()
                        try {
                            val remote = service.startScript(path, arguments.toTypedArray(), shell, stdin[0], stdout[1], Binder())
                            stdin[0].close()
                            stdout[1].close()
                            useScript(object : WorkspaceScriptSession {
                                override val input = ParcelFileDescriptor.AutoCloseOutputStream(stdin[1])
                                override val output = ParcelFileDescriptor.AutoCloseInputStream(stdout[0])
                                override fun waitFor() = remote.awaitExit()
                                override fun stop() {
                                    runCatching { input.close() }
                                    runCatching { output.close() }
                                    runCatching { remote.stop() }
                                }
                            })
                        } finally {
                            stdout.forEach { runCatching { it.close() } }
                        }
                    } finally {
                        stdin.forEach { runCatching { it.close() } }
                    }
                }
            }
        }
    }

    internal suspend fun writeFile(
        backend: WorkspaceBackend, path: String, create: Boolean, writer: (OutputStream) -> Unit,
    ) {
        when (backend) {
            WorkspaceBackend.Shared -> withContext(Dispatchers.IO) {
                val file = File(path)
                val target = File(sharedFile(requireNotNull(file.parent)), file.name)
                ParcelFileDescriptor.AutoCloseOutputStream(openWorkspaceOutput(target.path, create)).use(writer)
            }
            WorkspaceBackend.Bridge -> useBridge { service ->
                ParcelFileDescriptor.AutoCloseOutputStream(service.openOutput(path, create)).use(writer)
            }
            WorkspaceBackend.Root -> withContext(Dispatchers.IO) {
                val file = File(path)
                if (create) operate(backend, WorkspaceOperation.NewFile, requireNotNull(file.parent), file.name).requireSuccess()
                val properties = parseWorkspaceProperties(operate(backend, WorkspaceOperation.Properties, path).requireSuccess())
                if (!properties.type.startsWith("regular")) throw IOException("Not a regular file")
                withNewRootShell(globalMnt = true) {
                    if (!isRoot) throw WorkspaceAccessError(R.string.workspace_no_root)
                    SuFileOutputStream.open(SuFile(path).apply { shell = this@withNewRootShell }).use(writer)
                }
            }
        }
    }

    suspend fun saveText(backend: WorkspaceBackend, path: String, document: WorkspaceTextDocument, section: Int, value: String): String {
        val parent = requireNotNull(File(path).parent)
        val token = UUID.randomUUID().toString().replace("-", "")
        val name = ".tingsu-edit-$token"
        val temp = File(parent, name)
        operate(backend, WorkspaceOperation.EditTemporary, parent, name).requireSuccess()
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            writeFile(backend, File(temp, "content").path, create = true) { output ->
                document.writeReplacement(section, value, DigestOutputStream(output, digest))
            }
            val commit = operate(backend, WorkspaceOperation.EditCommit, path, "${document.digest}:${digest.digest().workspaceHex()}:$token")
            if (commit.exitCode == 73) throw WorkspaceAccessError(R.string.workspace_editor_changed)
            val alternate = commit.requireSuccess().lineSequence().lastOrNull { it.startsWith("backup=") } == "backup=1"
            return workspaceBackupName(File(path).name, token, alternate)
        } finally {
            withContext(NonCancellable) {
                runCatching { operate(backend, WorkspaceOperation.Delete, temp.path) }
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
        withContext(Dispatchers.Main.immediate) { withBridgeOnMain { service -> withContext(Dispatchers.IO) { block(service) } } }
    }

    private suspend fun <T> withBridgeOnMain(block: suspend (IWorkspaceFiles) -> T): T {
        checkBridgePermission()
        val args = Shizuku.UserServiceArgs(ComponentName(context, ShizukuWorkspaceService::class.java))
            .processNameSuffix("workspace").tag("workspace-files-v5").daemon(false)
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
