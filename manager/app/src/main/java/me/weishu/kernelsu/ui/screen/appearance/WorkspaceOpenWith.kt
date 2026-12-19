package me.weishu.kernelsu.ui.screen.appearance

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.files.WorkspaceAccessError
import me.weishu.kernelsu.files.WorkspaceBackend
import me.weishu.kernelsu.files.WorkspaceFileType
import me.weishu.kernelsu.files.workspaceFileType
import me.weishu.kernelsu.files.workspaceShellQuote
import me.weishu.kernelsu.ui.util.APK_MIME_TYPE
import me.weishu.kernelsu.ui.util.withNewRootShell

internal enum class WorkspaceOpenChoice(val label: Int) {
    Text(R.string.workspace_edit_text), Zip(R.string.workspace_open_zip), Image(R.string.workspace_open_image),
    Script(R.string.workspace_run_script), Apk(R.string.workspace_apk_info), External(R.string.workspace_open_external),
}

@Composable
internal fun WorkspaceOpenWithDialog(tool: WorkspaceTool.OpenWith, dismiss: () -> Unit, open: (WorkspaceOpenChoice) -> Unit) {
    val type = workspaceFileType(tool.path)
    val choices = buildList {
        add(WorkspaceOpenChoice.Text)
        add(WorkspaceOpenChoice.Zip)
        add(WorkspaceOpenChoice.Image)
        if (type == WorkspaceFileType.Script) add(WorkspaceOpenChoice.Script)
        if (type == WorkspaceFileType.Apk) add(WorkspaceOpenChoice.Apk)
        add(WorkspaceOpenChoice.External)
    }
    AppearanceDialog(stringResource(R.string.workspace_open_with), dismiss, stringResource(R.string.close), dismiss) {
        choices.forEach { choice -> AppearanceChoice(stringResource(choice.label), onClick = { open(choice) }) }
    }
}

internal data class WorkspaceApkInfo(val file: File, val label: String, val packageName: String, val versionName: String,
    val versionCode: Long, val minSdk: Int, val targetSdk: Int)

internal suspend fun readWorkspaceApk(context: Context, file: File): WorkspaceApkInfo = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    @Suppress("DEPRECATION")
    val info = pm.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
        ?: throw IOException(context.getString(R.string.workspace_apk_invalid))
    val app = info.applicationInfo ?: throw IOException(context.getString(R.string.workspace_apk_invalid))
    if (info.signingInfo?.apkContentsSigners.isNullOrEmpty()) throw IOException(context.getString(R.string.workspace_apk_invalid))
    app.sourceDir = file.absolutePath
    app.publicSourceDir = file.absolutePath
    WorkspaceApkInfo(file, app.loadLabel(pm).toString(), info.packageName, info.versionName.orEmpty(),
        info.longVersionCode, app.minSdkVersion, app.targetSdkVersion)
}

internal suspend fun installWorkspaceApkWithRoot(context: Context, apk: WorkspaceApkInfo) = withContext(Dispatchers.IO) {
    val current = readWorkspaceApk(context, apk.file)
    if (current != apk) throw IOException(context.getString(R.string.workspace_apk_invalid))
    withNewRootShell(globalMnt = true) {
        if (!isRoot) throw WorkspaceAccessError(R.string.workspace_no_root)
        // Android PackageManager still checks signatures, version, APK structure and device policy.
        val userId = android.os.Process.myUid() / 100_000 // Android PER_USER_RANGE.
        val result = newJob().add("/system/bin/pm install --user $userId -r -S ${apk.file.length()} < ${workspaceShellQuote(apk.file.path)} 2>&1")
            .to(ArrayList(), null).exec()
        if (!result.isSuccess || result.out.none { it.trim() == "Success" }) {
            throw IOException(result.out.joinToString("\n").ifBlank { context.getString(R.string.workspace_apk_install_failed) })
        }
    }
}

internal fun openWorkspaceApkInstaller(context: Context, apk: WorkspaceApkInfo) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk.file)
    context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, APK_MIME_TYPE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}

@Composable
internal fun WorkspaceApkDialog(tool: WorkspaceTool.Apk, installing: Boolean, dismiss: () -> Unit, install: (Boolean) -> Unit) {
    val apk = tool.data
    val root = tool.backend == WorkspaceBackend.Root
    val close = { if (!installing) dismiss() }
    AppearanceDialog(apk.label, close, stringResource(if (root) R.string.workspace_install_with_root else R.string.workspace_install_apk),
        { install(root) }, stringResource(android.R.string.cancel), confirmEnabled = !installing) {
        Column(Modifier.heightIn(max = 310.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppearanceCopy(apk.packageName)
            AppearanceCopy("${apk.versionName} (${apk.versionCode}) · ${formatWorkspaceBytes(apk.file.length())}")
            AppearanceCopy(stringResource(R.string.workspace_apk_sdk, apk.minSdk, apk.targetSdk))
            if (installing) LinearProgressIndicator()
            if (root) {
                AppearanceCopy(stringResource(R.string.workspace_install_root_notice))
                AppearanceAction(stringResource(R.string.workspace_install_with_system), { install(false) }, enabled = !installing)
            }
        }
    }
}
