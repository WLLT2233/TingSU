package me.weishu.kernelsu.ui.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.data.registry.RegistryDownloadStore
import me.weishu.kernelsu.data.registry.verifyFile
import java.io.File
import java.io.IOException

internal const val APK_MIME_TYPE = "application/vnd.android.package-archive"

internal fun managerUpdateRoot(context: Context): File = File(context.cacheDir, "manager_updates")

internal fun managerUpdateFile(context: Context, apk: ManagerApk): File = File(
    File(managerUpdateRoot(context), RegistryDownloadStore.dirNameFor(apk.expected)),
    RegistryDownloadStore.sanitizeFileName(apk.fileName),
)

/** Returns false when Android asks the user to allow this install source first. */
internal suspend fun requestManagerApkInstall(context: Context, apk: ManagerApk, versionCode: Int): Boolean {
    val packageManager = context.packageManager
    if (!packageManager.canRequestPackageInstalls()) {
        context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", context.packageName, null)))
        return false
    }
    val file = managerUpdateFile(context, apk)
    val uri = withContext(Dispatchers.IO) {
        verifyFile(file, apk.expected)
        val archive = packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        if (archive == null || archive.packageName != context.packageName || archive.longVersionCode != versionCode.toLong()) {
            throw IOException("APK package or version does not match this update")
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
    // Android verifies the signing certificate and asks the user to confirm the upgrade.
    context.startActivity(Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, APK_MIME_TYPE)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    })
    return true
}
