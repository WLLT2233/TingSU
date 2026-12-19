package me.weishu.kernelsu.files

import kotlinx.coroutines.ensureActive
import java.io.IOException
import java.nio.file.DirectoryIteratorException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import kotlin.coroutines.coroutineContext

internal data class WorkspaceSearchHit(val path: String, val directory: Boolean)
internal data class WorkspaceSearchResult(val hits: List<WorkspaceSearchHit>, val limited: Boolean, val skipped: Boolean)

internal suspend fun searchWorkspaceDirectory(
    root: Path,
    query: String,
    hidden: Boolean,
    maxEntries: Int = 20_000,
    maxHits: Int = 500,
): WorkspaceSearchResult {
    require(query.isNotBlank() && maxEntries > 0 && maxHits > 0)
    val pending = ArrayDeque<Path>()
    val results = mutableListOf<WorkspaceSearchHit>()
    var scanned = 0
    var skipped = false
    val context = coroutineContext
    pending.add(root)
    while (pending.isNotEmpty()) {
        context.ensureActive()
        val folder = pending.removeFirst()
        if (!Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) {
            if (folder == root) throw IOException("Cannot read directory")
            skipped = true
            continue
        }
        try {
            Files.newDirectoryStream(folder).use { stream ->
                for (path in stream) {
                    context.ensureActive()
                    if (++scanned > maxEntries) return WorkspaceSearchResult(results, true, skipped)
                    val name = path.fileName.toString()
                    if (!hidden && name.startsWith('.')) continue
                    if (Files.isSymbolicLink(path)) continue
                    val directory = Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)
                    if (directory) pending.add(path)
                    if (name.contains(query, ignoreCase = true)) {
                        if (results.size == maxHits) return WorkspaceSearchResult(results, true, skipped)
                        results.add(WorkspaceSearchHit(path.toString(), directory))
                    }
                }
            }
        } catch (e: IOException) {
            if (folder == root) throw e
            skipped = true
        } catch (e: DirectoryIteratorException) {
            if (folder == root) throw e
            skipped = true
        }
    }
    return WorkspaceSearchResult(results, false, skipped)
}
