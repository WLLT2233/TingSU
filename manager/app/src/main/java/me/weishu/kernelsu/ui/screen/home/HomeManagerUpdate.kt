package me.weishu.kernelsu.ui.screen.home

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.weishu.kernelsu.BuildConfig
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.component.markdown.MarkdownContent
import me.weishu.kernelsu.ui.screen.appearance.AppearanceAction
import me.weishu.kernelsu.ui.screen.appearance.AppearanceCopy
import me.weishu.kernelsu.ui.screen.appearance.AppearanceDialog
import me.weishu.kernelsu.ui.screen.appearance.AppearancePanel
import me.weishu.kernelsu.ui.util.APK_MIME_TYPE
import me.weishu.kernelsu.ui.util.DownloadCompletionAction
import me.weishu.kernelsu.ui.util.DownloadManager
import me.weishu.kernelsu.ui.util.managerUpdateFile
import me.weishu.kernelsu.ui.util.module.LatestVersionInfo
import me.weishu.kernelsu.ui.util.requestManagerApkInstall
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
    val separateApp = apk != null && apk.packageName != context.packageName
    val downloads by DownloadManager.downloads.collectAsStateWithLifecycle()
    val task = downloads.values.lastOrNull {
        apk != null && it.completionAction == DownloadCompletionAction.MANAGER_UPDATE && it.url == apk.url && it.expected == apk.expected
    }
    var installing by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    val pending = task?.status == DownloadManager.Status.PENDING
    val running = pending || task?.status == DownloadManager.Status.DOWNLOADING
    val ready = !running && apk != null && managerUpdateFile(context, apk).let { it.isFile && it.length() == apk.expected.size }
    val failed = task?.status == DownloadManager.Status.FAILED && !ready
    val confirm = when {
        apk == null -> R.string.home_view_manager_release
        installing -> R.string.home_manager_preparing_install
        running -> R.string.home_manager_downloading
        ready -> R.string.home_manager_install_apk
        failed -> R.string.home_manager_retry_download
        else -> R.string.home_manager_download_apk
    }
    val accent = when (LocalUiStyle.current) {
        UiStyle.Coui -> COUITheme.colorScheme.primary
        UiStyle.Miuix -> MiuixTheme.colorScheme.primary
        UiStyle.Material -> MaterialTheme.colorScheme.primary
    }

    AppearanceDialog(
        title = stringResource(if (beta) R.string.home_manager_beta_update_label else R.string.home_manager_update_label),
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
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppearancePanel(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(22.dp), tint = accent)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AppearanceCopy(version.versionName, title = true)
                            AppearanceCopy(stringResource(R.string.home_manager_current_version, BuildConfig.VERSION_NAME))
                            if (apk != null) {
                                val apkSize = Formatter.formatShortFileSize(context, apk.expected.size)
                                AppearanceCopy(stringResource(R.string.home_manager_apk_size, apkSize))
                            }
                        }
                    }
                }
                if (separateApp) AppearanceCopy(stringResource(R.string.home_manager_separate_package))
                if (running) {
                    val track = accent.copy(alpha = 0.16f)
                    if (pending) {
                        AppearanceCopy(stringResource(R.string.home_manager_download_pending))
                        LinearProgressIndicator(Modifier.fillMaxWidth(), color = accent, trackColor = track)
                    } else {
                        val progress = (task?.progress ?: 0).coerceIn(0, 100)
                        AppearanceCopy(stringResource(R.string.home_manager_download_progress, progress))
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = accent,
                            trackColor = track,
                        )
                    }
                } else {
                    val message = error ?: when {
                        apk == null -> R.string.home_manager_manual_download
                        failed -> R.string.home_manager_download_failed
                        ready -> R.string.home_manager_download_ready
                        else -> null
                    }
                    message?.let { AppearanceCopy(stringResource(it)) }
                }
                if (version.changelog.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AppearanceCopy(stringResource(R.string.home_manager_release_notes), title = true)
                        Column(Modifier.heightIn(max = 200.dp)) {
                            MarkdownContent(version.changelog, isMarkdown = true)
                        }
                    }
                }
                if (apk != null) {
                    AppearanceAction(stringResource(R.string.home_manager_release_page), { openUrl(version.downloadUrl) })
                }
            }
        },
    )
}
