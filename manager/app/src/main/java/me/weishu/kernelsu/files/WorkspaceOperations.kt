package me.weishu.kernelsu.files

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.Locale

internal const val WORKSPACE_TEXT_LIMIT = 128 * 1024
private const val COMMAND_OUTPUT_LIMIT = 32 * 1024

internal enum class WorkspaceFileType { Text, Script, Apk, Zip, Other }

internal fun workspaceFileType(path: String): WorkspaceFileType = when (File(path).extension.lowercase(Locale.ROOT)) {
    "sh" -> WorkspaceFileType.Script
    "txt", "log", "md", "conf", "ini", "prop", "json", "xml", "yaml", "yml", "csv" -> WorkspaceFileType.Text
    "apk" -> WorkspaceFileType.Apk
    "zip" -> WorkspaceFileType.Zip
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

internal enum class WorkspaceOperation {
    Properties, Mode, Rename, NewFolder, Script;

    fun command(path: String, value: String): List<String> {
        require(path == workspaceAbsolutePath(path)) { "Invalid absolute path" }
        return when (this) {
            Properties -> listOf("/system/bin/stat", "-c", "%a %u %g %s %Y", path)
            Mode -> {
                require(workspaceValidMode(value)) { "Invalid octal mode" }
                listOf("/system/bin/sh", "-c", "[ ! -L \"\$2\" ] && exec /system/bin/chmod \"\$1\" \"\$2\"", "chmod", value, path)
            }
            Rename -> {
                require(workspaceValidName(value)) { "Invalid name" }
                val target = File(requireNotNull(File(path).parent), value).path
                listOf("/system/bin/sh", "-c", "[ ! -e \"\$2\" ] && [ ! -L \"\$2\" ] && " +
                    "/system/bin/mv -n \"\$1\" \"\$2\" && [ ! -e \"\$1\" ] && [ ! -L \"\$1\" ]", "rename", path, target)
            }
            NewFolder -> {
                require(workspaceValidName(value)) { "Invalid folder name" }
                listOf("/system/bin/mkdir", File(path, value).path)
            }
            Script -> {
                require(workspaceFileType(path) == WorkspaceFileType.Script) { "Select a .sh script" }
                listOf("/system/bin/sh", "-c",
                    "[ -f \"\$1\" ] && cd \"\$2\" && exec /system/bin/timeout -k 2 30 /system/bin/sh \"\$1\"",
                    "script", path, requireNotNull(File(path).parent))
            }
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
                while (stream.read(buffer) != -1) { /* Drain without retaining output. */ }
            }
            first.toString(Charsets.UTF_8) + if (truncated) "\n..." else ""
        }
        WorkspaceCommandResult(process.waitFor(), output)
    } finally {
        process.destroy()
    }
}

internal data class WorkspaceProperties(val mode: String, val uid: String, val gid: String, val bytes: Long, val modified: Long)

internal fun parseWorkspaceProperties(value: String): WorkspaceProperties {
    val fields = value.trim().split(Regex("\\s+"))
    if (fields.size != 5 || !workspaceValidMode(fields[0])) throw IOException("Invalid file attributes")
    return WorkspaceProperties(fields[0], fields[1], fields[2], fields[3].toLong(), fields[4].toLong())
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
