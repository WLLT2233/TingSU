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

@Composable
internal fun fileWorkspaceSurface() = when (LocalUiStyle.current) {
    UiStyle.Coui -> COUITheme.colorScheme.backgroundWithCard
    UiStyle.Miuix -> MiuixTheme.colorScheme.surface
    UiStyle.Material -> MaterialTheme.colorScheme.surface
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
    var installedApk by remember { mutableStateOf<String?>(null) }
    var showQueue by rememberSaveable(route.incoming) { mutableStateOf(route.incoming.isNotEmpty()) }
    val scope = rememberCoroutineScope()
    val storage = remember(context) { WorkspaceStorage(context) }
    var backend by rememberSaveable { mutableStateOf(WorkspaceBackend.Shared) }
    var refreshFiles by remember { mutableStateOf(0) }
    var tool by remember { mutableStateOf<WorkspaceTool?>(null) }
    var script by remember { mutableStateOf<WorkspaceScriptLaunch?>(null) }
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
    fun batch(identity: WorkspaceBackend, paths: List<String>, operation: WorkspaceOperation, target: String,
        finished: (List<String>) -> Unit) = perform {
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

    fun askDelete(paths: List<String>, finished: (List<String>) -> Unit) {
        if (staging) return
        val targets = workspaceBatchPaths(paths)
        if (targets.isNotEmpty()) tool = WorkspaceTool.Delete(targets, backend, finished)
    }

    suspend fun inspectApk(path: String, identity: WorkspaceBackend): WorkspaceTool.Apk =
        WorkspaceTool.Apk(readWorkspaceApk(context, storage.stageFile(identity, path)), identity)

    suspend fun openText(path: String, identity: WorkspaceBackend): WorkspaceTool.Text =
        WorkspaceTool.Text(path, identity, storage.editText(identity, path))

    suspend fun openExternally(path: String, identity: WorkspaceBackend) {
        val uri = storage.stage(identity, path)
        val mime = when (workspaceFileType(path)) {
            WorkspaceFileType.Apk -> "application/vnd.android.package-archive"
            WorkspaceFileType.Text, WorkspaceFileType.Script -> "text/plain"
            WorkspaceFileType.Zip -> "application/zip"
            else -> android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(File(path).extension.lowercase()) ?: "*/*"
        }
        val open = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(open, null))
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
                FileWorkspaceAction.Run -> tool = WorkspaceTool.Script(path, backend)
                FileWorkspaceAction.Terminal -> tool = WorkspaceTool.Terminal(path, backend)
                FileWorkspaceAction.OpenWith -> tool = WorkspaceTool.OpenWith(path, backend)
                FileWorkspaceAction.Delete -> askDelete(listOf(path)) { }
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
                        FileWorkspaceAction.Open -> when (workspaceFileType(path)) {
                            WorkspaceFileType.Apk -> tool = inspectApk(path, backend)
                            WorkspaceFileType.Script -> tool = WorkspaceTool.Script(path, backend)
                            WorkspaceFileType.Text -> tool = openText(path, backend)
                            WorkspaceFileType.Zip -> tool = WorkspaceTool.Zip(path, backend, storage.previewZip(backend, path))
                            WorkspaceFileType.Image -> tool = WorkspaceTool.Image(path, backend, storage.previewImage(backend, path))
                            WorkspaceFileType.Other -> tool = WorkspaceTool.OpenWith(path, backend)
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
                        FileWorkspaceAction.Rename, FileWorkspaceAction.Run, FileWorkspaceAction.Terminal, FileWorkspaceAction.Delete, FileWorkspaceAction.OpenWith,
                        FileWorkspaceAction.Compress, FileWorkspaceAction.Extract -> Unit
                    }
                }
            }
        },
        onTransfer = { path, operation, target ->
            if (!staging) tool = WorkspaceTool.Transfer(path, backend, operation, target)
        },
        onDelete = ::askDelete,
        onBatch = { paths, operation, target, finished -> batch(backend, paths, operation, target, finished) },
    )
    if (current) script?.let { launch ->
        WorkspaceScriptTerminal(launch, storage) {
            script = null
            refreshFiles++
        }
    }
    if (current) tool?.let { entry ->
        WorkspaceToolDialog(entry, storage, dismiss = { tool = null }, openTool = { tool = it }, saving = staging, saveText = { document, section, content ->
            perform {
                val backup = storage.saveText(document.backend, document.path, document.document, section, content)
                tool = null
                refreshFiles++
                android.widget.Toast.makeText(context, context.getString(R.string.workspace_editor_saved, backup), android.widget.Toast.LENGTH_SHORT).show()
            }
        }, edit = { path, identity ->
            perform { tool = openText(path, identity) }
        }, runScript = {
            tool = null
            script = it
        }, delete = { pendingDelete ->
            tool = null
            batch(pendingDelete.backend, pendingDelete.paths, WorkspaceOperation.Delete, "", pendingDelete.finished)
        }, openWith = { origin, choice ->
            tool = null
            perform {
                val path = origin.path
                val identity = origin.backend
                when (choice) {
                    WorkspaceOpenChoice.Text -> tool = openText(path, identity)
                    WorkspaceOpenChoice.Zip -> tool = WorkspaceTool.Zip(path, identity, storage.previewZip(identity, path))
                    WorkspaceOpenChoice.Image -> tool = WorkspaceTool.Image(path, identity, storage.previewImage(identity, path))
                    WorkspaceOpenChoice.Script -> tool = WorkspaceTool.Script(path, identity)
                    WorkspaceOpenChoice.Apk -> tool = inspectApk(path, identity)
                    WorkspaceOpenChoice.External -> openExternally(path, identity)
                }
            }
        }, installApk = { apk, root ->
            perform {
                if (root) {
                    installWorkspaceApkWithRoot(context, apk.data)
                    tool = null
                    installedApk = apk.data.label
                } else if (!context.packageManager.canRequestPackageInstalls()) {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri()))
                } else {
                    openWorkspaceApkInstaller(context, apk.data)
                    tool = null
                }
            }
        }, change = { path, identity, operation, value ->
            val parent = when (entry) {
                is WorkspaceTool.Permissions -> WorkspaceTool.Properties(entry.path, entry.backend, entry.data)
                is WorkspaceTool.Ownership -> entry.parent
                is WorkspaceTool.Modified -> entry.parent
                else -> null
            }
            tool = null
            perform {
                val target = when (operation) {
                    WorkspaceOperation.Compress -> File(path).parentFile?.let { parent -> File(parent, if (value.endsWith(".zip", true)) value else value + ".zip") }?.path ?: value
                    WorkspaceOperation.Extract -> File(path).parentFile?.let { parent -> File(parent, value) }?.path ?: value
                    else -> value
                }
                try {
                    val result = storage.operate(identity, operation, path, target)
                    if (parent != null) {
                        tool = parent
                        val updated = storage.operate(identity, WorkspaceOperation.Properties, path)
                        if (updated.exitCode == 0) tool = parent.copy(data = parseWorkspaceProperties(updated.output))
                        else if (result.exitCode == 0) updated.requireSuccess()
                    }
                    result.requireSuccess()
                    if (operation == WorkspaceOperation.Checksum) tool = WorkspaceTool.Output(path, result)
                } finally {
                    refreshFiles++
                }
            }
        })
    }
    if (current) installedApk?.let { label ->
        AppearanceDialog(stringResource(R.string.workspace_apk_installed, label), { installedApk = null },
            stringResource(R.string.close), { installedApk = null })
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
