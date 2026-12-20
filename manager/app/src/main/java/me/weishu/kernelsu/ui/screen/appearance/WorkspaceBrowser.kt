package me.weishu.kernelsu.ui.screen.appearance

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.basic.TextField as CouiTextField
import io.github.suqi8.coui.kmp.basic.Text as CouiText
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.files.WorkspaceAccessError
import me.weishu.kernelsu.files.WorkspaceBackend
import me.weishu.kernelsu.files.WorkspaceEntry
import me.weishu.kernelsu.files.WorkspaceFileType
import me.weishu.kernelsu.files.WorkspaceOperation
import me.weishu.kernelsu.files.WorkspaceStorage
import me.weishu.kernelsu.files.WorkspaceVolume
import me.weishu.kernelsu.files.workspaceAbsolutePath
import me.weishu.kernelsu.files.workspaceFileType
import me.weishu.kernelsu.files.workspaceParent
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.component.material.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.material.TonalCard
import me.weishu.kernelsu.ui.component.material.expressiveTopAppBarColors
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import rikka.shizuku.Shizuku
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

internal enum class FileWorkspaceAction {
    Open, OpenWith, Queue, Properties, Rename, NewFile, NewFolder, Run,
    CopyToOther, MoveToOther, Delete, Compress, Extract, Share, Bookmark, Checksum, Select, Copy, Cut, Terminal,
}

private data class WorkspaceClipboard(val paths: List<String>, val operation: WorkspaceOperation)

private data class WorkspaceColors(val accent: Color, val muted: Color, val selection: Color)

@Composable
private fun workspaceColors(): WorkspaceColors = when (LocalUiStyle.current) {
    UiStyle.Coui -> COUITheme.colorScheme.run {
        WorkspaceColors(primary, labelSecondary, primary.copy(alpha = 0.12f))
    }
    UiStyle.Miuix -> MiuixTheme.colorScheme.run {
        WorkspaceColors(primary, onSurfaceVariantSummary, primary.copy(alpha = 0.12f))
    }
    UiStyle.Material -> MaterialTheme.colorScheme.run {
        WorkspaceColors(primary, onSurfaceVariant, secondaryContainer)
    }
}

@Composable
private fun WorkspaceSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (LocalUiStyle.current == UiStyle.Material) {
        TonalCard(modifier = modifier, content = content)
    } else {
        AppearancePanel(modifier = modifier) { content() }
    }
}

@Composable
private fun WorkspaceButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(24.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(22.dp), tint = if (enabled) tint else tint.copy(alpha = 0.28f))
    }
}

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
    onTransfer: (String, WorkspaceOperation, String) -> Unit,
    onDelete: (List<String>, (List<String>) -> Unit) -> Unit,
    onBatch: (List<String>, WorkspaceOperation, String, (List<String>) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var chooseAccess by rememberSaveable { mutableStateOf(false) }
    var topMenu by rememberSaveable { mutableStateOf(false) }
    var showBookmarks by rememberSaveable { mutableStateOf(false) }
    var actionError by rememberSaveable { mutableStateOf<String?>(null) }
    var revision by rememberSaveable { mutableIntStateOf(0) }
    val shared = storage.sharedRoot
    var left by rememberSaveable { mutableStateOf(shared) }
    var right by rememberSaveable { mutableStateOf(shared) }
    var leftBack by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var leftForward by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var rightBack by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var rightForward by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var activeRight by rememberSaveable { mutableStateOf(false) }
    var selecting by remember(backend) { mutableStateOf(false) }
    var selection by remember(backend) { mutableStateOf(emptySet<String>()) }
    var jumpPane by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var clipboard by remember(backend) { mutableStateOf<WorkspaceClipboard?>(null) }
    var pasteTarget by remember(backend) { mutableStateOf<String?>(null) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    val volumes = remember(storage, revision) { storage.sharedVolumes() }
    val bookmarks = remember(storage, revision, showBookmarks, refreshFiles) { storage.bookmarks() }
    val bridgeIssue = remember(storage, revision, chooseAccess) { storage.bridgeAccessIssue() }
    fun boundary(path: String) = if (backend != WorkspaceBackend.Shared) "/" else {
        volumes.firstOrNull { path == it.path || path.startsWith("${it.path}/") }?.path ?: shared
    }
    val locations = if (backend == WorkspaceBackend.Shared) volumes else listOf(WorkspaceVolume("/", "/")) + volumes
    val active = if (activeRight) right else left
    val parent = workspaceParent(active, boundary(active))
    val ink = fileWorkspaceInk()
    val colors = workspaceColors()
    val activeSummary by produceState<me.weishu.kernelsu.files.WorkspaceDirectorySummary?>(null, backend, active, revision, refreshFiles) {
        value = null
        value = try { storage.summary(backend, active) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { null }
    }
    if (current) LifecycleResumeEffect(Unit) { revision++; onPauseOrDispose { } }
    DisposableEffect(Unit) {
        val permission = Shizuku.OnRequestPermissionResultListener { code, result ->
            if (code == WorkspaceStorage.PERMISSION_REQUEST) {
                revision++
                actionError = if (result == PackageManager.PERMISSION_GRANTED) null
                    else context.getString(R.string.workspace_bridge_denied)
            }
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
    fun navigate(path: String, rightPane: Boolean, record: Boolean = true) {
        val currentPath = if (rightPane) right else left
        if (path == currentPath) { activeRight = rightPane; return }
        if (rightPane) {
            if (record) {
                rightBack = (rightBack + currentPath).takeLast(50)
                rightForward = emptyList()
            }
            right = path
        } else {
            if (record) {
                leftBack = (leftBack + currentPath).takeLast(50)
                leftForward = emptyList()
            }
            left = path
        }
        activeRight = rightPane
    }
    fun goBack(rightPane: Boolean) {
        val history = if (rightPane) rightBack else leftBack
        if (history.isEmpty()) return
        val currentPath = if (rightPane) right else left
        val target = history.last()
        if (rightPane) { rightBack = history.dropLast(1); rightForward = rightForward + currentPath }
        else { leftBack = history.dropLast(1); leftForward = leftForward + currentPath }
        navigate(target, rightPane, false)
    }
    fun goForward(rightPane: Boolean) {
        val history = if (rightPane) rightForward else leftForward
        if (history.isEmpty()) return
        val currentPath = if (rightPane) right else left
        val target = history.last()
        if (rightPane) { rightForward = history.dropLast(1); rightBack = rightBack + currentPath }
        else { leftForward = history.dropLast(1); leftBack = leftBack + currentPath }
        navigate(target, rightPane, false)
    }
    fun swapPanes() {
        val formerLeft = left
        val formerBack = leftBack
        val formerForward = leftForward
        left = right
        leftBack = rightBack
        leftForward = rightForward
        right = formerLeft
        rightBack = formerBack
        rightForward = formerForward
        activeRight = !activeRight
    }
    fun grantShared() {
        runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, "package:${context.packageName}".toUri())) }
            .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }.onFailure { actionError = context.getString(R.string.workspace_shared_grant) } }
    }
    fun grant(pathBackend: WorkspaceBackend): (() -> Unit)? = when (pathBackend) {
        WorkspaceBackend.Shared -> ::grantShared
        WorkspaceBackend.Root -> null
        WorkspaceBackend.Bridge -> ({ runCatching { storage.requestBridgePermission() }.onFailure { error -> actionError = if (error is WorkspaceAccessError) context.getString(error.label) else error.localizedMessage } })
    }
    fun trigger(action: FileWorkspaceAction, path: String) { if (!staging) onFile(path, action) }
    fun clearSelection() { selecting = false; selection = emptySet() }
    fun clip(paths: List<String>, operation: WorkspaceOperation) {
        if (paths.isEmpty() || staging) return
        clipboard = WorkspaceClipboard(paths, operation)
        clearSelection()
    }
    fun selectFiles(paths: List<String>) {
        if (staging) return
        selecting = true
        selection = if (paths.size == 1 && paths[0] in selection) selection - paths[0]
            else selection + paths
    }
    fun paneAction(path: String, action: FileWorkspaceAction, other: String) {
        if (staging) return
        when (action) {
            FileWorkspaceAction.CopyToOther -> onTransfer(path, WorkspaceOperation.Copy, other)
            FileWorkspaceAction.MoveToOther -> onTransfer(path, WorkspaceOperation.Move, other)
            FileWorkspaceAction.Copy -> clip(listOf(path), WorkspaceOperation.Copy)
            FileWorkspaceAction.Cut -> clip(listOf(path), WorkspaceOperation.Move)
            FileWorkspaceAction.Select -> selectFiles(listOf(path))
            else -> trigger(action, path)
        }
    }
    BackHandler(current && !staging && (selecting || (if (activeRight) rightBack else leftBack).isNotEmpty() || parent != null)) {
        if (selecting) clearSelection()
        else if ((if (activeRight) rightBack else leftBack).isNotEmpty()) goBack(activeRight)
        else parent?.let { navigate(it, activeRight) }
    }
    val headerActions: @Composable RowScope.() -> Unit = {
        WorkspaceButton(Icons.Rounded.Menu, stringResource(R.string.workspace_locations), ink, !staging) {
            scope.launch { drawer.open() }
        }
        WorkspaceButton(Icons.Rounded.Refresh, stringResource(R.string.builtin_refresh), ink) { revision++ }
        WorkspaceButton(Icons.Rounded.MoreVert, stringResource(R.string.workspace_more), ink) { topMenu = true }
    }
    fun paneTitle(path: String) = volumes.firstOrNull { it.path == path }?.title ?: File(path).name.ifEmpty { path }
    val browser: @Composable (PaddingValues) -> Unit = { insets ->
        Column(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets)
            .padding(start = 12.dp, end = 12.dp, bottom = bottomPadding)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.weight(1f, fill = false).clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !staging, role = Role.Button) { chooseAccess = true }
                    .heightIn(min = 44.dp).padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Storage, null, Modifier.size(18.dp), tint = colors.accent)
                    WorkspaceTextLabel(stringResource(backend.label), Modifier.weight(1f, fill = false),
                        color = colors.accent, size = 14.sp, emphasized = true)
                    Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(18.dp), tint = colors.accent)
                }
                if (staging) CircularProgressIndicator(Modifier.size(20.dp), color = colors.accent, strokeWidth = 2.dp)
                else WorkspaceTextLabel(stringResource(R.string.workspace_queue_count, queued),
                    Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onQueue)
                        .padding(horizontal = 8.dp, vertical = 13.dp),
                    color = if (queued > 0) colors.accent else colors.muted, size = 13.sp)
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(ink.copy(alpha = 0.07f))
                .clickable(enabled = !staging, role = Role.Button, onClickLabel = stringResource(R.string.workspace_jump)) {
                    jumpPane = activeRight
                }.heightIn(min = 44.dp).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Folder, null, Modifier.size(19.dp), tint = colors.accent)
                key(active) {
                    WorkspaceTextLabel(active, Modifier.weight(1f).horizontalScroll(rememberScrollState(Int.MAX_VALUE)),
                        color = ink, size = 14.sp, emphasized = true)
                }
                Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp), tint = colors.muted)
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 36.dp).padding(horizontal = 5.dp, vertical = 8.dp)) {
                activeSummary?.let { summary ->
                    WorkspaceTextLabel(
                        stringResource(R.string.workspace_directory_stats, summary.directories, summary.files,
                            formatWorkspaceBytes(summary.bytes),
                            formatWorkspaceBytes((summary.totalBytes - summary.availableBytes).coerceAtLeast(0L)),
                            formatWorkspaceBytes(summary.totalBytes)),
                        color = colors.muted, size = 12.sp, maxLines = 2,
                    )
                }
            }
            if (selecting) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppearanceCopy(stringResource(R.string.workspace_selected_count, selection.size),
                        Modifier.align(Alignment.CenterVertically).padding(horizontal = 6.dp))
                    AppearanceAction(stringResource(R.string.workspace_copy), { clip(selection.toList(), WorkspaceOperation.Copy) }, selection.isNotEmpty() && !staging)
                    AppearanceAction(stringResource(R.string.workspace_cut), { clip(selection.toList(), WorkspaceOperation.Move) }, selection.isNotEmpty() && !staging)
                    AppearanceAction(stringResource(R.string.file_picker_delete), {
                        onDelete(selection.toList()) { failed ->
                            selection = failed.toSet()
                            selecting = failed.isNotEmpty()
                        }
                    }, selection.isNotEmpty() && !staging)
                    AppearanceAction(stringResource(R.string.workspace_clear_selection), ::clearSelection, !staging)
                }
            } else clipboard?.let { copied ->
                FlowRow(Modifier.fillMaxWidth()) {
                    AppearanceAction(stringResource(R.string.workspace_paste, copied.paths.size), { pasteTarget = active }, !staging)
                    AppearanceAction(stringResource(R.string.close), { clipboard = null }, !staging)
                }
            }
            Row(Modifier.weight(1f).fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkspacePane(Modifier.weight(1f), storage, backend, left, paneTitle(left), boundary(left), !activeRight, revision + refreshFiles, ink,
                    { activeRight = false }, { navigate(it, false) }, { jumpPane = false }, selecting, selection, ::selectFiles,
                    { selection = if (it.all(selection::contains)) selection - it.toSet() else selection + it }, grant(backend)) { path, action -> paneAction(path, action, right) }
                WorkspacePane(Modifier.weight(1f), storage, backend, right, paneTitle(right), boundary(right), activeRight, revision + refreshFiles, ink,
                    { activeRight = true }, { navigate(it, true) }, { jumpPane = true }, selecting, selection, ::selectFiles,
                    { selection = if (it.all(selection::contains)) selection - it.toSet() else selection + it }, grant(backend)) { path, action -> paneAction(path, action, left) }
            }
            WorkspaceSurface(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically) {
                    WorkspaceButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.workspace_history_back),
                        ink, !staging && (if (activeRight) rightBack else leftBack).isNotEmpty()) { goBack(activeRight) }
                    WorkspaceButton(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.workspace_history_forward),
                        ink, !staging && (if (activeRight) rightForward else leftForward).isNotEmpty()) { goForward(activeRight) }
                    WorkspaceButton(Icons.Rounded.Add, stringResource(R.string.workspace_new_file), colors.accent, !staging) {
                        trigger(FileWorkspaceAction.NewFile, active)
                    }
                    WorkspaceButton(Icons.Rounded.SwapHoriz, stringResource(R.string.workspace_swap_panes), ink, !staging) { swapPanes() }
                    WorkspaceButton(Icons.Rounded.ArrowUpward, stringResource(R.string.workspace_parent), ink, !staging && parent != null) {
                        parent?.let { navigate(it, activeRight) }
                    }
                }
            }
        }
    }
    val dialogs: @Composable () -> Unit = {
    val pane = jumpPane
    if (current && pane != null) WorkspaceJumpDialog(if (pane) right else left, { jumpPane = null }) {
        jumpPane = null
        navigate(it, pane)
    }
    if (current && chooseAccess) AppearanceDialog(stringResource(R.string.workspace_access_title), { chooseAccess = false }, stringResource(R.string.close), { chooseAccess = false }) {
        AppearanceCopy(stringResource(R.string.workspace_access_explainer))
        WorkspaceBackend.entries.forEach { option ->
            val issue = when (option) {
                WorkspaceBackend.Bridge -> bridgeIssue
                WorkspaceBackend.Shared -> R.string.workspace_shared_grant.takeUnless { Environment.isExternalStorageManager() }
                WorkspaceBackend.Root -> null
            }
            AppearanceChoice(stringResource(option.label), summary = issue?.let { stringResource(it) }, onClick = {
                if (backend != option) {
                    if (option == WorkspaceBackend.Shared) {
                        left = shared; right = shared
                        leftBack = emptyList(); rightBack = emptyList()
                        leftForward = emptyList(); rightForward = emptyList()
                    }
                    setBackend(option)
                }
                chooseAccess = false
                if (option == WorkspaceBackend.Shared && !Environment.isExternalStorageManager()) grantShared()
            })
        }
        if (bridgeIssue == R.string.workspace_bridge_grant) {
            AppearanceAction(stringResource(R.string.workspace_grant), { grant(WorkspaceBackend.Bridge)?.invoke() })
        }
        if (!asTab) AppearanceChoice(stringResource(R.string.appearance_back), onClick = { chooseAccess = false; navigator.pop() })
        AppearanceChoice(stringResource(R.string.workspace_terminal_here), onClick = { chooseAccess = false; trigger(FileWorkspaceAction.Terminal, active) })
    }
    if (current && topMenu) AppearanceDialog(stringResource(R.string.workspace_more), { topMenu = false }, stringResource(R.string.close), { topMenu = false }) {
        if (backend == WorkspaceBackend.Shared) AppearanceChoice(stringResource(R.string.workspace_search), onClick = { topMenu = false; showSearch = true })
        AppearanceChoice(stringResource(R.string.workspace_add_bookmark), onClick = { storage.addBookmark(active); topMenu = false; revision++ })
        AppearanceChoice(stringResource(R.string.workspace_bookmarks), summary = stringResource(R.string.workspace_bookmarks_summary), onClick = { topMenu = false; showBookmarks = true })
        AppearanceChoice(stringResource(R.string.workspace_refresh), onClick = { topMenu = false; revision++ })
        AppearanceChoice(stringResource(R.string.workspace_select_files), onClick = { topMenu = false; if (!staging) selecting = true })
        AppearanceChoice(stringResource(R.string.workspace_terminal_here), onClick = { topMenu = false; trigger(FileWorkspaceAction.Terminal, active) })
    }
    if (current && showSearch && backend == WorkspaceBackend.Shared) {
        WorkspaceSearchDialog(storage, active, { showSearch = false }) { result ->
            showSearch = false
            if (result.directory) navigate(result.path, activeRight)
            else {
                File(result.path).parent?.let { navigate(it, activeRight) }
                trigger(FileWorkspaceAction.Open, result.path)
            }
        }
    }
    if (current) pasteTarget?.let { target ->
        clipboard?.let { copied ->
            AppearanceDialog(stringResource(R.string.workspace_paste, copied.paths.size), { pasteTarget = null },
                stringResource(R.string.confirm), {
                    pasteTarget = null
                    onBatch(copied.paths, copied.operation, target) { failed ->
                        if (copied.operation == WorkspaceOperation.Move) clipboard = copied.copy(paths = failed).takeIf { failed.isNotEmpty() }
                    }
                }, cancelLabel = stringResource(android.R.string.cancel), confirmEnabled = !staging) {
                AppearanceCopy(stringResource(R.string.workspace_paste_detail, copied.paths.size, target))
            }
        }
    }
    if (current && showBookmarks) AppearanceDialog(stringResource(R.string.workspace_bookmarks), { showBookmarks = false }, stringResource(R.string.close), { showBookmarks = false }) {
        if (bookmarks.isEmpty()) AppearanceCopy(stringResource(R.string.workspace_bookmarks_empty))
        LazyColumn(Modifier.heightIn(max = 300.dp)) {
            items(bookmarks, key = { it.path }) { bookmark ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        AppearanceChoice(bookmark.path, onClick = {
                            showBookmarks = false
                            if (bookmark.directory) navigate(bookmark.path, activeRight)
                            else trigger(FileWorkspaceAction.Open, bookmark.path)
                        })
                    }
                    AppearanceIconButton(Icons.Rounded.Delete, stringResource(R.string.workspace_remove_bookmark)) {
                        storage.removeBookmark(bookmark.path)
                        revision++
                    }
                }
            }
        }
    }
    if (current) actionError?.let { error -> AppearanceDialog(stringResource(R.string.workspace_file_error), { actionError = null }, stringResource(R.string.close), { actionError = null }) { AppearanceCopy(error) } }
    }
    ModalNavigationDrawer(drawerState = drawer, gesturesEnabled = false, drawerContent = {
        ModalDrawerSheet(drawerContainerColor = fileWorkspaceSurface(), drawerContentColor = ink) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
                AppearanceCopy(stringResource(R.string.workspace_locations), title = true)
                locations.forEach { location ->
                    AppearanceChoice(location.title, summary = location.path, onClick = {
                        navigate(location.path, activeRight)
                        scope.launch { drawer.close() }
                    })
                }
                AppearanceChoice(stringResource(R.string.workspace_terminal_here), onClick = {
                    scope.launch { drawer.close(); trigger(FileWorkspaceAction.Terminal, active) }
                })
                AppearanceChoice(stringResource(R.string.workspace_access_title), onClick = {
                    scope.launch { drawer.close(); chooseAccess = true }
                })
            }
        }
    }) {
        WorkspacePage(asTab, onBack = { navigator.pop() }, actions = headerActions, overlays = dialogs, content = browser)
    }
}

@Composable
private fun WorkspaceJumpDialog(path: String, dismiss: () -> Unit, go: (String) -> Unit) {
    val field = rememberTextFieldState(path, initialSelection = TextRange(0, path.length))
    val focus = remember { FocusRequester() }
    val target = workspaceAbsolutePath(field.text.toString())
    AppearanceDialog(stringResource(R.string.workspace_jump), dismiss, stringResource(R.string.workspace_go),
        { target?.let(go) }, cancelLabel = stringResource(android.R.string.cancel), confirmEnabled = target != null) {
        WorkspaceField(field, stringResource(R.string.workspace_absolute_path), Modifier.focusRequester(focus))
        LaunchedEffect(focus) { focus.requestFocus() }
    }
}
@Composable
private fun WorkspacePage(
    asTab: Boolean,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    overlays: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val title = stringResource(R.string.file_workspace_title)
    val navigationIcon: @Composable () -> Unit = {
        if (!asTab) {
            AppearanceIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.appearance_back), onBack)
        }
    }
    val insets = if (asTab) WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        else WindowInsets.safeDrawing
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiPage(title, onBack = onBack.takeUnless { asTab }, compact = true,
            includeBottomInsets = !asTab, actions = actions, overlays = overlays, content = content)
        UiStyle.Miuix -> MiuixScaffold(
            containerColor = appPageColor(),
            topBar = {
                GlassTopAppBar(title = title, expandable = false, navigationIcon = navigationIcon, actions = actions)
            },
            popupHost = {},
            contentWindowInsets = insets,
        ) { padding -> content(padding); overlays() }
        UiStyle.Material -> ExpressiveScaffold(
            topBar = {
                TopAppBar(
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = navigationIcon,
                    actions = actions,
                    colors = expressiveTopAppBarColors(),
                )
            },
            contentWindowInsets = insets,
        ) { padding -> content(padding); overlays() }
    }
}

@Composable
private fun WorkspacePane(
    modifier: Modifier, storage: WorkspaceStorage, backend: WorkspaceBackend, path: String, title: String,
    boundary: String, active: Boolean, revision: Int, ink: Color,
    onFocus: () -> Unit, onPath: (String) -> Unit, onJump: () -> Unit,
    selecting: Boolean, selection: Set<String>, onSelect: (List<String>) -> Unit, onSelectShown: (List<String>) -> Unit,
    grant: (() -> Unit)?, onFile: (String, FileWorkspaceAction) -> Unit,
) {
    val context = LocalContext.current
    var chosenFile by rememberSaveable(path, backend) { mutableStateOf<String?>(null) }
    var chosenDirectory by rememberSaveable(path, backend) { mutableStateOf(false) }
    var toolsFor by rememberSaveable(path, backend) { mutableStateOf<String?>(null) }
    var filter by rememberSaveable(path) { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(WorkspaceSort.Name) }
    var options by rememberSaveable { mutableStateOf(false) }
    var showHidden by rememberSaveable { mutableStateOf(true) }
    val result by key(path, backend, revision) { produceState<Result<List<WorkspaceEntry>>?>(null) { value = try { Result.success(storage.list(backend, path)) } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) } } }
    val parent = workspaceParent(path, boundary)
    val colors = workspaceColors()
    val accent = colors.accent
    Column(modifier.fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(ink.copy(alpha = 0.055f))) {
        Row(Modifier.fillMaxWidth().background(if (active) colors.selection else ink.copy(alpha = 0.035f))
            .padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            WorkspaceTextLabel(title, Modifier.weight(1f).clickable(role = Role.Button,
                onClickLabel = stringResource(R.string.workspace_jump)) {
                onFocus(); onJump()
            }.padding(vertical = 12.dp), color = if (active) accent else ink, size = 14.sp, emphasized = true)
            WorkspaceButton(Icons.Rounded.MoreHoriz, stringResource(R.string.workspace_view_options),
                if (active) accent else colors.muted) {
                onFocus()
                options = true
            }
        }
        val error = result?.exceptionOrNull()
        val entries = result?.getOrNull()
        when {
            error != null -> Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val message = if (error is WorkspaceAccessError) context.getString(error.label) else context.getString(R.string.workspace_read_failed)
                WorkspaceTextLabel(message, maxLines = 4, color = ink, size = 13.sp)
                if (grant != null && error is WorkspaceAccessError && error.label in setOf(R.string.workspace_shared_grant, R.string.workspace_bridge_grant)) {
                    AppearanceAction(stringResource(R.string.workspace_grant), grant)
                }
            }
            entries == null -> Box(Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(22.dp), color = accent, strokeWidth = 2.dp)
            }
            else -> key(path, backend) {
                val shown = remember(entries, filter, sort, showHidden) {
                    entries.filter { (showHidden || !it.name.startsWith(".")) && it.name.contains(filter, ignoreCase = true) }
                        .sortedWith(compareByDescending<WorkspaceEntry> { it.directory }.then(sort.order))
                }
                LazyColumn(Modifier.fillMaxSize()) {
                    if (selecting && shown.isNotEmpty()) item {
                        val paths = remember(path, shown) { shown.map { File(path, it.name).absolutePath } }
                        val allChecked = paths.all(selection::contains)
                        AppearanceAction(stringResource(if (allChecked) R.string.workspace_deselect_visible else R.string.workspace_select_visible), {
                            onFocus()
                            onSelectShown(paths)
                        })
                    }
                    if (parent != null) item {
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onPath(parent) }.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(Icons.Rounded.Folder, stringResource(R.string.workspace_parent), Modifier.size(22.dp), tint = accent)
                            AppearanceCopy("..")
                        }
                    }
                    if (shown.isEmpty()) item {
                        AppearanceCopy(stringResource(if (entries.isEmpty()) R.string.workspace_empty_folder else R.string.workspace_no_results), Modifier.padding(10.dp))
                    }
                    items(shown, key = { it.name }) { item ->
                val target = File(path, item.name).absolutePath
                val type = workspaceFileType(target)
                val checked = target in selection
                val interaction = if (selecting) Modifier.toggleable(checked, role = Role.Checkbox, onValueChange = {
                    onFocus()
                    onSelect(listOf(target))
                }) else Modifier.combinedClickable(
                    onClick = { onFocus(); if (item.directory) onPath(target) else onFile(target, FileWorkspaceAction.Open) },
                    onLongClick = { onFocus(); chosenFile = target; chosenDirectory = item.directory },
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 1.dp)
                    .heightIn(min = 52.dp).clip(RoundedCornerShape(8.dp))
                    .background(if (checked) colors.selection else Color.Transparent)
                    .then(interaction).padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(if (checked) Icons.Rounded.CheckCircle else workspaceIcon(item.directory, type), null,
                        Modifier.size(22.dp), tint = if (checked || item.directory) accent else colors.muted)
                    Column(Modifier.weight(1f)) {
                        WorkspaceTextLabel(item.name, maxLines = 2, color = ink, size = 13.sp)
                        val date = remember(item.modified) {
                            if (item.modified > 0) java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,
                                java.text.DateFormat.SHORT).format(java.util.Date(item.modified)) else ""
                        }
                        WorkspaceTextLabel(listOfNotNull(date.takeIf { it.isNotEmpty() }, formatWorkspaceBytes(item.bytes).takeUnless { item.directory }).joinToString(" · "),
                            color = colors.muted, size = 11.sp)
                    }
                }
            } } }
        }
    }
    if (options) AppearanceDialog(stringResource(R.string.workspace_view_options), { options = false }, stringResource(R.string.close), { options = false }) {
        WorkspaceField(filter, { filter = it }, stringResource(R.string.workspace_filter))
        AppearanceToggle(stringResource(R.string.workspace_show_hidden), showHidden, { showHidden = it })
        WorkspaceSort.entries.forEach { option ->
            AppearanceChoice(stringResource(option.label), summary = if (sort == option) stringResource(R.string.appearance_selected_icon) else null,
                onClick = { sort = option; options = false })
        }
    }
    chosenFile?.let { file ->
        val type = workspaceFileType(file)
        AppearanceDialog(File(file).name, { chosenFile = null }, stringResource(R.string.close), { chosenFile = null }) {
            fun select(action: FileWorkspaceAction) { chosenFile = null; onFile(file, action) }
            val actions = buildList {
                fun addAction(label: Int, icon: ImageVector, action: FileWorkspaceAction) = add(WorkspaceMenuEntry(label, icon) { select(action) })
                addAction(R.string.workspace_copy_to_other, Icons.Rounded.ContentCopy, FileWorkspaceAction.CopyToOther)
                addAction(R.string.workspace_move_to_other, Icons.AutoMirrored.Rounded.DriveFileMove, FileWorkspaceAction.MoveToOther)
                addAction(R.string.file_picker_delete, Icons.Rounded.Delete, FileWorkspaceAction.Delete)
                addAction(R.string.file_picker_rename, Icons.Rounded.Edit, FileWorkspaceAction.Rename)
                add(WorkspaceMenuEntry(R.string.workspace_tools, Icons.Rounded.Build) { chosenFile = null; toolsFor = file })
                addAction(R.string.workspace_compress, Icons.Rounded.FolderZip, FileWorkspaceAction.Compress)
                addAction(R.string.workspace_properties, Icons.Rounded.Description, FileWorkspaceAction.Properties)
                if (!chosenDirectory) {
                    addAction(R.string.workspace_share, Icons.Rounded.Share, FileWorkspaceAction.Share)
                    addAction(R.string.workspace_open_with, Icons.Rounded.Description, FileWorkspaceAction.OpenWith)
                }
                addAction(R.string.workspace_add_bookmark, Icons.Rounded.BookmarkAdd, FileWorkspaceAction.Bookmark)
                addAction(R.string.workspace_select_files, Icons.Rounded.CheckCircle, FileWorkspaceAction.Select)
            }
            WorkspaceActionGrid(actions)
        }
    }
    toolsFor?.let { file ->
        val type = workspaceFileType(file)
        AppearanceDialog(stringResource(R.string.workspace_tools), { toolsFor = null }, stringResource(R.string.close), { toolsFor = null }) {
            val actions = buildList {
                fun addAction(label: Int, icon: ImageVector, action: FileWorkspaceAction) =
                    add(WorkspaceMenuEntry(label, icon) { toolsFor = null; onFile(file, action) })
                addAction(R.string.workspace_copy, Icons.Rounded.ContentCopy, FileWorkspaceAction.Copy)
                addAction(R.string.workspace_cut, Icons.AutoMirrored.Rounded.DriveFileMove, FileWorkspaceAction.Cut)
                if (!chosenDirectory) {
                    addAction(R.string.workspace_checksum, Icons.Rounded.Calculate, FileWorkspaceAction.Checksum)
                    if (type == WorkspaceFileType.Zip) {
                        addAction(R.string.workspace_extract, Icons.Rounded.Unarchive, FileWorkspaceAction.Extract)
                        addAction(R.string.file_workspace_add_zip, Icons.Rounded.FolderZip, FileWorkspaceAction.Queue)
                    }
                    if (type == WorkspaceFileType.Script) addAction(R.string.workspace_run_script, Icons.Rounded.Build, FileWorkspaceAction.Run)
                    if (type == WorkspaceFileType.Apk) addAction(R.string.workspace_install_apk, Icons.Rounded.Archive, FileWorkspaceAction.Open)
                }
            }
            WorkspaceActionGrid(actions)
        }
    }
}

private data class WorkspaceMenuEntry(val label: Int, val icon: ImageVector, val onClick: () -> Unit)

@Composable
private fun WorkspaceActionGrid(entries: List<WorkspaceMenuEntry>) {
    val colors = workspaceColors()
    val ink = fileWorkspaceInk()
    Column(Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState())) {
        entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { entry ->
                    Row(Modifier.weight(1f).heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClick = entry.onClick).padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(entry.icon, null, Modifier.size(19.dp), tint = colors.accent)
                        WorkspaceTextLabel(stringResource(entry.label), color = ink, size = 13.sp, maxLines = 2)
                    }
                }
                if (pair.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

private enum class WorkspaceSort(val label: Int, val order: Comparator<WorkspaceEntry>) {
    Name(R.string.workspace_sort_name, compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }),
    Newest(R.string.workspace_sort_newest, compareByDescending { it.modified }),
    Oldest(R.string.workspace_sort_oldest, compareBy { it.modified }),
    Largest(R.string.workspace_sort_largest, compareByDescending { it.bytes }),
}

@Composable
private fun WorkspaceTextLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color,
    size: TextUnit,
    maxLines: Int = 1,
    emphasized: Boolean = false,
) {
    val ui = LocalUiStyle.current
    val base = when (ui) {
        UiStyle.Coui -> COUITheme.textStyles.bodyS
        UiStyle.Miuix -> MiuixTheme.textStyles.body2
        UiStyle.Material -> MaterialTheme.typography.bodySmall
    }
    val style: TextStyle = base.copy(fontSize = size, lineHeight = (size.value + 4).sp,
        fontWeight = if (emphasized) FontWeight.SemiBold else base.fontWeight)
    when (ui) {
        UiStyle.Coui -> CouiText(text, modifier, color = color, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
        UiStyle.Miuix -> MiuixText(text, modifier, color = color, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
        UiStyle.Material -> Text(text, modifier, color = color, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun WorkspaceField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
) {
    val field = rememberTextFieldState(value)
    val update = rememberUpdatedState(onChange)
    // Fields own cursor/IME state; changing the document resets the editor at its call site.
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { update.value(it) } }
    WorkspaceField(field, label, modifier, lineLimits)
}

@Composable
internal fun WorkspaceField(
    field: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
) {
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiTextField(state = field, modifier = modifier.fillMaxWidth(), label = label, lineLimits = lineLimits)
        UiStyle.Miuix -> MiuixTextField(state = field, modifier = modifier.fillMaxWidth(), lineLimits = lineLimits,
            label = label)
        UiStyle.Material -> OutlinedTextField(state = field, modifier = modifier.fillMaxWidth(), lineLimits = lineLimits,
            label = { Text(label) })
    }
}

internal fun formatWorkspaceBytes(value: Long): String = when {
    value < 1024L -> "$value B"
    value < 1024L * 1024L -> "%.1f KB".format(value / 1024.0)
    value < 1024L * 1024L * 1024L -> "%.1f MB".format(value / (1024.0 * 1024.0))
    else -> "%.2f GB".format(value / (1024.0 * 1024.0 * 1024.0))
}

private fun workspaceIcon(directory: Boolean, type: WorkspaceFileType) = when {
    directory -> Icons.Rounded.Folder
    type == WorkspaceFileType.Zip -> Icons.Rounded.Archive
    type == WorkspaceFileType.Script -> Icons.Rounded.Build
    else -> Icons.Rounded.Description
}
