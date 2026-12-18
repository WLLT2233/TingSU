package me.weishu.kernelsu.ui.screen.appearance

import android.content.Intent
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.CancellationException
import io.github.suqi8.coui.kmp.theme.COUITheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.files.WorkspaceAccessError
import me.weishu.kernelsu.files.WorkspaceBackend
import me.weishu.kernelsu.files.WorkspaceEntry
import me.weishu.kernelsu.files.WorkspaceStorage
import me.weishu.kernelsu.files.WorkspaceVolume
import me.weishu.kernelsu.files.workspaceParent
import me.weishu.kernelsu.files.workspaceAbsolutePath
import me.weishu.kernelsu.files.WorkspaceFileType
import me.weishu.kernelsu.files.workspaceFileType
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Route
import rikka.shizuku.Shizuku
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

internal enum class FileWorkspaceAction { Open, OpenWith, Queue, Properties, Rename, NewFolder, Run }

@Composable
internal fun WorkspaceBrowser(
    storage: WorkspaceStorage,
    backend: WorkspaceBackend,
    setBackend: (WorkspaceBackend) -> Unit,
    queued: Int,
    onQueue: () -> Unit,
    staging: Boolean,
    bottomPadding: Dp,
    current: Boolean,
    asTab: Boolean,
    refreshFiles: Int,
    onFile: (String, FileWorkspaceAction) -> Unit,
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    var chooseAccess by rememberSaveable { mutableStateOf(false) }
    var actionError by rememberSaveable { mutableStateOf<String?>(null) }
    var revision by rememberSaveable { mutableIntStateOf(0) }
    val shared = storage.sharedRoot
    var left by rememberSaveable { mutableStateOf(shared) }
    var right by rememberSaveable { mutableStateOf(shared) }
    var activeRight by rememberSaveable { mutableStateOf(false) }
    val volumes = remember(storage, revision) { storage.sharedVolumes() }
    fun boundary(path: String) = if (backend != WorkspaceBackend.Shared) "/" else {
        volumes.firstOrNull { path == it.path || path.startsWith("${it.path}/") }?.path ?: shared
    }
    val locations = if (backend == WorkspaceBackend.Shared) volumes else
        listOf(WorkspaceVolume("/", "/")) + volumes
    val active = if (activeRight) right else left
    val parent = workspaceParent(active, boundary(active))
    val ink = fileWorkspaceInk()
    val panel = appBackgroundColor()

    if (current) {
        LifecycleResumeEffect(Unit) {
            revision++
            onPauseOrDispose { }
        }
    }
    DisposableEffect(Unit) {
        val permission = Shizuku.OnRequestPermissionResultListener { code, _ ->
            if (code == WorkspaceStorage.PERMISSION_REQUEST) revision++
        }
        val connected = Shizuku.OnBinderReceivedListener { revision++ }
        val disconnected = Shizuku.OnBinderDeadListener { revision++ }
        Shizuku.addRequestPermissionResultListener(permission)
        Shizuku.addBinderReceivedListener(connected)
        Shizuku.addBinderDeadListener(disconnected)
        onDispose {
            Shizuku.removeRequestPermissionResultListener(permission)
            Shizuku.removeBinderReceivedListener(connected)
            Shizuku.removeBinderDeadListener(disconnected)
        }
    }
    BackHandler(current && parent != null && !staging) {
        if (activeRight) right = parent.orEmpty() else left = parent.orEmpty()
    }

    val grantShared = {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                "package:${context.packageName}".toUri()))
        }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
                .onFailure { actionError = context.getString(R.string.workspace_shared_grant) }
        }
        Unit
    }
    val insets = if (asTab) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
        else Modifier.safeDrawingPadding()
    Column(Modifier.fillMaxSize().background(panel).then(insets).padding(start = 8.dp, end = 8.dp, bottom = bottomPadding)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (!asTab) AppearanceIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.appearance_back)) { navigator.pop() }
            Text(stringResource(R.string.file_workspace_title), Modifier.weight(1f), color = ink,
                fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            AppearanceIconButton(Icons.Rounded.Refresh, stringResource(R.string.builtin_refresh)) { revision++ }
            AppearanceIconButton(Icons.Rounded.CreateNewFolder, stringResource(R.string.file_picker_new_folder)) {
                if (!staging) onFile(active, FileWorkspaceAction.NewFolder)
            }
            AppearanceIconButton(Icons.Rounded.Archive, stringResource(R.string.workspace_queue_count, queued), onQueue)
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.clip(RoundedCornerShape(20.dp)).background(ink.copy(alpha = 0.07f))
                    .clickable { if (!staging) chooseAccess = true }.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Security, null, Modifier.size(16.dp), tint = ink)
                Text(stringResource(backend.label), color = ink, fontSize = 13.sp)
            }
            if (staging) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text(stringResource(R.string.workspace_queue_count, queued), Modifier.clickable(onClick = onQueue).padding(8.dp),
                color = ink.copy(alpha = 0.75f), fontSize = 12.sp)
        }
        Row(Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            fun grant(pathBackend: WorkspaceBackend): (() -> Unit)? = when (pathBackend) {
                WorkspaceBackend.Shared -> grantShared
                WorkspaceBackend.Root -> null
                WorkspaceBackend.Bridge -> {
                    {
                        runCatching { storage.requestBridgePermission() }.onFailure { e ->
                            actionError = if (e is WorkspaceAccessError) context.getString(e.label) else e.localizedMessage
                        }
                    }
                }
            }
            WorkspacePane(Modifier.weight(1f), storage, backend, left, boundary(left), !activeRight, revision + refreshFiles, ink,
                locations, onFocus = { activeRight = false }, onPath = { left = it; activeRight = false }, grant = grant(backend), onFile = onFile)
            WorkspacePane(Modifier.weight(1f), storage, backend, right, boundary(right), activeRight, revision + refreshFiles, ink,
                locations, onFocus = { activeRight = true }, onPath = { right = it; activeRight = true }, grant = grant(backend), onFile = onFile)
        }
    }
    if (chooseAccess) AppearanceDialog(
        title = stringResource(R.string.workspace_access_title),
        onDismiss = { chooseAccess = false },
        confirmLabel = stringResource(R.string.close),
        onConfirm = { chooseAccess = false },
    ) {
        AppearanceCopy(stringResource(R.string.workspace_access_explainer))
        WorkspaceBackend.entries.forEach { option ->
            AppearanceChoice(stringResource(option.label), onClick = {
                if (backend != option) {
                    if (option == WorkspaceBackend.Shared) {
                        left = shared
                        right = shared
                    }
                    setBackend(option)
                }
                chooseAccess = false
                if (option == WorkspaceBackend.Shared && !Environment.isExternalStorageManager()) grantShared()
            })
        }
        AppearanceChoice(stringResource(R.string.file_terminal), onClick = {
            chooseAccess = false
            navigator.push(Route.Terminal)
        })
    }
    actionError?.let { error ->
        AppearanceDialog(stringResource(R.string.workspace_file_error), { actionError = null }, stringResource(R.string.close),
            { actionError = null }) { AppearanceCopy(error) }
    }
}

@Composable
private fun WorkspacePane(
    modifier: Modifier,
    storage: WorkspaceStorage,
    backend: WorkspaceBackend,
    path: String,
    boundary: String,
    active: Boolean,
    revision: Int,
    ink: Color,
    locations: List<WorkspaceVolume>,
    onFocus: () -> Unit,
    onPath: (String) -> Unit,
    grant: (() -> Unit)?,
    onFile: (String, FileWorkspaceAction) -> Unit,
) {
    val context = LocalContext.current
    var chosenFile by rememberSaveable(path, backend) { mutableStateOf<String?>(null) }
    var chosenDirectory by rememberSaveable(path, backend) { mutableStateOf(false) }
    var chooseLocation by rememberSaveable { mutableStateOf(false) }
    var address by rememberSaveable { mutableStateOf(path) }
    val result by key(path, backend, revision) {
        produceState<Result<List<WorkspaceEntry>>?>(null) {
            value = try {
                Result.success(storage.list(backend, path))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
    val parent = workspaceParent(path, boundary)
    val accent = when (LocalUiStyle.current) {
        UiStyle.Coui -> COUITheme.colorScheme.primary
        UiStyle.Miuix -> MiuixTheme.colorScheme.primary
        UiStyle.Material -> MaterialTheme.colorScheme.primary
    }
    Column(modifier.fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(ink.copy(alpha = 0.035f))) {
        Row(
            Modifier.fillMaxWidth().background(if (active) accent.copy(alpha = 0.17f) else ink.copy(alpha = 0.07f))
                .padding(start = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(path, Modifier.weight(1f).clickable { onFocus(); address = path; chooseLocation = true }.padding(vertical = 6.dp),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                color = ink, fontSize = 11.sp, lineHeight = 14.sp)
            AppearanceIconButton(Icons.Rounded.ArrowUpward, stringResource(R.string.workspace_parent)) {
                if (parent != null) onPath(parent) else onFocus()
            }
        }
        val error = result?.exceptionOrNull()
        val entries = result?.getOrNull()
        when {
            error != null -> Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val message = if (error is WorkspaceAccessError) context.getString(error.label) else context.getString(R.string.workspace_read_failed)
                Text(message, color = ink, fontSize = 13.sp)
                if (grant != null && error is WorkspaceAccessError &&
                    error.label in setOf(R.string.workspace_shared_grant, R.string.workspace_bridge_grant)) {
                    FilledTonalButton(onClick = grant) { Text(stringResource(R.string.workspace_grant)) }
                }
            }
            entries == null -> Box(Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            }
            entries.isEmpty() -> Text(stringResource(R.string.workspace_empty_folder), Modifier.padding(10.dp),
                color = ink.copy(alpha = 0.72f), fontSize = 13.sp)
            else -> key(path, backend) {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(entries, key = { it.name }) { item ->
                        val zip = item.name.endsWith(".zip", ignoreCase = true)
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 46.dp).combinedClickable(
                                onClick = {
                                    onFocus()
                                    val target = File(path, item.name).absolutePath
                                    if (item.directory) onPath(target) else onFile(target, FileWorkspaceAction.Open)
                                },
                                onLongClick = {
                                    onFocus()
                                    chosenFile = File(path, item.name).absolutePath
                                    chosenDirectory = item.directory
                                },
                            ).padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(if (item.directory) Icons.Rounded.Folder else if (zip) Icons.Rounded.Archive else Icons.Rounded.Description,
                                null, Modifier.size(19.dp), tint = if (item.directory) accent else ink.copy(alpha = 0.66f))
                            Text(item.name, maxLines = 2, overflow = TextOverflow.Ellipsis, color = ink, fontSize = 13.sp, lineHeight = 16.sp)
                        }
                        HorizontalDivider(color = ink.copy(alpha = 0.06f))
                    }
                }
            }
        }
    }
    val target = workspaceAbsolutePath(address)
    if (chooseLocation) AppearanceDialog(
        stringResource(R.string.workspace_locations), { chooseLocation = false }, stringResource(R.string.workspace_go),
        { target?.let { chooseLocation = false; onPath(it) } },
        cancelLabel = stringResource(android.R.string.cancel), confirmEnabled = target != null,
    ) {
        OutlinedTextField(address, { address = it }, label = { Text(stringResource(R.string.workspace_absolute_path)) },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
        AppearanceChoice(stringResource(R.string.workspace_downloads), onClick = {
            chooseLocation = false
            onPath(File(storage.sharedRoot, "Download").absolutePath)
        })
        locations.forEach { location ->
            AppearanceChoice(location.title, summary = location.path, onClick = {
                chooseLocation = false
                onPath(location.path)
            })
        }
    }
    chosenFile?.let { file ->
        val type = workspaceFileType(file)
        AppearanceDialog(File(file).name, { chosenFile = null }, stringResource(R.string.close), { chosenFile = null }) {
            fun select(action: FileWorkspaceAction) { chosenFile = null; onFile(file, action) }
            if (!chosenDirectory) {
                AppearanceChoice(stringResource(if (type == WorkspaceFileType.Apk) R.string.workspace_install_apk else R.string.workspace_open_file),
                    onClick = { select(FileWorkspaceAction.Open) })
                if (type != WorkspaceFileType.Apk) AppearanceChoice(stringResource(R.string.workspace_open_with), onClick = { select(FileWorkspaceAction.OpenWith) })
                if (type == WorkspaceFileType.Zip) AppearanceChoice(stringResource(R.string.file_workspace_add_zip), onClick = { select(FileWorkspaceAction.Queue) })
                if (type == WorkspaceFileType.Script) AppearanceChoice(stringResource(R.string.workspace_run_script), onClick = { select(FileWorkspaceAction.Run) })
            }
            AppearanceChoice(stringResource(R.string.workspace_properties), onClick = { select(FileWorkspaceAction.Properties) })
            AppearanceChoice(stringResource(R.string.file_picker_rename), onClick = { select(FileWorkspaceAction.Rename) })
        }
    }
}
