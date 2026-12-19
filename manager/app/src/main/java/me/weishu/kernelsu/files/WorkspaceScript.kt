package me.weishu.kernelsu.files

import java.io.InputStream
import java.io.OutputStream

internal const val WORKSPACE_SCRIPT_ARGUMENT_LIMIT = 4_096

// One literal argument per line; spaces, quotes and shell metacharacters are data.
internal fun workspaceScriptArguments(text: String): List<String> = text.lineSequence().filter(String::isNotEmpty).toList()

internal fun workspaceInteractiveCommand(path: String): List<String> {
    require(path == workspaceAbsolutePath(path))
    return listOf("/system/bin/sh", "-c",
        "cd \"$1\" || exit; export TERM=dumb; exec /system/bin/toybox timeout -k 2 120 /system/bin/sh -i",
        "terminal", path)
}

internal fun workspaceScriptCommand(path: String, arguments: List<String>, busybox: Boolean): List<String> {
    require(path == workspaceAbsolutePath(path) && workspaceFileType(path) == WorkspaceFileType.Script)
    require(arguments.sumOf { it.length.toLong() + 1 } <= WORKSPACE_SCRIPT_ARGUMENT_LIMIT + 1L &&
        arguments.none { '\u0000' in it || '\r' in it || '\n' in it })
    val shell = if (busybox) "/data/adb/ksu/bin/busybox sh" else "/system/bin/sh"
    val check = if (busybox) {
        "[ -x /data/adb/ksu/bin/busybox ] || { echo 'TingSU BusyBox is not installed' >&2; exit 127; }; "
    } else ""
    return listOf("/system/bin/sh", "-c",
        "[ -f \"$1\" ] && [ -r \"$1\" ] || { echo 'Cannot read this script with the selected identity' >&2; exit 1; }; " +
            "cd \"$2\" || exit; " + check + "script=$1; shift 2; " +
            "exec /system/bin/toybox timeout -k 2 120 $shell \"\$script\" \"\$@\"",
        "script", path, path.substringBeforeLast('/').ifEmpty { "/" }) + arguments
}

internal fun workspaceRootScriptBootstrap(command: List<String>): String =
    "[ \"\$(/system/bin/id -u)\" = 0 ] || { echo 'Root access unavailable' >&2; exit 1; }; exec " +
        command.joinToString(" ", transform = ::workspaceShellQuote) + "\n"

internal interface WorkspaceScriptSession {
    val input: OutputStream
    val output: InputStream
    fun waitFor(): Int
    fun stop()
}

internal class LocalWorkspaceScriptSession(private val process: Process) : WorkspaceScriptSession {
    override val input: OutputStream get() = process.outputStream
    override val output: InputStream get() = process.inputStream
    override fun waitFor(): Int = process.waitFor()
    override fun stop() {
        if (process.isAlive) process.destroy()
        runCatching { output.close() }
        runCatching { input.close() }
    }
}
