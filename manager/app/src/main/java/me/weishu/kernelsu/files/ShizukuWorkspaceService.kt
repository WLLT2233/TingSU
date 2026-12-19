package me.weishu.kernelsu.files

import android.content.Context
import android.os.Binder
import android.os.Bundle
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import androidx.annotation.Keep
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

internal fun openWorkspaceOutput(path: String, create: Boolean): ParcelFileDescriptor {
    require(path == workspaceAbsolutePath(path))
    val base = OsConstants.O_WRONLY or OsConstants.O_NOFOLLOW or OsConstants.O_NONBLOCK
    val flags = if (create) base or OsConstants.O_CREAT or OsConstants.O_EXCL else base
    val fd = Os.open(path, flags, 0x180)
    return try {
        check(OsConstants.S_ISREG(Os.fstat(fd).st_mode)) { "Not a regular file" }
        if (!create) Os.ftruncate(fd, 0)
        ParcelFileDescriptor.dup(fd)
    } finally {
        Os.close(fd)
    }
}

@Keep // Instantiated from the manager APK by Shizuku, not by Android's ServiceManager.
class ShizukuWorkspaceService(context: Context) : IWorkspaceFiles.Stub() {
    private val managerUid = context.applicationInfo.uid

    private fun checkCaller() {
        check(Binder.getCallingUid() == managerUid) { "Not the TingSU manager" }
    }

    override fun listPage(path: String, offset: Int): Array<String> {
        checkCaller()
        require(offset >= 0)
        return listWorkspaceDirectory(File(path)).drop(offset).take(WORKSPACE_PAGE_SIZE)
            .map { (if (it.directory) "D" else "F") + ":" + it.bytes + ":" + it.modified + ":" + it.name }.toTypedArray()
    }

    override fun openFile(path: String): ParcelFileDescriptor {
        checkCaller()
        val file = File(path).canonicalFile
        check(file.isFile) { "Not a regular file" }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun operate(operation: String, path: String, value: String): Bundle {
        checkCaller()
        val command = WorkspaceOperation.valueOf(operation).command(path, value)
        val result = runWorkspaceCommand(command)
        return Bundle().apply {
            putInt("code", result.exitCode)
            putString("output", result.output)
        }
    }

    override fun openOutput(path: String, create: Boolean): ParcelFileDescriptor {
        checkCaller()
        return openWorkspaceOutput(path, create)
    }

    override fun startScript(path: String, arguments: Array<String>, shell: Boolean, stdin: ParcelFileDescriptor,
        stdout: ParcelFileDescriptor, owner: IBinder): IWorkspaceScript {
        val source = ParcelFileDescriptor.AutoCloseInputStream(stdin)
        val sink = ParcelFileDescriptor.AutoCloseOutputStream(stdout)
        try {
            checkCaller()
            val command = if (shell) workspaceInteractiveCommand(path) else workspaceScriptCommand(path, arguments.toList(), busybox = false)
            val script = LocalWorkspaceScriptSession(ProcessBuilder(command).redirectErrorStream(true).start())
            val stopped = AtomicBoolean(false)
            fun close() {
                if (!stopped.compareAndSet(false, true)) return
                script.stop()
                runCatching { source.close() }
                runCatching { sink.close() }
            }
            val death = IBinder.DeathRecipient { close() }
            try {
                owner.linkToDeath(death, 0)
                thread(name = "workspace-script-input", isDaemon = true) {
                    try {
                        script.input.use { input ->
                            source.use { pipe ->
                                val buffer = ByteArray(4096)
                                while (true) {
                                    val count = pipe.read(buffer)
                                    if (count < 0) break
                                    input.write(buffer, 0, count)
                                    input.flush()
                                }
                            }
                        }
                    } catch (_: IOException) { /* The session or pipe closed. */ }
                }
                thread(name = "workspace-script-output", isDaemon = true) {
                    try {
                        sink.use { script.output.use { output -> output.copyTo(it) } }
                    } catch (_: IOException) { /* The manager stopped reading. */ }
                }
                return object : IWorkspaceScript.Stub() {
                    override fun awaitExit(): Int {
                        checkCaller()
                        return script.waitFor()
                    }

                    override fun stop() {
                        checkCaller()
                        owner.unlinkToDeath(death, 0)
                        close()
                    }
                }
            } catch (e: Exception) {
                close()
                throw e
            }
        } catch (e: Exception) {
            runCatching { source.close() }
            runCatching { sink.close() }
            throw e
        }
    }

    override fun destroy() {
        // Shizuku uses the service identity for lifecycle calls.
        if (Binder.getCallingUid() == android.os.Process.myUid() || Binder.getCallingUid() == managerUid) {
            android.os.Process.killProcess(android.os.Process.myPid())
        }
    }
}
