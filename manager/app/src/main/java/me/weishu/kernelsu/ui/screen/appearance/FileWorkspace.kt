package me.weishu.kernelsu.ui.screen.appearance

import android.net.Uri
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.core.net.toUri
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.component.ImportFileType
import me.weishu.kernelsu.files.WorkspaceAccessError
import me.weishu.kernelsu.files.WorkspaceBackend
import me.weishu.kernelsu.files.WorkspaceStorage
import me.weishu.kernelsu.files.WorkspaceFileType
import me.weishu.kernelsu.files.WorkspaceOperation
import me.weishu.kernelsu.files.parseWorkspaceProperties
import me.weishu.kernelsu.files.workspaceFileType
import me.weishu.kernelsu.files.workspaceBatchPaths
import java.io.File
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.MAX_INCOMING_FILES
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.screen.flash.FlashIt
import me.weishu.kernelsu.ui.util.getFileName
import me.weishu.kernelsu.ui.util.previewModuleAccessError
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun fileWorkspaceInk() = when (LocalUiStyle.current) {
    UiStyle.Coui -> COUITheme.colorScheme.labelPrimary
    UiStyle.Miuix -> MiuixTheme.colorScheme.onSurface
    UiStyle.Material -> MaterialTheme.colorScheme.onSurface
}

private data class WorkspaceFile(val uri: Uri, val name: String, val moduleCandidate: Boolean)

@Composable
internal fun FileWorkspaceScreen(
    route: Route.FileWorkspace,
    bottomPadding: Dp = 0.dp,
    current: Boolean = true,
    asTab: Boolean = false,
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    var sources by rememberSaveable(route.incoming) { mutableStateOf(ArrayList(route.incoming)) }
    var selected by rememberSaveable(route.incoming) { mutableStateOf(arrayListOf<String>()) }
    var pending by rememberSaveable(route.incoming) { mutableStateOf(arrayListOf<String>()) }
    var checking by remember { mutableStateOf(false) }
    var staging by remember { mutableStateOf(false) }
    var stageError by remember { mutableStateOf<String?>(null) }
    var showQueue by rememberSaveable(route.incoming) { mutableStateOf(route.incoming.isNotEmpty()) }
    val scope = rememberCoroutineScope()
    val storage = remember(context) { WorkspaceStorage(context) }
    var backend by rememberSaveable { mutableStateOf(WorkspaceBackend.Shared) }
    var refreshFiles by remember { mutableStateOf(0) }
    var tool by remember { mutableStateOf<WorkspaceTool?>(null) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    val files by produceState<List<WorkspaceFile>?>(null, sources) {
        value = null
        value = withContext(Dispatchers.IO) {
            sources.take(MAX_INCOMING_FILES).map { it.toUri() }.filter { it.scheme == "content" }.map { uri ->
                val display = runCatching { uri.getFileName(context) }.getOrNull()
                val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
                WorkspaceFile(uri, display ?: uri.lastPathSegment.orEmpty(),
                    (display != null || mime.isNotEmpty()) && ImportFileType.Zip.accepts(display.orEmpty(), mime))
            }
        }
    }
    val available = files.orEmpty()
    val selectedModules = available.filter { it.moduleCandidate && it.uri.toString() in selected }
    val pendingFiles = available.filter { it.moduleCandidate && it.uri.toString() in pending }
    LaunchedEffect(checking) {
        if (!checking) return@LaunchedEffect
        val batch = pendingFiles.map { it.uri }
        val blocked = withContext(Dispatchers.IO) {
            runCatching { previewModuleAccessError() }.getOrElse { R.string.module_backend_unavailable }
                ?: R.string.file_workspace_unreadable.takeIf {
                    batch.any { uri ->
                        !runCatching { context.contentResolver.openInputStream(uri)?.use { true } == true }
                            .getOrDefault(false)
                    }
                }
        }
        checking = false
        pending = arrayListOf()
        if (blocked != null) error = blocked
        else if (batch.isNotEmpty() && (navigator.current() == route || (asTab && current && navigator.current() == Route.Main))) {
            navigator.push(Route.Flash(FlashIt.FlashModules(batch)))
        }
    }
    fun perform(action: suspend () -> Unit) {
        if (staging) return
        staging = true
        scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                stageError = if (e is WorkspaceAccessError) context.getString(e.label)
                    else e.localizedMessage ?: context.getString(R.string.file_workspace_unreadable)
            } finally {
                staging = false
            }
        }
    }
    WorkspaceBrowser(
        storage = storage,
        backend = backend,
        setBackend = { backend = it },
        queued = sources.size,
        onQueue = { showQueue = true },
        staging = staging,
        bottomPadding = bottomPadding,
        current = current,
        asTab = asTab,
        refreshFiles = refreshFiles,
        onFile = { path, action ->
            if (!staging) when (action) {
                FileWorkspaceAction.Rename -> tool = WorkspaceTool.Change(path, backend, WorkspaceOperation.Rename)
                FileWorkspaceAction.NewFile -> tool = WorkspaceTool.Change(path, backend, WorkspaceOperation.NewFile)
                FileWorkspaceAction.NewFolder -> tool = WorkspaceTool.Change(path, backend, WorkspaceOperation.NewFolder)
                FileWorkspaceAction.Run -> tool = WorkspaceTool.Change(path, backend, WorkspaceOperation.Script)
                FileWorkspaceAction.Compress -> tool = WorkspaceTool.Change(path, backend, WorkspaceOperation.Compress)
                FileWorkspaceAction.Extract -> tool = WorkspaceTool.Change(path, backend, WorkspaceOperation.Extract)
                else -> perform {
                    when (action) {
                        FileWorkspaceAction.Properties -> {
                            val result = storage.operate(backend, WorkspaceOperation.Properties, path)
                            tool = WorkspaceTool.Properties(path, backend, parseWorkspaceProperties(result.requireSuccess()))
                        }
                        FileWorkspaceAction.Queue -> {
                            if (sources.size >= MAX_INCOMING_FILES) {
                                throw WorkspaceAccessError(R.string.workspace_queue_full)
                            }
                            val key = storage.stage(backend, path).toString()
                            sources = ArrayList(sources + key)
                            selected = ArrayList(selected + key)
                            showQueue = true
                        }
                        FileWorkspaceAction.Open, FileWorkspaceAction.OpenWith -> {
                            val type = workspaceFileType(path)
                            when {
                                action == FileWorkspaceAction.Open && type == WorkspaceFileType.Apk -> {
                                    if (!context.packageManager.canRequestPackageInstalls()) {
                                        tool = WorkspaceTool.InstallPermission(path)
                                    } else {
                                        val uri = storage.stage(backend, path)
                                        context.startActivity(Intent(Intent.ACTION_VIEW)
                                            .setDataAndType(uri, "application/vnd.android.package-archive")
                                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                                    }
                                }
                                action == FileWorkspaceAction.Open && type == WorkspaceFileType.Script ->
                                    tool = WorkspaceTool.Change(path, backend, WorkspaceOperation.Script)
                                action == FileWorkspaceAction.Open && type == WorkspaceFileType.Text ->
                                    tool = WorkspaceTool.Text(path, backend, storage.previewText(backend, path))
                                action == FileWorkspaceAction.Open && type == WorkspaceFileType.Zip ->
                                    tool = WorkspaceTool.Zip(path, backend, storage.previewZip(backend, path))
                                action == FileWorkspaceAction.Open && type == WorkspaceFileType.Image ->
                                    tool = WorkspaceTool.Image(path, storage.previewImage(backend, path))
                                else -> {
                                    val uri = storage.stage(backend, path)
                                    val mime = when (type) {
                                        WorkspaceFileType.Apk -> "application/vnd.android.package-archive"
                                        WorkspaceFileType.Text, WorkspaceFileType.Script -> "text/plain"
                                        WorkspaceFileType.Zip -> "application/zip"
                                        else -> android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(File(path).extension.lowercase()) ?: "*/*"
                                    }
                                    val open = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    context.startActivity(Intent.createChooser(open, null))
                                }
                            }
                        }
                        FileWorkspaceAction.Delete -> {
                            tool = WorkspaceTool.Delete(path, backend, storage.deleteSummary(backend, path))
                        }
                        FileWorkspaceAction.Share -> {
                            val uri = storage.stage(backend, path)
                            val share = Intent(Intent.ACTION_SEND).setType("*/*").putExtra(Intent.EXTRA_STREAM, uri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            context.startActivity(Intent.createChooser(share, null))
                        }
                        FileWorkspaceAction.Bookmark -> {
                            val properties = storage.operate(backend, WorkspaceOperation.Properties, path).requireSuccess()
                            storage.addBookmark(path, directory = parseWorkspaceProperties(properties).type == "directory")
                            refreshFiles++
                        }
                        FileWorkspaceAction.Checksum -> {
                            val result = storage.operate(backend, WorkspaceOperation.Checksum, path)
                            tool = WorkspaceTool.Output(path, result)
                        }
                        FileWorkspaceAction.CopyToOther, FileWorkspaceAction.MoveToOther,
                        FileWorkspaceAction.Copy, FileWorkspaceAction.Cut, FileWorkspaceAction.Select,
                        FileWorkspaceAction.NewFile, FileWorkspaceAction.NewFolder,
                        FileWorkspaceAction.Rename, FileWorkspaceAction.Run,
                        FileWorkspaceAction.Compress, FileWorkspaceAction.Extract -> Unit
                    }
                }
            }
        },
        onTransfer = { path, operation, target ->
            if (!staging) tool = WorkspaceTool.Transfer(path, backend, operation, target)
        },
        onBatch = { paths, operation, target, finished ->
            val identity = backend
            perform {
                val roots = workspaceBatchPaths(paths)
                val failed = mutableListOf<String>()
                var firstError: String? = null
                try {
                    for (path in roots) {
                        try {
                            storage.operate(identity, operation, path, target).requireSuccess()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            failed += path
                            if (firstError == null) firstError = if (e is WorkspaceAccessError) context.getString(e.label)
                                else e.localizedMessage ?: context.getString(R.string.workspace_file_error)
                        }
                    }
                } finally {
                    refreshFiles++
                }
                finished(failed)
                firstError?.let { stageError = context.getString(R.string.workspace_batch_failed, roots.size - failed.size, failed.size, it) }
            }
        },
    )
    if (current) tool?.let { entry ->
        WorkspaceToolDialog(entry, dismiss = { tool = null }, installPermission = {
            tool = null
            perform { context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())) }
        }, openTool = { tool = it }, saveText = { path, identity, content ->
            perform {
                storage.saveText(identity, path, content)
                tool = WorkspaceTool.Text(path, identity, storage.previewText(identity, path))
                refreshFiles++
            }
        }, request = { path, identity, operation ->
            tool = null
            perform {
                if (operation == WorkspaceOperation.Script) {
                    val preview = storage.previewText(identity, path)
                    tool = WorkspaceTool.Text(path, identity, preview, editing = !preview.truncated)
                } else {
                    val result = storage.operate(identity, operation, path)
                    result.requireSuccess()
                    if (operation == WorkspaceOperation.Checksum) tool = WorkspaceTool.Output(path, result, script = false)
                    else refreshFiles++
                }
            }
        }, change = { path, identity, operation, value ->
            tool = null
            perform {
                val target = when (operation) {
                    WorkspaceOperation.Compress -> File(path).parentFile?.let { parent -> File(parent, if (value.endsWith(".zip", true)) value else value + ".zip") }?.path ?: value
                    WorkspaceOperation.Extract -> File(path).parentFile?.let { parent -> File(parent, value) }?.path ?: value
                    else -> value
                }
                val result = storage.operate(identity, operation, path, target)
                if (operation == WorkspaceOperation.Script) {
                    tool = WorkspaceTool.Output(path, result)
                } else {
                    result.requireSuccess()
                }
                refreshFiles++
            }
        })
    }
    if (current && showQueue && pendingFiles.isEmpty()) AppearanceDialog(
        title = stringResource(R.string.workspace_module_queue),
        onDismiss = { showQueue = false },
        confirmLabel = stringResource(R.string.close),
        onConfirm = { showQueue = false },
    ) {
        AppearanceCopy(stringResource(R.string.file_workspace_hint))
        LazyColumn(Modifier.heightIn(max = 300.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (files == null) item { AppearanceCopy(stringResource(R.string.file_picker_loading)) }
            if (files?.isEmpty() == true) item { AppearanceCopy(stringResource(R.string.file_workspace_empty)) }
            items(available, key = { it.uri.toString() }) { file ->
                val key = file.uri.toString()
                AppearancePanel(Modifier.fillMaxWidth()) {
                    AppearanceToggle(file.name, key in selected, onChange = { chosen ->
                        selected = ArrayList(if (chosen) selected + key else selected - key)
                    }, enabled = file.moduleCandidate && !checking)
                    FlowRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (file.moduleCandidate) AppearanceAction(stringResource(R.string.file_workspace_quick_install), {
                            error = null
                            pending = arrayListOf(key)
                        }, enabled = !checking)
                        AppearanceAction(stringResource(R.string.file_workspace_remove), {
                            sources = ArrayList(sources - key)
                            selected = ArrayList(selected - key)
                        }, enabled = !checking)
                    }
                }
            }
        }
        error?.let { AppearanceCopy(stringResource(it)) }
        AppearanceAction(
            stringResource(R.string.file_workspace_install_selected, selectedModules.size),
            { error = null; pending = ArrayList(selectedModules.map { it.uri.toString() }) },
            enabled = selectedModules.isNotEmpty() && !checking,
        )
    }
    if (current) stageError?.let { message ->
        AppearanceDialog(
            title = stringResource(R.string.workspace_file_error),
            onDismiss = { stageError = null },
            confirmLabel = stringResource(R.string.close),
            onConfirm = { stageError = null },
        ) { AppearanceCopy(message) }
    }
    if (current && pendingFiles.isNotEmpty() && !checking) AppearanceDialog(
        title = stringResource(R.string.file_workspace_install_selected, pendingFiles.size),
        onDismiss = { pending = arrayListOf() },
        confirmLabel = stringResource(R.string.confirm),
        onConfirm = { checking = true },
        cancelLabel = stringResource(android.R.string.cancel),
    ) {
        Column(Modifier.heightIn(max = 230.dp).verticalScroll(rememberScrollState())) {
            AppearanceCopy(stringResource(R.string.file_workspace_install_warning))
            pendingFiles.forEach { AppearanceCopy(it.name, Modifier.padding(top = 6.dp)) }
        }
    }
}

@Composable
internal fun WorkspaceFrame(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val navigator = LocalNavigator.current
    Box(Modifier.fillMaxSize().safeDrawingPadding().then(modifier), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 880.dp).fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppearanceAction(stringResource(R.string.close), { navigator.pop() })
                AppearanceCopy(title, Modifier.padding(top = 8.dp), title = true)
            }
            content()
        }
    }
}
