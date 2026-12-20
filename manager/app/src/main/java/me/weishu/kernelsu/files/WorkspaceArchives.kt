package me.weishu.kernelsu.files

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.zip.ZipFile
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val MAX_ZIP_ENTRIES = 16_384
private const val MAX_ZIP_BYTES = 2L * 1024 * 1024 * 1024

internal const val WORKSPACE_ZIP_PREVIEW_LIMIT = 2_000

// UTF-8 (EFS and Unicode filename extra fields) is honored by Commons Compress
// regardless of the legacy fallback. Unflagged DOS ZIPs use CP437 by default.
private fun openWorkspaceZip(file: File): ZipFile =
    ZipFile.builder().setFile(file).setCharset("IBM437").get()

internal fun listWorkspaceZip(file: File): List<WorkspaceZipEntry> = openWorkspaceZip(file).use { zip ->
    zip.entries.asSequence().take(WORKSPACE_ZIP_PREVIEW_LIMIT + 1).map { entry ->
        WorkspaceZipEntry(entry.name, entry.isDirectory, entry.size)
    }.toList()
}

internal fun workspaceZipParts(name: String): List<String> {
    val parts = name.removeSuffix("/").split('/')
    if (name.length > 4096 || parts.size > 64 ||
        parts.any { !workspaceValidName(it) || '\\' in it || ':' in it }) {
        throw IOException("Unsafe ZIP entry path")
    }
    return parts
}

internal class WorkspaceArchives(private val storage: WorkspaceStorage, private val cache: File) {
    suspend fun preview(backend: WorkspaceBackend, path: String): List<WorkspaceZipEntry> =
        withContext(Dispatchers.IO) {
            storage.readableSharedFile(path)?.let { return@withContext listWorkspaceZip(it) }
            storage.readArchiveFile(backend, path, ::stagePreview)
        }

    private fun stagePreview(input: InputStream): List<WorkspaceZipEntry> {
        val temporary = File.createTempFile("workspace-preview-", ".zip", cache)
        try {
            temporary.outputStream().use { ArchiveLimits().copy(input, it) }
            return listWorkspaceZip(temporary)
        } finally {
            temporary.delete()
        }
    }

    suspend fun compress(backend: WorkspaceBackend, source: String, target: String) = withContext(Dispatchers.IO) {
        require(source != "/" && source == workspaceAbsolutePath(source))
        require(target == workspaceAbsolutePath(target) && target != source && !target.startsWith("$source/"))
        val temporary = File.createTempFile("workspace-", ".zip", cache)
        try {
            val limits = ArchiveLimits()
            ZipOutputStream(temporary.outputStream().buffered()).use { output ->
                suspend fun add(path: String, name: String, depth: Int) {
                    ensureActive()
                    limits.entry()
                    check(depth <= 64) { "ZIP directory nesting limit exceeded" }
                    val props = parseWorkspaceProperties(storage.operate(backend, WorkspaceOperation.Properties, path).requireSuccess())
                    val directory = props.type == "directory"
                    if (!directory && !props.type.startsWith("regular")) throw IOException("Cannot archive links or special files")
                    workspaceZipParts(name)
                    output.putNextEntry(ZipEntry(if (directory) "$name/" else name).apply { time = props.modified * 1000L })
                    if (!directory) storage.readArchiveFile(backend, path) { limits.copy(it, output) }
                    output.closeEntry()
                    if (directory) for (child in storage.list(backend, path)) {
                        if (!workspaceValidName(child.name)) throw IOException("Invalid file name")
                        add(File(path, child.name).path, "$name/" + child.name, depth + 1)
                    }
                }
                add(source, File(source).name, 0)
            }
            storage.writeFile(backend, target, create = true) { output -> temporary.inputStream().use { it.copyTo(output) } }
        } finally {
            temporary.delete()
        }
    }

    suspend fun extract(backend: WorkspaceBackend, source: String, target: String) = withContext(Dispatchers.IO) {
        require(target == workspaceAbsolutePath(target) && target != "/")
        val root = File(target)
        val temporary = File.createTempFile("workspace-", ".zip", cache)
        try {
            val staged = ArchiveLimits()
            storage.readArchiveFile(backend, source) { input -> temporary.outputStream().use { staged.copy(input, it) } }
            openWorkspaceZip(temporary).use { zip ->
                val limits = ArchiveLimits()
                val entries = zip.entries.asSequence().take(MAX_ZIP_ENTRIES + 1).map { entry ->
                    limits.entry()
                    workspaceZipParts(entry.name) to entry
                }.toList()
                val paths = entries.associate { (path, entry) -> path to entry.isDirectory }
                if (paths.size != entries.size ||
                    entries.any { (path, _) -> (1 until path.size).any { paths[path.take(it)] == false } }) {
                    throw IOException("Conflicting paths in ZIP")
                }
                var expanded = 0L
                for ((_, entry) in entries) {
                    if (entry.isUnixSymlink || (!entry.isDirectory && !zip.canReadEntryData(entry))) {
                        throw IOException("ZIP contains a symbolic link or unsupported compression")
                    }
                    if (entry.size < 0 || entry.size > MAX_ZIP_BYTES - expanded) throw IOException("ZIP size limit exceeded")
                    expanded += entry.size
                }
                storage.operate(backend, WorkspaceOperation.NewFolder, requireNotNull(root.parent), root.name).requireSuccess()
                val created = mutableSetOf<List<String>>()
                for ((path, entry) in entries) {
                    ensureActive()
                    val directoryDepth = if (entry.isDirectory) path.size else path.size - 1
                    var parent = root
                    for (index in 0 until directoryDepth) {
                        if (created.add(path.take(index + 1))) {
                            storage.operate(backend, WorkspaceOperation.NewFolder, parent.path, path[index]).requireSuccess()
                        }
                        parent = File(parent, path[index])
                    }
                    if (!entry.isDirectory) {
                        storage.writeFile(backend, File(parent, path.last()).path, create = true) { output ->
                            zip.getInputStream(entry).use { limits.copy(it, output) }
                        }
                    }
                }
            }
        } finally {
            temporary.delete()
        }
    }
}

private class ArchiveLimits {
    private var entries = 0
    private var bytes = 0L

    fun entry() {
        if (++entries > MAX_ZIP_ENTRIES) throw IOException("ZIP entry limit exceeded")
    }

    fun copy(input: InputStream, output: OutputStream) {
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            bytes += count
            if (bytes > MAX_ZIP_BYTES) throw IOException("ZIP size limit exceeded")
            output.write(buffer, 0, count)
        }
    }
}
