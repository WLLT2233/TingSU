package me.weishu.kernelsu.files

import android.content.Context
import android.os.Binder
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.annotation.Keep
import java.io.File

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
            .map { (if (it.directory) "D" else "F") + it.name }.toTypedArray()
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

    override fun destroy() {
        // Shizuku uses the service identity for lifecycle calls.
        if (Binder.getCallingUid() == android.os.Process.myUid() || Binder.getCallingUid() == managerUid) {
            android.os.Process.killProcess(android.os.Process.myPid())
        }
    }
}
