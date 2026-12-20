package me.weishu.kernelsu.ui.screen.appearance

import android.text.format.DateFormat
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.files.WorkspaceBackend
import me.weishu.kernelsu.files.WorkspaceCommandResult
import me.weishu.kernelsu.files.WorkspaceDeleteSummary
import me.weishu.kernelsu.files.WorkspaceOperation
import me.weishu.kernelsu.files.WorkspaceProperties
import me.weishu.kernelsu.files.WorkspaceStorage
import me.weishu.kernelsu.files.WorkspaceTextDocument
import me.weishu.kernelsu.files.WorkspaceZipEntry
import me.weishu.kernelsu.files.WORKSPACE_TEXT_LIMIT
import me.weishu.kernelsu.files.WORKSPACE_ZIP_PREVIEW_LIMIT
import me.weishu.kernelsu.files.WORKSPACE_SCRIPT_ARGUMENT_LIMIT
import me.weishu.kernelsu.files.workspacePermissionBits
import me.weishu.kernelsu.files.workspaceScriptArguments
import me.weishu.kernelsu.files.workspaceValidName
import me.weishu.kernelsu.files.workspaceValidOwnership
import java.io.File
import java.util.Date
import kotlinx.coroutines.CancellationException

internal sealed interface WorkspaceTool {
    val path: String
    data class Text(override val path: String, val backend: WorkspaceBackend, val document: WorkspaceTextDocument) : WorkspaceTool
    data class Zip(override val path: String, val backend: WorkspaceBackend, val entries: List<WorkspaceZipEntry>) : WorkspaceTool
    data class Image(override val path: String, val backend: WorkspaceBackend, val bitmap: Bitmap) : WorkspaceTool
    data class Properties(override val path: String, val backend: WorkspaceBackend, val data: WorkspaceProperties) : WorkspaceTool
    data class Permissions(override val path: String, val backend: WorkspaceBackend, val data: WorkspaceProperties) : WorkspaceTool
    data class Ownership(val parent: Properties) : WorkspaceTool { override val path get() = parent.path }
    data class Modified(val parent: Properties) : WorkspaceTool { override val path get() = parent.path }
    data class OpenWith(override val path: String, val backend: WorkspaceBackend) : WorkspaceTool
    data class Apk(val data: WorkspaceApkInfo, val backend: WorkspaceBackend) : WorkspaceTool { override val path get() = data.file.path }
    data class Change(override val path: String, val backend: WorkspaceBackend, val operation: WorkspaceOperation) : WorkspaceTool
    data class Delete(val paths: List<String>, val backend: WorkspaceBackend, val finished: (List<String>) -> Unit) : WorkspaceTool {
        override val path: String get() = paths.first()
    }
    data class Script(override val path: String, val backend: WorkspaceBackend) : WorkspaceTool
    data class Terminal(override val path: String, val backend: WorkspaceBackend) : WorkspaceTool
    data class Transfer(override val path: String, val backend: WorkspaceBackend, val operation: WorkspaceOperation, val target: String) : WorkspaceTool
    data class Output(override val path: String, val result: WorkspaceCommandResult) : WorkspaceTool
}

@Composable
internal fun WorkspaceToolDialog(
    tool: WorkspaceTool,
    storage: WorkspaceStorage,
    dismiss: () -> Unit,
    openTool: (WorkspaceTool) -> Unit,
    saving: Boolean,
    saveText: (WorkspaceTool.Text, Int, String) -> Unit,
    edit: (String, WorkspaceBackend) -> Unit,
    runScript: (WorkspaceScriptLaunch) -> Unit,
    delete: (WorkspaceTool.Delete) -> Unit,
    openWith: (WorkspaceTool.OpenWith, WorkspaceOpenChoice) -> Unit,
    installApk: (WorkspaceTool.Apk, Boolean) -> Unit,
    change: (String, WorkspaceBackend, WorkspaceOperation, String) -> Unit,
) {
    val name = File(tool.path).name.ifEmpty { tool.path }
    val close = stringResource(R.string.close)
    val cancel = stringResource(android.R.string.cancel)
    val save = stringResource(R.string.confirm)
    when (tool) {
        is WorkspaceTool.Text -> WorkspaceTextEditor(tool, saving, dismiss) { section, text -> saveText(tool, section, text) }
        is WorkspaceTool.Image -> AppearanceDialog(name, dismiss, close, dismiss) {
            Image(tool.bitmap.asImageBitmap(), contentDescription = name, Modifier.fillMaxWidth().heightIn(max = 400.dp))
        }
        is WorkspaceTool.Zip -> AppearanceDialog(name, dismiss, close, dismiss) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                    if (tool.entries.isEmpty()) item { AppearanceCopy(stringResource(R.string.workspace_empty_file)) }
                    if (tool.entries.size > WORKSPACE_ZIP_PREVIEW_LIMIT) item {
                        AppearanceCopy(stringResource(R.string.workspace_preview_truncated))
                    }
                    items(tool.entries.take(WORKSPACE_ZIP_PREVIEW_LIMIT)) { entry ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (entry.directory) Icons.Rounded.Folder else Icons.AutoMirrored.Rounded.InsertDriveFile,
                                contentDescription = null, modifier = Modifier.size(20.dp), tint = fileWorkspaceInk(),
                            )
                            Column(Modifier.weight(1f)) {
                                AppearanceCopy(entry.name)
                                if (!entry.directory && entry.size >= 0) {
                                    AppearanceCopy(formatWorkspaceBytes(entry.size))
                                }
                            }
                        }
                    }
                }
                AppearanceAction(stringResource(R.string.workspace_extract), {
                    openTool(WorkspaceTool.Change(tool.path, tool.backend, WorkspaceOperation.Extract))
                })
            }
        }
        is WorkspaceTool.Properties -> {
            val date = Date(tool.data.modified * 1000L)
            val context = LocalContext.current
            val totals by produceState<WorkspaceDeleteSummary?>(null, tool) {
                if (tool.data.type == "directory" && tool.path != "/") {
                    value = try { storage.deleteSummary(tool.backend, listOf(tool.path)) }
                    catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                }
            }
            AppearanceDialog(stringResource(R.string.workspace_properties), dismiss, close, dismiss) {
                val permissions = workspacePermissionBits(tool.data.mode).symbolic() + " (" + tool.data.mode + ")"
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        WorkspaceProperty(R.string.workspace_name, name)
                        WorkspaceProperty(R.string.workspace_property_folder, File(tool.path).parent.orEmpty())
                        WorkspaceProperty(R.string.workspace_property_kind, tool.data.type)
                        val bytes = totals?.bytes ?: tool.data.bytes
                        WorkspaceProperty(R.string.workspace_property_size, "${formatWorkspaceBytes(bytes)} ($bytes B)")
                        totals?.let {
                            WorkspaceProperty(R.string.workspace_delete_files, it.files.toString())
                            WorkspaceProperty(R.string.workspace_delete_folders, (it.directories - 1).coerceAtLeast(0).toString())
                        }
                        WorkspaceProperty(R.string.workspace_property_modified,
                            DateFormat.getMediumDateFormat(context).format(date) + " " + DateFormat.getTimeFormat(context).format(date))
                        WorkspaceProperty(R.string.workspace_permissions, permissions)
                        WorkspaceProperty(R.string.workspace_permission_owner, tool.data.uid)
                        WorkspaceProperty(R.string.workspace_permission_group, tool.data.gid)
                    }
                }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppearanceAction(stringResource(R.string.workspace_permissions), { openTool(WorkspaceTool.Permissions(tool.path, tool.backend, tool.data)) })
                    AppearanceAction(stringResource(R.string.workspace_ownership), {
                        openTool(WorkspaceTool.Ownership(tool))
                    }, enabled = tool.backend != WorkspaceBackend.Shared)
                    AppearanceAction(stringResource(R.string.workspace_change_modified), { openTool(WorkspaceTool.Modified(tool)) })
                    if (tool.data.type.startsWith("regular")) {
                        AppearanceAction(stringResource(R.string.workspace_checksum), { change(tool.path, tool.backend, WorkspaceOperation.Checksum, "") })
                    }
                }
            }
        }
        is WorkspaceTool.Permissions -> {
            var mode by rememberSaveable(tool.path, tool.backend, tool.data.mode) { mutableStateOf(tool.data.mode) }
            var files by rememberSaveable(tool.path) { mutableStateOf(false) }
            var folders by rememberSaveable(tool.path) { mutableStateOf(false) }
            val bits = workspacePermissionBits(mode)
            fun setMode(value: String) { mode = value }
            val goBack = { openTool(WorkspaceTool.Properties(tool.path, tool.backend, tool.data)) }
            AppearanceDialog(stringResource(R.string.workspace_permissions), goBack, save, {
                val scope = (if (files) "f" else "") + (if (folders) "d" else "")
                change(tool.path, tool.backend, WorkspaceOperation.Mode, if (scope.isEmpty()) mode else "$mode:$scope")
            }, cancel) {
                PermissionHeader()
                PermissionRow(stringResource(R.string.workspace_permission_owner), listOf(bits.ownerRead, bits.ownerWrite, bits.ownerExecute), { index, value -> setMode(bits.copy(ownerRead = if (index == 0) value else bits.ownerRead, ownerWrite = if (index == 1) value else bits.ownerWrite, ownerExecute = if (index == 2) value else bits.ownerExecute).mode()) })
                PermissionRow(stringResource(R.string.workspace_permission_group), listOf(bits.groupRead, bits.groupWrite, bits.groupExecute), { index, value -> setMode(bits.copy(groupRead = if (index == 0) value else bits.groupRead, groupWrite = if (index == 1) value else bits.groupWrite, groupExecute = if (index == 2) value else bits.groupExecute).mode()) })
                PermissionRow(stringResource(R.string.workspace_permission_other), listOf(bits.otherRead, bits.otherWrite, bits.otherExecute), { index, value -> setMode(bits.copy(otherRead = if (index == 0) value else bits.otherRead, otherWrite = if (index == 1) value else bits.otherWrite, otherExecute = if (index == 2) value else bits.otherExecute).mode()) })
                AppearanceCopy(stringResource(R.string.workspace_special_permissions), Modifier.padding(top = 6.dp))
                FlowRow {
                    PermissionOption(stringResource(R.string.workspace_set_uid), bits.setUid) { setMode(bits.copy(setUid = it).mode()) }
                    PermissionOption(stringResource(R.string.workspace_set_gid), bits.setGid) { setMode(bits.copy(setGid = it).mode()) }
                    PermissionOption(stringResource(R.string.workspace_sticky), bits.sticky) { setMode(bits.copy(sticky = it).mode()) }
                }
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    Text("${bits.symbolic()} (${bits.mode()})", color = fileWorkspaceInk(), fontFamily = FontFamily.Monospace)
                }
                if (tool.data.type == "directory" && tool.path != "/") {
                    PermissionOption(stringResource(R.string.workspace_permissions_child_files), files) { files = it }
                    PermissionOption(stringResource(R.string.workspace_permissions_child_folders), folders) { folders = it }
                }
                AppearanceCopy(stringResource(R.string.workspace_permission_limits))
            }
        }
        is WorkspaceTool.Ownership -> WorkspaceOwnerDialog(tool.parent, { openTool(tool.parent) }) { value ->
            change(tool.path, tool.parent.backend, WorkspaceOperation.Ownership, value)
        }
        is WorkspaceTool.Modified -> WorkspaceModifiedDialog(tool.parent, { openTool(tool.parent) }) { value ->
            change(tool.path, tool.parent.backend, WorkspaceOperation.Modified, value)
        }
        is WorkspaceTool.OpenWith -> WorkspaceOpenWithDialog(tool, dismiss) { openWith(tool, it) }
        is WorkspaceTool.Apk -> WorkspaceApkDialog(tool, saving, dismiss) { root -> installApk(tool, root) }
        is WorkspaceTool.Delete -> WorkspaceDeleteDialog(tool, storage, dismiss) { delete(tool) }
        is WorkspaceTool.Script -> WorkspaceScriptDialog(tool, dismiss, edit, runScript)
        is WorkspaceTool.Terminal -> AppearanceDialog(stringResource(R.string.workspace_terminal_here), dismiss,
            stringResource(R.string.file_terminal_start), {
                runScript(WorkspaceScriptLaunch(tool.path, tool.backend, emptyList(), busybox = false, shell = true))
            }, cancel) {
            AppearanceCopy(stringResource(R.string.workspace_terminal_here_notice, stringResource(tool.backend.label), tool.path))
        }
        is WorkspaceTool.Transfer -> {
            val label = stringResource(if (tool.operation == WorkspaceOperation.Copy) R.string.workspace_copy_to_other else R.string.workspace_move_to_other)
            var destination by rememberSaveable(tool.path, tool.target) { mutableStateOf(tool.target) }
            val target = me.weishu.kernelsu.files.workspaceAbsolutePath(destination)
            AppearanceDialog(label, dismiss, save, { target?.let { change(tool.path, tool.backend, tool.operation, it) } }, cancel,
                confirmEnabled = target != null && target != File(tool.path).parent) {
                AppearanceCopy(tool.path)
                WorkspaceField(destination, { destination = it }, stringResource(R.string.workspace_destination))
            }
        }
        is WorkspaceTool.Change -> {
            var value by rememberSaveable(tool.path, tool.operation) { mutableStateOf(defaultChangeValue(tool.path, tool.operation)) }
            val creating = tool.operation == WorkspaceOperation.NewFile || tool.operation == WorkspaceOperation.NewFolder
            val ownership = tool.operation == WorkspaceOperation.Ownership
            val label = when (tool.operation) {
                WorkspaceOperation.Rename -> R.string.file_picker_rename
                WorkspaceOperation.NewFile, WorkspaceOperation.NewFolder -> R.string.workspace_create
                WorkspaceOperation.Compress -> R.string.workspace_compress
                WorkspaceOperation.Extract -> R.string.workspace_extract
                WorkspaceOperation.Ownership -> R.string.workspace_ownership
                else -> R.string.workspace_tools
            }
            val valid = if (ownership) workspaceValidOwnership(value) else workspaceValidName(value)
            val confirm = if (creating) stringResource(R.string.file_picker_new_folder) else save
            AppearanceDialog(stringResource(label), dismiss, confirm, {
                when {
                    creating -> change(tool.path, tool.backend, WorkspaceOperation.NewFolder, value)
                    else -> change(tool.path, tool.backend, tool.operation, value)
                }
            }, cancel, confirmEnabled = valid) {
                WorkspaceField(value, { value = it }, stringResource(if (ownership) R.string.workspace_uid_gid else R.string.workspace_name))
                if (creating) AppearanceAction(stringResource(R.string.workspace_new_file), {
                    change(tool.path, tool.backend, WorkspaceOperation.NewFile, value)
                }, enabled = valid)
                }
        }
        is WorkspaceTool.Output -> AppearanceDialog(name, dismiss, close, dismiss) {
            Column(Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState())) {
                SelectionContainer { AppearanceCopy(tool.result.output) }
            }
        }
    }
}

private data class WorkspaceDeletePreview(val summary: WorkspaceDeleteSummary?)

@Composable
private fun WorkspaceDeleteDialog(tool: WorkspaceTool.Delete, storage: WorkspaceStorage, dismiss: () -> Unit, delete: () -> Unit) {
    val preview by produceState<WorkspaceDeletePreview?>(null, tool) {
        val summary = try {
            storage.deleteSummary(tool.backend, tool.paths)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        value = WorkspaceDeletePreview(summary)
    }
    AppearanceDialog(stringResource(R.string.file_picker_delete), dismiss, stringResource(R.string.file_picker_delete), delete,
        cancelLabel = stringResource(android.R.string.cancel), confirmEnabled = preview != null) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tool.paths.size == 1) AppearanceCopy(stringResource(R.string.workspace_delete_prompt, File(tool.path).name), title = true)
            else {
                AppearanceCopy(stringResource(R.string.workspace_batch_delete, tool.paths.size), title = true)
                tool.paths.take(3).forEach { Text(it, color = fileWorkspaceInk(), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                if (tool.paths.size > 3) AppearanceCopy(stringResource(R.string.workspace_delete_more, tool.paths.size - 3))
            }
            val state = preview
            val summary = state?.summary
            when {
                summary != null -> {
                    WorkspaceProperty(R.string.workspace_property_size, formatWorkspaceBytes(summary.bytes))
                    WorkspaceProperty(R.string.workspace_delete_files, summary.files.toString())
                    WorkspaceProperty(R.string.workspace_delete_folders, summary.directories.toString())
                }
                state == null -> AppearanceCopy(stringResource(R.string.workspace_delete_counting))
                else -> AppearanceCopy(stringResource(R.string.workspace_delete_count_failed))
            }
            Text(stringResource(R.string.workspace_delete_warning), color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun WorkspaceScriptDialog(tool: WorkspaceTool.Script, dismiss: () -> Unit,
    edit: (String, WorkspaceBackend) -> Unit, run: (WorkspaceScriptLaunch) -> Unit) {
    var options by rememberSaveable(tool.path) { mutableStateOf(false) }
    var root by rememberSaveable(tool.path, tool.backend) { mutableStateOf(tool.backend == WorkspaceBackend.Root) }
    var busybox by rememberSaveable(tool.path) { mutableStateOf(false) }
    val identity = if (tool.backend == WorkspaceBackend.Root && !root) WorkspaceBackend.Shared else tool.backend
    val field = rememberTextFieldState()
    val args = field.text.toString()
    val valid = args.length <= WORKSPACE_SCRIPT_ARGUMENT_LIMIT && '\u0000' !in args
    AppearanceDialog(File(tool.path).name, dismiss, stringResource(R.string.workspace_run_now), {
        run(WorkspaceScriptLaunch(tool.path, identity, workspaceScriptArguments(args), root && busybox))
    }, cancelLabel = stringResource(android.R.string.cancel), confirmEnabled = valid) {
        Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppearanceCopy(stringResource(R.string.workspace_run_warning, stringResource(identity.label), tool.path))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppearanceAction(stringResource(R.string.settings), { options = !options })
                AppearanceAction(stringResource(R.string.workspace_edit_text), { edit(tool.path, tool.backend) })
            }
            if (options) {
                if (tool.backend == WorkspaceBackend.Root) {
                    PermissionOption(stringResource(R.string.workspace_run_as_root), root) { root = it }
                    if (root) PermissionOption(stringResource(R.string.workspace_busybox), busybox) { busybox = it }
                }
                WorkspaceField(field, stringResource(R.string.workspace_script_arguments),
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 4))
                AppearanceCopy(stringResource(if (valid) R.string.workspace_script_argument_hint else R.string.workspace_script_arguments_invalid))
            }
        }
    }
}

@Composable
private fun WorkspaceProperty(label: Int, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppearanceCopy(stringResource(label), Modifier.weight(0.4f))
        AppearanceCopy(value, Modifier.weight(0.6f))
    }
}

@Composable
private fun PermissionHeader() {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Box(Modifier.weight(1.4f))
        listOf(R.string.workspace_read, R.string.workspace_write, R.string.workspace_execute).forEach {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { AppearanceCopy(stringResource(it)) }
        }
    }
}

@Composable
private fun PermissionRow(title: String, values: List<Boolean>, onChange: (Int, Boolean) -> Unit) {
    val labels = listOf(R.string.workspace_read, R.string.workspace_write, R.string.workspace_execute)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AppearanceCopy(title, Modifier.weight(1.4f))
        values.forEachIndexed { index, value ->
            val description = title + " · " + stringResource(labels[index])
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Checkbox(value, { onChange(index, it) }, modifier = Modifier.semantics { contentDescription = description })
            }
        }
    }
}

@Composable
private fun PermissionOption(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onChange, modifier = Modifier.semantics { contentDescription = title })
        AppearanceCopy(title)
    }
}

private fun defaultChangeValue(path: String, operation: WorkspaceOperation): String = when (operation) {
    WorkspaceOperation.Rename -> File(path).name
    WorkspaceOperation.Compress -> File(path).name + ".zip"
    WorkspaceOperation.Extract -> File(path).nameWithoutExtension
    else -> ""
}
