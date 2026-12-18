package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.markdown.MarkdownContent
import me.weishu.kernelsu.ui.screen.appearance.AppearanceAction
import me.weishu.kernelsu.ui.screen.appearance.AppearanceCopy
import me.weishu.kernelsu.ui.screen.appearance.AppearanceDialog
import me.weishu.kernelsu.ui.util.APK_MIME_TYPE
import me.weishu.kernelsu.ui.util.DownloadCompletionAction
import me.weishu.kernelsu.ui.util.DownloadManager
import me.weishu.kernelsu.ui.util.managerUpdateFile
import me.weishu.kernelsu.ui.util.module.LatestVersionInfo
import me.weishu.kernelsu.ui.util.requestManagerApkInstall

@Composable
internal fun rememberManagerUpdateDialog(version: LatestVersionInfo, beta: Boolean, openUrl: (String) -> Unit): () -> Unit {
    var show by rememberSaveable(version.downloadUrl) { mutableStateOf(false) }
    if (show) ManagerUpdateDialog(version, beta, openUrl) { show = false }
    return { show = true }
}

@Composable
private fun ManagerUpdateDialog(version: LatestVersionInfo, beta: Boolean, openUrl: (String) -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apk = version.managerApk
    val downloads by DownloadManager.downloads.collectAsStateWithLifecycle()
    val task = downloads.values.lastOrNull {
        apk != null && it.completionAction == DownloadCompletionAction.MANAGER_UPDATE && it.url == apk.url && it.expected == apk.expected
    }
    var installing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    val running = task?.status in listOf(DownloadManager.Status.PENDING, DownloadManager.Status.DOWNLOADING)
    val ready = !running && apk != null && managerUpdateFile(context, apk).let { it.isFile && it.length() == apk.expected.size }
    val failed = task?.status == DownloadManager.Status.FAILED && !ready
    val confirm = when {
        apk == null -> R.string.home_view_manager_release
        ready -> R.string.home_manager_install_apk
        failed -> R.string.home_manager_retry_download
        else -> R.string.home_manager_download_apk
    }
    AppearanceDialog(
        title = stringResource(if (beta) R.string.home_manager_beta_update_title else R.string.home_manager_update_title, version.versionName),
        onDismiss = close,
        cancelLabel = stringResource(R.string.close),
        confirmLabel = stringResource(confirm),
        confirmEnabled = !running && !installing,
        onConfirm = {
            error = null
            when {
                apk == null -> openUrl(version.downloadUrl)
                ready -> if (!installing) {
                    installing = true
                    scope.launch {
                        try {
                            val started = requestManagerApkInstall(context, apk, version.versionCode)
                            if (!started) error = R.string.home_manager_allow_install
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            error = R.string.home_manager_install_failed
                        } finally {
                            installing = false
                        }
                    }
                }
                !running -> DownloadManager.enqueue(
                    context, apk.url, apk.fileName, mimeType = APK_MIME_TYPE,
                    completionAction = DownloadCompletionAction.MANAGER_UPDATE, expected = apk.expected,
                )
                else -> Unit
            }
        },
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (running) {
                    val progress = task?.progress ?: 0
                    AppearanceCopy(stringResource(R.string.home_manager_download_progress, progress))
                    LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                } else if (failed) {
                    AppearanceCopy(stringResource(R.string.home_manager_download_failed))
                } else if (ready) {
                    AppearanceCopy(stringResource(R.string.home_manager_download_ready))
                }
                error?.let { AppearanceCopy(stringResource(it)) }
                if (version.changelog.isNotBlank()) {
                    Column(Modifier.heightIn(max = 220.dp)) { MarkdownContent(version.changelog, isMarkdown = true) }
                }
                if (apk != null) AppearanceAction(stringResource(R.string.home_manager_release_page), { openUrl(version.downloadUrl) })
            }
        },
    )
}
