package me.weishu.kernelsu.ui.screen.appearance

import android.net.Uri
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.component.ImportFileType
import me.weishu.kernelsu.ui.component.rememberFloatingFilePicker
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
internal fun FileWorkspaceScreen(route: Route.FileWorkspace) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    var sources by rememberSaveable(route.incoming) { mutableStateOf(ArrayList(route.incoming)) }
    var selected by rememberSaveable(route.incoming) { mutableStateOf(arrayListOf<String>()) }
    var pending by rememberSaveable(route.incoming) { mutableStateOf(arrayListOf<String>()) }
    var checking by remember { mutableStateOf(false) }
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
    val browse = rememberFloatingFilePicker(R.string.file_workspace_title, ImportFileType.All, multiple = true) { picked ->
        sources = ArrayList((sources + picked.map(Uri::toString)).distinct().take(MAX_INCOMING_FILES))
    }
    val addModules = rememberFloatingFilePicker(R.string.file_workspace_add_zip, ImportFileType.Zip, multiple = true) { picked ->
        val additions = picked.map(Uri::toString)
        sources = ArrayList((sources + additions).distinct().take(MAX_INCOMING_FILES))
        selected = ArrayList((selected + additions).distinct().filter { it in sources })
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
        else if (batch.isNotEmpty() && navigator.current() == route) {
            navigator.push(Route.Flash(FlashIt.FlashModules(batch)))
        }
    }
    WorkspaceFrame(stringResource(R.string.file_workspace_title)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AppearanceAction(stringResource(R.string.file_workspace_browse), browse)
            AppearanceAction(stringResource(R.string.file_workspace_add_zip), addModules)
            AppearanceAction(stringResource(R.string.file_terminal), { navigator.push(Route.Terminal) })
        }
        AppearanceCopy(stringResource(R.string.file_workspace_hint))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
    if (pendingFiles.isNotEmpty() && !checking) AppearanceDialog(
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
