package me.weishu.kernelsu.files

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.Locale
import java.time.Instant

internal const val WORKSPACE_TEXT_LIMIT = 128 * 1024
private const val COMMAND_OUTPUT_LIMIT = 32 * 1024

internal enum class WorkspaceFileType { Text, Script, Apk, Zip, Image, Other }

internal fun workspaceFileType(path: String): WorkspaceFileType = when (File(path).extension.lowercase(Locale.ROOT)) {
    "sh" -> WorkspaceFileType.Script
    "txt", "log", "md", "conf", "ini", "prop", "json", "xml", "yaml", "yml", "csv" -> WorkspaceFileType.Text
    "apk" -> WorkspaceFileType.Apk
    "zip", "jar" -> WorkspaceFileType.Zip
    "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "avif" -> WorkspaceFileType.Image
    else -> WorkspaceFileType.Other
}

internal fun workspaceAbsolutePath(value: String): String? {
    if (!value.startsWith('/') || '\u0000' in value || value.length > 4096) return null
    val parts = ArrayDeque<String>()
    for (part in value.split('/')) when (part) {
        "", "." -> Unit
        ".." -> if (parts.isNotEmpty()) parts.removeLast() else Unit
        else -> parts.addLast(part)
    }
    return parts.joinToString("/", prefix = "/")
}

internal fun workspaceValidName(value: String): Boolean =
    value.isNotBlank() && value != "." && value != ".." && '/' !in value && '\u0000' !in value &&
        value.toByteArray(Charsets.UTF_8).size <= 255

internal fun workspaceValidMode(value: String): Boolean = Regex("[0-7]{3,4}").matches(value)

internal fun workspaceModeArgument(value: String): String {
    require(workspaceValidMode(value)) { "Invalid octal mode" }
    return value.padStart(4, '0')
}

internal fun workspaceBatchPaths(paths: List<String>): List<String> {
    require(paths.all { it != "/" && it == workspaceAbsolutePath(it) })
    val unique = paths.toSet()
    return unique.filter { path ->
        var end = path.lastIndexOf('/')
        while (end > 0 && path.substring(0, end) !in unique) end = path.lastIndexOf('/', end - 1)
        end == 0
    }
}

internal enum class WorkspaceOperation {
    Properties, Mode, Ownership, Modified, Rename, NewFile, NewFolder, Delete, DeleteSummary, Copy, Move,
    Compress, Extract, Checksum, EditTemporary, EditCommit;

    fun command(path: String, value: String): List<String> {
        require(path == workspaceAbsolutePath(path)) { "Invalid absolute path" }
        return when (this) {
            Properties -> listOf("/system/bin/stat", "-c", "%a|%u|%g|%s|%Y|%F", path)
            Mode -> {
                val mode = workspaceModeArgument(value.substringBefore(':'))
                val apply = when (value.substringAfter(':', "")) {
                    "" -> ""
                    "f" -> "-type f"
                    "d" -> "-type d"
                    "fd" -> "\\( -type f -o -type d \\)"
                    else -> error("Invalid recursion scope")
                }
                require(apply.isEmpty() || path != "/") { "Cannot recursively change the filesystem root" }
                val checkChild = """
                    mode=$1; device=$2; shift 2; failed=0
                    for child do
                        [ ! -L "${'$'}child" ] || continue
                        childdev=$(/system/bin/stat -c %d "${'$'}child") || { failed=1; continue; }
                        [ "${'$'}childdev" = "${'$'}device" ] || continue
                        /system/bin/chmod "${'$'}mode" "${'$'}child" || { failed=1; continue; }
                        actual=$(/system/bin/stat -c %a "${'$'}child") || { failed=1; continue; }
                        [ "$((0${'$'}actual))" -eq "$((mode))" ] || { printf 'Mode unchanged: %s\n' "${'$'}child" >&2; failed=1; }
                    done
                    exit "${'$'}failed"
                """.trimIndent()
                val children = if (apply.isEmpty()) "" else
                    "[ -d \"$2\" ] || exit 1; device=$(/system/bin/stat -c %d \"$2\") || exit; " +
                        "/system/bin/find \"$2\" -xdev -mindepth 1 -depth $apply -exec /system/bin/sh -c " +
                        workspaceShellQuote(checkChild) + " chmod-child \"$1\" \"\$device\" {} + || exit 1; "
                listOf("/system/bin/sh", "-c",
                    "[ ! -L \"$2\" ] || { echo 'Cannot change permissions on a symbolic link' >&2; exit 1; }; " +
                        children + "/system/bin/chmod \"$1\" \"$2\" || exit; " +
                        "actual=$(/system/bin/stat -c %a \"$2\") || exit; " +
                        "[ \"\$((0\$actual))\" -eq \"\$(($1))\" ] || " +
                        "{ printf 'Requested %s, but storage kept %s. This filesystem may fix Unix permissions.\\n' \"$1\" \"\$actual\" >&2; exit 1; }",
                    "chmod", mode, path)
            }
            Ownership -> {
                require(workspaceValidOwnership(value)) { "Invalid UID or GID" }
                listOf("/system/bin/chown", "-h", value, path)
            }
            Modified -> {
                val seconds = requireNotNull(value.toLongOrNull()?.takeIf { it in 0..253402300799L }) { "Invalid modification time" }
                listOf("/system/bin/sh", "-c",
                    "/system/bin/touch -c -h -m -d \"$2\" -- \"$1\" && [ \"$(/system/bin/stat -c %Y \"$1\")\" = \"$3\" ]",
                    "modified", path, Instant.ofEpochSecond(seconds).toString(), seconds.toString())
            }
            Rename -> {
                require(workspaceValidName(value)) { "Invalid name" }
                val target = File(requireNotNull(File(path).parent), value).path
                listOf("/system/bin/sh", "-c", "[ ! -e \"$2\" ] && [ ! -L \"$2\" ] && /system/bin/mv -n \"$1\" \"$2\" && [ ! -e \"$1\" ] && [ ! -L \"$1\" ]", "rename", path, target)
            }
            NewFile -> {
                require(workspaceValidName(value)) { "Invalid file name" }
                listOf("/system/bin/sh", "-c", "set -C; [ ! -L \"$1\" ] && : > \"$1\"", "create", File(path, value).path)
            }
            NewFolder -> {
                require(workspaceValidName(value)) { "Invalid folder name" }
                listOf("/system/bin/mkdir", File(path, value).path)
            }
            Delete -> {
                require(path != "/") { "Cannot delete the filesystem root" }
                listOf("/system/bin/sh", "-c",
                    "/system/bin/find \"$1\" -xdev -depth -delete || exit; " +
                        "[ ! -e \"$1\" ] && [ ! -L \"$1\" ] || { echo 'Could not delete the full selection' >&2; exit 1; }",
                    "delete", path)
            }
            DeleteSummary -> listOf("/system/bin/sh", "-c",
                "set -o pipefail; /system/bin/find \"$1\" -xdev -exec /system/bin/stat -c '%f %s' {} + | " +
                    "{ b=0 f=0 d=0; while read -r mode size; do case \"\$mode\" in " +
                    "4*) d=\$((d+1));; 8*) f=\$((f+1)); b=\$((b+size));; *) f=\$((f+1));; esac; done; " +
                    "printf '%s %s %s\\n' \"\$b\" \"\$f\" \"\$d\"; }",
                "summary", path)
            Copy, Move -> {
                require(value == workspaceAbsolutePath(value)) { "Invalid destination" }
                require(path != "/") { "Cannot transfer the filesystem root" }
                val command = if (this == Copy) "/system/bin/cp -RP -nT" else "/system/bin/mv -nT"
                val check = if (this == Move) " && [ ! -e \"$1\" ] && [ ! -L \"$1\" ]" else ""
                listOf("/system/bin/sh", "-c",
                    "src=$(/system/bin/realpath \"$1\") || exit; dir=$(/system/bin/realpath \"$2\") || exit; " +
                        "case \"\$dir/\" in \"\$src/\"*) exit 1;; esac; dest=\"\$dir/\$3\"; " +
                        "[ ! -e \"\$dest\" ] && [ ! -L \"\$dest\" ] || { echo 'Destination already exists'; exit 1; }; " +
                        "$command -- \"$1\" \"\$dest\"$check",
                    "transfer", path, value, File(path).name)
            }
            Compress, Extract -> error("ZIP operations must use the workspace archive reader")
            EditTemporary -> {
                require(value.matches(Regex("\\.tingsu-edit-[0-9a-f]{32}")))
                listOf("/system/bin/sh", "-c", "umask 077; exec /system/bin/mkdir -- \"$1\"", "editor-temp", File(path, value).path)
            }
            EditCommit -> workspaceTextCommitCommand(path, value)
            Checksum -> listOf("/system/bin/sh", "-c", "if command -v sha256sum >/dev/null 2>&1; then sha256sum \"$1\"; else toybox sha256sum \"$1\"; fi", "sha256sum", path)
        }
    }
}

internal fun workspaceShellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

internal data class WorkspaceCommandResult(val exitCode: Int, val output: String) {
    fun requireSuccess(): String {
        if (exitCode != 0) throw IOException(output.ifBlank { "Exit code: $exitCode" })
        return output
    }
}

internal fun runWorkspaceCommand(command: List<String>): WorkspaceCommandResult {
    val process = ProcessBuilder(command).redirectErrorStream(true).start()
    return try {
        process.outputStream.close()
        val output = process.inputStream.use { stream ->
            val first = stream.workspaceReadUpTo(COMMAND_OUTPUT_LIMIT)
            val truncated = stream.read() != -1
            if (truncated) {
                val buffer = ByteArray(4096)
                while (stream.read(buffer) != -1) { }
            }
            first.toString(Charsets.UTF_8) + if (truncated) " [output truncated]" else ""
        }
        WorkspaceCommandResult(process.waitFor(), output)
    } finally {
        process.destroy()
    }
}

internal data class WorkspaceProperties(
    val mode: String,
    val uid: String,
    val gid: String,
    val bytes: Long,
    val modified: Long,
    val type: String,
)

internal fun workspaceValidOwnership(value: String): Boolean =
    value.split(':').let { ids -> ids.size == 2 && ids.all { it.isNotEmpty() && it.all { c -> c in '0'..'9' } && it.toIntOrNull() != null } }

internal data class WorkspaceDeleteSummary(val bytes: Long, val files: Int, val directories: Int)

internal fun parseWorkspaceDeleteSummary(output: String): WorkspaceDeleteSummary {
    val (bytes, files, directories) = output.trim().split(' ').takeIf { it.size == 3 }
        ?: throw IOException("Cannot count files")
    return WorkspaceDeleteSummary(bytes.toLong(), files.toInt(), directories.toInt())
}

internal data class WorkspaceDirectorySummary(
    val files: Int,
    val directories: Int,
    val bytes: Long,
    val availableBytes: Long = 0L,
    val totalBytes: Long = 0L,
)

internal data class WorkspacePermissionBits(
    val ownerRead: Boolean, val ownerWrite: Boolean, val ownerExecute: Boolean,
    val groupRead: Boolean, val groupWrite: Boolean, val groupExecute: Boolean,
    val otherRead: Boolean, val otherWrite: Boolean, val otherExecute: Boolean,
    val setUid: Boolean, val setGid: Boolean, val sticky: Boolean,
) {
    fun mode(): String {
        var value = 0
        if (ownerRead) value = value or 0x100
        if (ownerWrite) value = value or 0x80
        if (ownerExecute) value = value or 0x40
        if (groupRead) value = value or 0x20
        if (groupWrite) value = value or 0x10
        if (groupExecute) value = value or 0x08
        if (otherRead) value = value or 0x04
        if (otherWrite) value = value or 0x02
        if (otherExecute) value = value or 0x01
        if (setUid) value = value or 0x800
        if (setGid) value = value or 0x400
        if (sticky) value = value or 0x200
        return value.toString(8).padStart(if (setUid || setGid || sticky) 4 else 3, '0')
    }

    fun symbolic(): String {
        fun triad(read: Boolean, write: Boolean, execute: Boolean, special: Boolean, specialChar: Char): String =
            buildString {
                append(if (read) 'r' else '-')
                append(if (write) 'w' else '-')
                append(if (special) (if (execute) specialChar else specialChar.uppercaseChar()) else if (execute) 'x' else '-')
            }
        return triad(ownerRead, ownerWrite, ownerExecute, setUid, 's') +
            triad(groupRead, groupWrite, groupExecute, setGid, 's') +
            triad(otherRead, otherWrite, otherExecute, sticky, 't')
    }
}

internal fun workspacePermissionBits(mode: String): WorkspacePermissionBits {
    val value = mode.toIntOrNull(8) ?: 0
    return WorkspacePermissionBits(
        value and 0x100 != 0, value and 0x80 != 0, value and 0x40 != 0,
        value and 0x20 != 0, value and 0x10 != 0, value and 0x08 != 0,
        value and 0x04 != 0, value and 0x02 != 0, value and 0x01 != 0,
        value and 0x800 != 0, value and 0x400 != 0, value and 0x200 != 0,
    )
}

internal fun parseWorkspaceProperties(value: String): WorkspaceProperties {
    val fields = value.trim().split('|')
    if (fields.size != 6) throw IOException("Invalid file attributes")
    val mode = fields[0].padStart(3, '0')
    if (!workspaceValidMode(mode)) throw IOException("Invalid file permissions")
    return WorkspaceProperties(mode, fields[1], fields[2], fields[3].toLong(), fields[4].toLong(), fields[5])
}

internal data class WorkspaceText(val content: String, val truncated: Boolean)

private fun InputStream.workspaceReadUpTo(limit: Int): ByteArray {
    val bytes = ByteArray(limit)
    var size = 0
    while (size < limit) {
        val count = read(bytes, size, limit - size)
        if (count < 0) break
        size += count
    }
    return bytes.copyOf(size)
}

internal fun readWorkspaceText(input: InputStream): WorkspaceText {
    val bytes = input.workspaceReadUpTo(WORKSPACE_TEXT_LIMIT + 1)
    return WorkspaceText(bytes.copyOfRange(0, minOf(bytes.size, WORKSPACE_TEXT_LIMIT)).toString(Charsets.UTF_8),
        bytes.size > WORKSPACE_TEXT_LIMIT)
}

internal data class WorkspaceZipEntry(val name: String, val directory: Boolean, val size: Long)
