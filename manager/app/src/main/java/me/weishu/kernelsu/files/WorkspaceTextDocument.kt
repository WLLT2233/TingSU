package me.weishu.kernelsu.files

import java.io.EOFException
import java.io.File
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.security.MessageDigest

internal fun workspaceBackupName(name: String, token: String, alternate: Boolean): String =
    (name + ".bak").takeIf { !alternate && workspaceValidName(it) } ?: ".tingsu-backup-$token.bak"

internal fun workspaceTextCommitCommand(path: String, value: String): List<String> {
    val (digest, payload, token) = value.split(':').also { require(it.size == 3) }
    val sha = Regex("[0-9a-f]{64}")
    require(digest.matches(sha) && payload.matches(sha) && token.matches(Regex("[0-9a-f]{32}")))
    require(path == workspaceAbsolutePath(path) && path != "/")
    // These are paths on the device, not paths on the JVM test host.
    val parent = path.substringBeforeLast('/') + "/"
    val name = path.substringAfterLast('/')
    val backup = parent + workspaceBackupName(name, token, alternate = false)
    val alternate = parent + workspaceBackupName(name, token, alternate = true)
    val script = """
        set -e
        src=$1; tmp=$2; expected=$3; payload=$4; backup=$5; alternate=$6; used_alternate=0
        stamp() { /system/bin/stat -c '%d:%i:%a:%u:%g:%h:%s:%y:%z' "${'$'}src"; }
        metadata() { /system/bin/stat -c '%a:%u:%g' "$1"; }
        digest() { result=$(/system/bin/sha256sum < "$1") || return; printf '%s' "${'$'}{result%% *}"; }
        [ -f "${'$'}src" ] && [ ! -L "${'$'}src" ] && [ -d "${'$'}tmp" ] && [ ! -L "${'$'}tmp" ] || exit 1
        before=$(stamp)
        mode=$(/system/bin/stat -c %a "${'$'}src")
        links=$(/system/bin/stat -c %h "${'$'}src")
        [ "${'$'}links" = 1 ] && [ "$((0${'$'}mode & 06000))" -eq 0 ] || {
            echo 'Refusing to replace a multiply linked or set-ID file' >&2; exit 1;
        }
        [ -f "${'$'}tmp/content" ] && [ ! -L "${'$'}tmp/content" ] || exit 1
        /system/bin/cp -a --preserve=all -- "${'$'}src" "${'$'}tmp/original"
        [ "$(digest "${'$'}tmp/original")" = "${'$'}expected" ] || exit 73
        [ "$(stamp)" = "${'$'}before" ] || exit 73
        /system/bin/cp -a --preserve=all -- "${'$'}tmp/original" "${'$'}tmp/replacement"
        /system/bin/cat "${'$'}tmp/content" > "${'$'}tmp/replacement"
        [ "$(digest "${'$'}tmp/replacement")" = "${'$'}payload" ] || exit 1
        [ "$(metadata "${'$'}tmp/replacement")" = "$(metadata "${'$'}src")" ] || exit 1
        if [ -e "${'$'}backup" ] || [ -L "${'$'}backup" ]; then backup=${'$'}alternate; used_alternate=1; fi
        /system/bin/mv -nT -- "${'$'}tmp/original" "${'$'}backup"
        [ ! -e "${'$'}tmp/original" ] || exit 1
        [ ! -L "${'$'}src" ] && [ "$(stamp)" = "${'$'}before" ] || exit 73
        /system/bin/mv -T -- "${'$'}tmp/replacement" "${'$'}src"
        [ ! -e "${'$'}tmp/replacement" ] && [ "$(digest "${'$'}src")" = "${'$'}payload" ] || exit 1
        printf 'backup=%s\n' "${'$'}used_alternate"
    """.trimIndent()
    return listOf("/system/bin/sh", "-c", script, "save-text", path,
        parent + ".tingsu-edit-$token", digest, payload, backup, alternate)
}

internal fun ByteArray.workspaceHex(): String = joinToString("") { "%02x".format(it.toInt() and 0xff) }

internal const val WORKSPACE_EDIT_SECTION_BYTES = 32 * 1024

internal data class WorkspaceTextSection(val offset: Long, val size: Int, val firstLine: Int)
internal data class WorkspaceTextPage(val text: String, val validUtf8: Boolean)

internal class WorkspaceTextDocument(
    val snapshot: File,
    val sections: List<WorkspaceTextSection>,
    val digest: String,
) {
    fun page(index: Int): WorkspaceTextPage {
        val section = sections[index]
        val bytes = ByteArray(section.size)
        RandomAccessFile(snapshot, "r").use { input ->
            input.seek(section.offset)
            input.readFully(bytes)
        }
        return try {
            val text = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
            WorkspaceTextPage(text, '\u0000' !in text)
        } catch (_: CharacterCodingException) {
            WorkspaceTextPage(bytes.toString(Charsets.UTF_8), false)
        }
    }

    fun writeReplacement(index: Int, value: String, output: OutputStream) {
        val section = sections[index]
        val replacement = value.toByteArray(Charsets.UTF_8)
        require(replacement.size <= WORKSPACE_TEXT_LIMIT && '\u0000' !in value && page(index).validUtf8)
        snapshot.inputStream().buffered().use { original ->
            val buffer = ByteArray(64 * 1024)
            var left = section.offset
            while (left > 0) {
                val size = original.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
                if (size < 0) throw EOFException()
                output.write(buffer, 0, size)
                left -= size
            }
            var skipped = 0L
            while (skipped < section.size) {
                val size = original.skip(section.size - skipped)
                if (size <= 0) throw EOFException()
                skipped += size
            }
            output.write(replacement)
            original.copyTo(output, buffer.size)
        }
    }
}

internal fun indexWorkspaceText(snapshot: File, sectionBytes: Int = WORKSPACE_EDIT_SECTION_BYTES): WorkspaceTextDocument {
    require(sectionBytes >= 8)
    val sections = mutableListOf<WorkspaceTextSection>()
    val digest = MessageDigest.getInstance("SHA-256")
    RandomAccessFile(snapshot, "r").use { input ->
        val buffer = ByteArray(sectionBytes + 1)
        var offset = 0L
        var line = 1
        do {
            input.seek(offset)
            val count = minOf(input.length() - offset, buffer.size.toLong()).toInt()
            input.readFully(buffer, 0, count)
            var end = minOf(count, sectionBytes)
            if (count > sectionBytes) {
                // Keep normal lines together. Very long lines are split at UTF-8 character boundaries.
                val lineBreak = (end - 1 downTo end / 2).firstOrNull { buffer[it] == 10.toByte() }
                if (lineBreak != null) end = lineBreak + 1
                else {
                    var aligned = end
                    while (aligned > end - 4 && buffer[aligned].toInt() and 0xc0 == 0x80) aligned--
                    if (aligned > end - 4) end = aligned
                }
            }
            sections += WorkspaceTextSection(offset, end, line)
            digest.update(buffer, 0, end)
            for (index in 0 until end) if (buffer[index] == 10.toByte()) line++
            offset += end
        } while (offset < input.length())
    }
    return WorkspaceTextDocument(snapshot, sections, digest.digest().workspaceHex())
}
