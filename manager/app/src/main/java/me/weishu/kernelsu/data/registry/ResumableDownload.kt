package me.weishu.kernelsu.data.registry

import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

internal fun resumableDownloadPart(target: File): File = File(target.parentFile, "${target.name}.part")

internal fun resumeKey(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

private val contentRange = Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+)")

/** Only append a response for the exact requested remainder of the expected file. */
private fun Response.matchesRemainder(offset: Long, total: Long): Boolean {
    val range = contentRange.matchEntire(header("Content-Range").orEmpty()) ?: return false
    return range.groupValues[1].toLongOrNull() == offset &&
        range.groupValues[2].toLongOrNull() == total - 1 &&
        range.groupValues[3].toLongOrNull() == total &&
        body.contentLength().let { it < 0 || it == total - offset }
}

private data class SavedRange(val resource: String, val etag: String, val size: Long)

private fun Response.strongEtag(): String? = headers("ETag").singleOrNull()?.takeIf {
    it.length in 2..1024 && it.first() == '"' && it.last() == '"' &&
        it.substring(1, it.lastIndex).all { c -> c == '!' || c in '#'..'~' }
}

/**
 * For module update URLs without a published digest, an exact resource and strong ETag
 * must match before we append anything. This is a continuity check, not verification.
 */
internal fun downloadWithValidator(
    target: File,
    open: (offset: Long, etag: String?) -> Response,
    onProgress: (Long, Long) -> Unit = { _, _ -> },
    checkActive: () -> Unit = {},
): File {
    val dir = checkNotNull(target.parentFile)
    if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Cannot create $dir")
    val part = resumableDownloadPart(target)
    val validator = File(dir, "${target.name}.validator")
    fun remove(file: File) {
        if (file.exists() && !file.delete()) throw IOException("Cannot discard $file")
    }
    var saved = if (validator.isFile && validator.length() in 1..2048 && part.isFile && part.length() > 0) {
        val lines = validator.readLines()
        val size = lines.getOrNull(2)?.toLongOrNull()
        if (lines.size == 3 && size != null && part.length() < size) SavedRange(lines[0], lines[1], size) else null
    } else null
    if (saved == null) {
        remove(part)
        remove(validator)
    }
    remove(target)
    while (true) {
        checkActive()
        val previous = saved
        val offset = if (previous == null) 0L else part.length()
        val complete = open(offset, previous?.etag).use { response ->
            checkActive()
            val resource = resumeKey(response.request.url.toString())
            val etag = response.strongEtag()
            val identity = response.header("Content-Encoding")?.equals("identity", true) != false
            val append = previous != null && response.code == 206 && identity &&
                previous.resource == resource && previous.etag == etag && response.matchesRemainder(offset, previous.size)
            val full = response.code == 200 && identity && response.header("Content-Range") == null
            if (!append && !full) {
                if (previous != null && response.code in listOf(200, 206, 416)) return@use false
                throw IOException("Unexpected download response: HTTP ${response.code}")
            }
            val total = if (append) checkNotNull(previous).size else response.body.contentLength()
            var position = if (append) offset else 0L
            if (!append) {
                // Invalidate the old data before storing new response metadata.
                remove(part)
                remove(validator)
                if (etag != null && total > 0) validator.writeText("$resource\n$etag\n$total")
            }
            FileOutputStream(part, append).use { output ->
                onProgress(position, total)
                val input = response.body.byteStream()
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    checkActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (total >= 0 && read > total - position) {
                        remove(validator)
                        throw IOException("Response is larger than expected")
                    }
                    output.write(buffer, 0, read)
                    position += read
                    if (position < total) onProgress(position, total)
                }
                output.fd.sync()
            }
            if (position == 0L || (total >= 0 && position != total)) {
                throw IOException("Download ended after $position of $total bytes")
            }
            true
        }
        if (complete) {
            checkActive()
            remove(validator)
            if (!part.renameTo(target)) throw IOException("Cannot publish $target")
            return target
        }
        remove(part)
        remove(validator)
        saved = null
    }
}

/** Writes to a private .part file. Callers serialize access to the destination. */
internal fun downloadResumable(
    target: File,
    expected: ExpectedFile,
    open: (offset: Long) -> Response,
    onProgress: (Long) -> Unit = {},
    checkActive: () -> Unit = {},
): File {
    val dir = checkNotNull(target.parentFile)
    if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Cannot create $dir")
    val part = resumableDownloadPart(target)
    fun discardPartial() {
        if (part.exists() && !part.delete()) throw IOException("Cannot discard $part")
    }
    fun publish(): File {
        verifyFile(part, expected)
        checkActive()
        if (target.exists() && !target.delete()) throw IOException("Cannot replace $target")
        if (!part.renameTo(target)) throw IOException("Cannot publish $target")
        onProgress(expected.size)
        return target
    }

    if (part.length() > expected.size) discardPartial()
    if (part.isFile && part.length() == expected.size) {
        try {
            return publish()
        } catch (_: DownloadVerificationException) {
            discardPartial()
        }
    }

    var offset = part.length()
    try {
        while (true) {
            checkActive()
            val restart = open(offset).use { response ->
                checkActive()
                val identity = response.header("Content-Encoding")?.equals("identity", ignoreCase = true) != false
                val start = when {
                    response.code == 200 && identity && response.header("Content-Range") == null -> 0L
                    offset > 0 && response.code == 206 && identity && response.matchesRemainder(offset, expected.size) -> offset
                    offset > 0 && (response.code == 200 || response.code == 206 || response.code == 416) -> return@use true
                    else -> throw IOException("Unexpected download response: HTTP ${response.code}")
                }
                val body = response.body
                if (body.contentLength() > expected.size - start) {
                    throw DownloadVerificationException(DownloadVerificationException.Reason.SIZE_MISMATCH, "Response is larger than expected")
                }
                var position = start
                FileOutputStream(part, start > 0).use { output ->
                    onProgress(position)
                    val input = body.byteStream()
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        checkActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read > expected.size - position) {
                            throw DownloadVerificationException(DownloadVerificationException.Reason.SIZE_MISMATCH, "Downloaded more than expected")
                        }
                        output.write(buffer, 0, read)
                        position += read
                        // Do not show 100% before the size and hash are verified.
                        if (position < expected.size) onProgress(position)
                    }
                    output.fd.sync()
                }
                if (position != expected.size) throw IOException("Download ended after $position of ${expected.size} bytes")
                false
            }
            if (!restart) return publish()
            // The server does not recognize the saved range. Retry once without Range.
            discardPartial()
            offset = 0
        }
    } catch (e: DownloadVerificationException) {
        // A bad file must not be carried over to the next retry.
        discardPartial()
        throw e
    }
}
