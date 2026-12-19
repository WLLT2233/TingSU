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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.files.WorkspaceBackend
import me.weishu.kernelsu.files.WorkspaceCommandResult
import me.weishu.kernelsu.files.WorkspaceDeleteSummary
import me.weishu.kernelsu.files.WorkspaceOperation
import me.weishu.kernelsu.files.WorkspaceProperties
import me.weishu.kernelsu.files.WorkspaceText
import me.weishu.kernelsu.files.WorkspaceZipEntry
import me.weishu.kernelsu.files.WORKSPACE_TEXT_LIMIT
import me.weishu.kernelsu.files.workspacePermissionBits
import me.weishu.kernelsu.files.workspaceValidMode
import me.weishu.kernelsu.files.workspaceValidName
import me.weishu.kernelsu.files.workspaceValidOwnership
import java.io.File
import java.util.Date

internal sealed interface WorkspaceTool {
    val path: String
    data class Text(override val path: String, val backend: WorkspaceBackend, val preview: WorkspaceText, val editing: Boolean = false) : WorkspaceTool
    data class Zip(override val path: String, val backend: WorkspaceBackend, val entries: List<WorkspaceZipEntry>) : WorkspaceTool
    data class Image(override val path: String, val bitmap: Bitmap) : WorkspaceTool
    data class Properties(override val path: String, val backend: WorkspaceBackend, val data: WorkspaceProperties) : WorkspaceTool
    data class Permissions(override val path: String, val backend: WorkspaceBackend, val data: WorkspaceProperties) : WorkspaceTool
    data class Change(override val path: String, val backend: WorkspaceBackend, val operation: WorkspaceOperation) : WorkspaceTool
    data class Delete(override val path: String, val backend: WorkspaceBackend, val summary: WorkspaceDeleteSummary) : WorkspaceTool
    data class Transfer(override val path: String, val backend: WorkspaceBackend, val operation: WorkspaceOperation, val target: String) : WorkspaceTool
    data class InstallPermission(override val path: String) : WorkspaceTool
    data class Output(override val path: String, val result: WorkspaceCommandResult, val script: Boolean = true) : WorkspaceTool
}

@Composable
internal fun WorkspaceToolDialog(
    tool: WorkspaceTool,
    dismiss: () -> Unit,
    installPermission: () -> Unit,
    openTool: (WorkspaceTool) -> Unit,
    saveText: (String, WorkspaceBackend, String) -> Unit,
    request: (String, WorkspaceBackend, WorkspaceOperation) -> Unit,
    change: (String, WorkspaceBackend, WorkspaceOperation, String) -> Unit,
) {
    val name = File(tool.path).name.ifEmpty { tool.path }
    val close = stringResource(R.string.close)
    val cancel = stringResource(android.R.string.cancel)
    val save = stringResource(R.string.confirm)
    when (tool) {
        is WorkspaceTool.Text -> {
            if (tool.editing) {
                val draft = rememberTextFieldState(tool.preview.content)
                val valid = draft.text.toString().toByteArray(Charsets.UTF_8).size <= WORKSPACE_TEXT_LIMIT
                AppearanceDialog(name, dismiss, save, { saveText(tool.path, tool.backend, draft.text.toString()) }, cancel, confirmEnabled = valid) {
                    WorkspaceField(draft, stringResource(R.string.workspace_edit_text),
                        Modifier.heightIn(min = 140.dp, max = 280.dp), TextFieldLineLimits.MultiLine())
                }
            } else AppearanceDialog(name, dismiss, close, dismiss) {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    if (tool.preview.truncated) AppearanceCopy(stringResource(R.string.workspace_preview_truncated))
                    SelectionContainer { AppearanceCopy(tool.preview.content.ifEmpty { stringResource(R.string.workspace_empty_file) }) }
                }
                AppearanceAction(stringResource(R.string.workspace_edit_text), {
                    openTool(tool.copy(editing = true))
                }, enabled = !tool.preview.truncated)
            }
        }
        is WorkspaceTool.Image -> AppearanceDialog(name, dismiss, close, dismiss) {
            Image(tool.bitmap.asImageBitmap(), contentDescription = name, Modifier.fillMaxWidth().heightIn(max = 400.dp))
        }
        is WorkspaceTool.Zip -> AppearanceDialog(name, dismiss, close, dismiss) {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 350.dp)) {
                if (tool.entries.isEmpty()) item { AppearanceCopy(stringResource(R.string.workspace_empty_file)) }
                if (tool.entries.size > 2_000) item { AppearanceCopy(stringResource(R.string.workspace_preview_truncated)) }
                items(tool.entries.take(2_000)) { entry -> AppearanceCopy(if (entry.directory || entry.size < 0) entry.name else entry.name + "  -  " + entry.size + " B") }
            }
            AppearanceAction(stringResource(R.string.workspace_extract), {
                openTool(WorkspaceTool.Change(tool.path, tool.backend, WorkspaceOperation.Extract))
            })
        }
        is WorkspaceTool.Properties -> {
            val date = Date(tool.data.modified * 1000L)
            val context = LocalContext.current
            AppearanceDialog(stringResource(R.string.workspace_properties), dismiss, close, dismiss) {
                val permissions = workspacePermissionBits(tool.data.mode).symbolic() + " (" + tool.data.mode + ")"
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        WorkspaceProperty(R.string.workspace_name, name)
                        WorkspaceProperty(R.string.workspace_property_folder, File(tool.path).parent.orEmpty())
                        WorkspaceProperty(R.string.workspace_property_kind, tool.data.type)
                        WorkspaceProperty(R.string.workspace_property_size, "${formatWorkspaceBytes(tool.data.bytes)} (${tool.data.bytes} B)")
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
                        openTool(WorkspaceTool.Change(tool.path, tool.backend, WorkspaceOperation.Ownership))
                    }, enabled = tool.backend != WorkspaceBackend.Shared)
                    if (tool.data.type.startsWith("regular")) {
                        AppearanceAction(stringResource(R.string.workspace_checksum), { request(tool.path, tool.backend, WorkspaceOperation.Checksum) })
                    }
                }
            }
        }
        is WorkspaceTool.Permissions -> {
            val modeField = rememberTextFieldState(tool.data.mode)
            val mode = modeField.text.toString()
            val bits = workspacePermissionBits(mode)
            fun setMode(value: String) {
                modeField.edit { replace(0, length, value) }
            }
            AppearanceDialog(stringResource(R.string.workspace_permissions), dismiss, save, { change(tool.path, tool.backend, WorkspaceOperation.Mode, mode) }, cancel, confirmEnabled = workspaceValidMode(mode)) {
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
                WorkspaceField(modeField, stringResource(R.string.workspace_octal_mode))
                AppearanceCopy(bits.symbolic(), Modifier.padding(top = 8.dp), title = true)
                AppearanceCopy(stringResource(R.string.workspace_permission_limits))
            }
        }
        is WorkspaceTool.Delete -> AppearanceDialog(stringResource(R.string.file_picker_delete), dismiss, stringResource(R.string.confirm), { request(tool.path, tool.backend, WorkspaceOperation.Delete) }, cancel) {
            AppearanceCopy(stringResource(R.string.workspace_delete_detail, name, formatWorkspaceBytes(tool.summary.bytes), tool.summary.files, tool.summary.directories))
            AppearanceCopy(stringResource(R.string.workspace_delete_warning))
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
            val isScript = tool.operation == WorkspaceOperation.Script
            val ownership = tool.operation == WorkspaceOperation.Ownership
            var runAsRoot by rememberSaveable(tool.path, tool.backend) { mutableStateOf(tool.backend == WorkspaceBackend.Root) }
            var busybox by rememberSaveable(tool.path) { mutableStateOf(false) }
            val identity = if (runAsRoot) WorkspaceBackend.Root else if (tool.backend == WorkspaceBackend.Bridge) WorkspaceBackend.Bridge else WorkspaceBackend.Shared
            val label = when (tool.operation) {
                WorkspaceOperation.Rename -> R.string.file_picker_rename
                WorkspaceOperation.NewFile, WorkspaceOperation.NewFolder -> R.string.workspace_create
                WorkspaceOperation.Compress -> R.string.workspace_compress
                WorkspaceOperation.Extract -> R.string.workspace_extract
                WorkspaceOperation.Ownership -> R.string.workspace_ownership
                WorkspaceOperation.Script -> R.string.workspace_run_script
                else -> R.string.workspace_tools
            }
            val valid = isScript || if (ownership) workspaceValidOwnership(value) else workspaceValidName(value)
            val confirm = if (creating) stringResource(R.string.file_picker_new_folder) else if (isScript) stringResource(label) else save
            AppearanceDialog(stringResource(label), dismiss, confirm, {
                when {
                    creating -> change(tool.path, tool.backend, WorkspaceOperation.NewFolder, value)
                    isScript -> change(tool.path, identity, WorkspaceOperation.Script, if (busybox && runAsRoot) "busybox" else "")
                    else -> change(tool.path, tool.backend, tool.operation, value)
                }
            }, cancel, confirmEnabled = valid) {
                if (isScript) {
                    AppearanceCopy(stringResource(R.string.workspace_run_warning, stringResource(identity.label), tool.path))
                    if (tool.backend == WorkspaceBackend.Root) {
                        PermissionOption(stringResource(R.string.workspace_run_as_root), runAsRoot) { runAsRoot = it }
                        if (runAsRoot) PermissionOption(stringResource(R.string.workspace_busybox), busybox) { busybox = it }
                    }
                    AppearanceCopy(stringResource(R.string.workspace_script_timeout))
                    AppearanceAction(stringResource(R.string.workspace_edit_text), { request(tool.path, tool.backend, WorkspaceOperation.Script) })
                } else {
                    WorkspaceField(value, { value = it }, stringResource(if (ownership) R.string.workspace_uid_gid else R.string.workspace_name))
                    if (creating) AppearanceAction(stringResource(R.string.workspace_new_file), {
                        change(tool.path, tool.backend, WorkspaceOperation.NewFile, value)
                    }, enabled = valid)
                }
            }
        }
        is WorkspaceTool.InstallPermission -> AppearanceDialog(name, dismiss, stringResource(R.string.workspace_grant), installPermission, cancel) { AppearanceCopy(stringResource(R.string.workspace_install_permission)) }
        is WorkspaceTool.Output -> AppearanceDialog(name, dismiss, close, dismiss) {
            Column(Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState())) {
                if (tool.script) AppearanceCopy(stringResource(R.string.workspace_script_exit, tool.result.exitCode))
                SelectionContainer { AppearanceCopy(tool.result.output) }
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

private fun formatWorkspaceBytes(value: Long): String = when {
    value < 1024L -> "$value B"
    value < 1024L * 1024L -> "%.1f KB".format(value / 1024.0)
    value < 1024L * 1024L * 1024L -> "%.1f MB".format(value / (1024.0 * 1024.0))
    else -> "%.2f GB".format(value / (1024.0 * 1024.0 * 1024.0))
}
