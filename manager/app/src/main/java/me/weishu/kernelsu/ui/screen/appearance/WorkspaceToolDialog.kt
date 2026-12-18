package me.weishu.kernelsu.ui.screen.appearance

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.files.WorkspaceBackend
import me.weishu.kernelsu.files.WorkspaceCommandResult
import me.weishu.kernelsu.files.WorkspaceOperation
import me.weishu.kernelsu.files.WorkspaceProperties
import me.weishu.kernelsu.files.WorkspaceText
import me.weishu.kernelsu.files.WorkspaceZipEntry
import me.weishu.kernelsu.files.workspaceValidMode
import me.weishu.kernelsu.files.workspaceValidName
import java.io.File
import java.util.Date

internal sealed interface WorkspaceTool {
    val path: String

    data class Text(override val path: String, val preview: WorkspaceText) : WorkspaceTool
    data class Zip(override val path: String, val entries: List<WorkspaceZipEntry>) : WorkspaceTool
    data class Properties(override val path: String, val backend: WorkspaceBackend, val data: WorkspaceProperties) : WorkspaceTool
    data class Change(override val path: String, val backend: WorkspaceBackend, val action: FileWorkspaceAction) : WorkspaceTool
    data class InstallPermission(override val path: String) : WorkspaceTool
    data class Output(override val path: String, val result: WorkspaceCommandResult) : WorkspaceTool
}

@Composable
internal fun WorkspaceToolDialog(
    tool: WorkspaceTool,
    dismiss: () -> Unit,
    installPermission: () -> Unit,
    change: (String, WorkspaceBackend, WorkspaceOperation, String) -> Unit,
) {
    val name = File(tool.path).name.ifEmpty { tool.path }
    val close = stringResource(R.string.close)
    val cancel = stringResource(android.R.string.cancel)
    val save = stringResource(R.string.confirm)
    when (tool) {
        is WorkspaceTool.Text -> AppearanceDialog(name, dismiss, close, dismiss) {
            Column(Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState())) {
                if (tool.preview.truncated) AppearanceCopy(stringResource(R.string.workspace_preview_truncated))
                SelectionContainer { AppearanceCopy(tool.preview.content.ifEmpty { stringResource(R.string.workspace_empty_file) }) }
            }
        }
        is WorkspaceTool.Zip -> AppearanceDialog(name, dismiss, close, dismiss) {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 350.dp)) {
                if (tool.entries.isEmpty()) item { AppearanceCopy(stringResource(R.string.workspace_empty_file)) }
                if (tool.entries.size > 2_000) item { AppearanceCopy(stringResource(R.string.workspace_preview_truncated)) }
                items(tool.entries.take(2_000)) { entry ->
                    AppearanceCopy(if (entry.directory || entry.size < 0) entry.name else entry.name + "  -  " + entry.size + " B")
                }
            }
        }
        is WorkspaceTool.Properties -> {
            val date = Date(tool.data.modified * 1000L)
            val context = LocalContext.current
            var mode by rememberSaveable(tool.path) { mutableStateOf(tool.data.mode) }
            AppearanceDialog(stringResource(R.string.workspace_properties), dismiss, save,
                { if (mode == tool.data.mode) dismiss() else change(tool.path, tool.backend, WorkspaceOperation.Mode, mode) },
                cancel, confirmEnabled = workspaceValidMode(mode)) {
                SelectionContainer { AppearanceCopy(tool.path) }
                AppearanceCopy(stringResource(R.string.workspace_property_values, tool.data.bytes,
                    DateFormat.getMediumDateFormat(context).format(date) + " " + DateFormat.getTimeFormat(context).format(date),
                    tool.data.uid, tool.data.gid))
                OutlinedTextField(mode, { mode = it }, label = { Text(stringResource(R.string.workspace_permission_octal)) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                AppearanceCopy(stringResource(R.string.workspace_permission_limits))
            }
        }
        is WorkspaceTool.Change -> {
            val operation = when (tool.action) {
                FileWorkspaceAction.Rename -> WorkspaceOperation.Rename
                FileWorkspaceAction.NewFolder -> WorkspaceOperation.NewFolder
                else -> WorkspaceOperation.Script
            }
            val label = when (operation) {
                WorkspaceOperation.Rename -> R.string.file_picker_rename
                WorkspaceOperation.NewFolder -> R.string.file_picker_new_folder
                else -> R.string.workspace_run_script
            }
            var value by rememberSaveable(tool.path, operation) {
                mutableStateOf(if (operation == WorkspaceOperation.Rename) name else "")
            }
            val script = operation == WorkspaceOperation.Script
            AppearanceDialog(stringResource(label), dismiss, if (script) stringResource(label) else save,
                { change(tool.path, tool.backend, operation, value) }, cancel,
                confirmEnabled = script || (workspaceValidName(value) && (operation != WorkspaceOperation.Rename || value != name))) {
                if (script) {
                    AppearanceCopy(stringResource(R.string.workspace_run_warning, stringResource(tool.backend.label), tool.path))
                } else {
                    OutlinedTextField(value, { value = it }, label = { Text(stringResource(R.string.workspace_name)) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                }
            }
        }
        is WorkspaceTool.InstallPermission -> AppearanceDialog(name, dismiss, stringResource(R.string.workspace_grant),
            installPermission, cancel) { AppearanceCopy(stringResource(R.string.workspace_install_permission)) }
        is WorkspaceTool.Output -> AppearanceDialog(name, dismiss, close, dismiss) {
            Column(Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState())) {
                AppearanceCopy(stringResource(R.string.workspace_script_exit, tool.result.exitCode))
                SelectionContainer { AppearanceCopy(tool.result.output) }
            }
        }
    }
}
