package me.weishu.kernelsu.ui.component

import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import android.view.WindowManager
import android.webkit.MimeTypeMap
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.files.WorkspaceAccessError
import me.weishu.kernelsu.files.WorkspaceBackend
import me.weishu.kernelsu.files.WorkspaceEntry
import me.weishu.kernelsu.files.WorkspaceStorage
import me.weishu.kernelsu.files.workspaceParent
import me.weishu.kernelsu.ui.screen.appearance.AppearanceAction
import me.weishu.kernelsu.ui.screen.appearance.AppearanceChoice
import me.weishu.kernelsu.ui.screen.appearance.AppearanceCopy
import me.weishu.kernelsu.ui.screen.appearance.AppearanceToggle
import me.weishu.kernelsu.ui.screen.appearance.WorkspaceField
import me.weishu.kernelsu.ui.screen.appearance.appBackgroundColor
import me.weishu.kernelsu.ui.screen.appearance.fileWorkspaceInk
import me.weishu.kernelsu.ui.screen.appearance.formatWorkspaceBytes
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.util.isLandscapeWindow
import java.io.File
import java.util.Locale
import java.util.function.Consumer

internal enum class ImportFileType(private val extensions: Set<String>, private val mimeTypes: List<String> = emptyList()) {
    Wallpaper(setOf("png", "jpeg", "jpg", "webp"), listOf("image/png", "image/jpeg", "image/webp")),
    Image(emptySet(), listOf("image/*")),
    Font(setOf("ttf", "otf"), listOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-opentype")),
    Zip(setOf("zip"), listOf("application/zip", "application/x-zip", "application/x-zip-compressed")),
    Theme(setOf("tingsutheme")),
    BootImage(setOf("img")),
    Lkm(setOf("ko"));

    fun accepts(name: String, mime: String): Boolean =
        extensions.any { name.endsWith(".$it", ignoreCase = true) } ||
            mimeTypes.any { it == mime || (it.endsWith("/*") && mime.startsWith(it.dropLast(1))) }
}

internal fun webFileAccepts(acceptTypes: List<String>, name: String, mime: String): Boolean {
    val types = acceptTypes.flatMap { it.split(',') }.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }
    return types.isEmpty() || types.any {
        it == "*/*" || it == mime || (it.startsWith('.') && name.endsWith(it, ignoreCase = true)) ||
            (it.endsWith("/*") && mime.startsWith(it.dropLast(1)))
    }
}

@Composable
internal fun rememberFloatingSingleFilePicker(
    @StringRes title: Int,
    type: ImportFileType,
    onPicked: (Uri) -> Unit,
): () -> Unit = rememberFloatingFilePicker(title, type) { files -> files.firstOrNull()?.let(onPicked) }

@Composable
internal fun rememberFloatingFilePicker(
    @StringRes title: Int,
    type: ImportFileType,
    multiple: Boolean = false,
    onPicked: (List<Uri>) -> Unit,
): () -> Unit {
    var open by rememberSaveable { mutableStateOf(false) }
    if (open) SharedStorageFilePicker(
        stringResource(title), multiple, accepts = type::accepts,
        imageGrid = type == ImportFileType.Image || type == ImportFileType.Wallpaper,
    ) { files ->
        open = false
        if (files != null) onPicked(files)
    }
    return remember { { open = true } }
}

// Only explicitly selected shared files are copied to the app's private FileProvider staging area.
@Composable
internal fun SharedStorageFilePicker(
    title: String,
    multiple: Boolean,
    accepts: (String, String) -> Boolean,
    imageGrid: Boolean = false,
    onResult: (List<Uri>?) -> Unit,
) {
    val context = LocalContext.current
    val storage = remember(context) { WorkspaceStorage(context) }
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var granted by remember { mutableStateOf(Environment.isExternalStorageManager()) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = Environment.isExternalStorageManager()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val volumes = remember(storage, granted) { storage.sharedVolumes() }
    var root by rememberSaveable { mutableStateOf(storage.sharedRoot) }
    var path by rememberSaveable { mutableStateOf(storage.sharedRoot) }
    var marked by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var query by rememberSaveable(path) { mutableStateOf("") }
    val entries by key(path, granted) {
        produceState<Result<List<WorkspaceEntry>>?>(null) {
            if (granted) value = try {
                Result.success(storage.list(WorkspaceBackend.Shared, path))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
    val candidates = remember(entries, query, accepts) {
        entries?.getOrNull()?.filter { entry ->
            entry.name.contains(query.trim(), ignoreCase = true) &&
                (entry.directory || accepts(entry.name, MimeTypeMap.getSingleton()
                    .getMimeTypeFromExtension(File(entry.name).extension.lowercase(Locale.ROOT)).orEmpty()))
        }
    }
    val quickFolders by produceState(emptyList<String>(), storage, root, granted) {
        value = emptyList()
        if (granted) {
            val names = if (imageGrid) listOf("DCIM", "Pictures", "Download") else listOf("Download", "Documents", "DCIM")
            try {
                val folders = storage.list(WorkspaceBackend.Shared, root).filter { it.directory }.map { it.name }.toSet()
                value = names.filter { it in folders }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Root/parent navigation still works if a storage volume disappeared.
            }
        }
    }
    fun navigate(target: String) {
        if (!busy) { failure = null; path = target }
    }
    fun select(paths: List<String>) {
        if (busy || paths.isEmpty()) return
        busy = true
        failure = null
        scope.launch {
            val files = try {
                paths.map { storage.stage(WorkspaceBackend.Shared, it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = if (e is WorkspaceAccessError) context.getString(e.label)
                    else e.localizedMessage ?: context.getString(R.string.workspace_read_failed)
                return@launch
            } finally {
                busy = false
            }
            onResult(files)
        }
    }
    fun requestAccess() {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, "package:${context.packageName}".toUri()))
        }.recoverCatching {
            context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }.onFailure { failure = context.getString(R.string.workspace_shared_grant) }
    }
    val landscape = isLandscapeWindow()
    Dialog(onDismissRequest = {
        if (!busy) {
            val parent = workspaceParent(path, root)
            if (parent != null) navigate(parent) else onResult(null)
        }
    },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val frosted = filePickerBlurEnabled()
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(12.dp)) {
            Column(
                Modifier.align(if (landscape) Alignment.Center else Alignment.BottomCenter)
                    .widthIn(max = if (landscape) 860.dp else 600.dp)
                    .fillMaxWidth().fillMaxHeight(if (landscape) 1f else 0.88f)
                    .clip(RoundedCornerShape(26.dp))
                    .background(appBackgroundColor().copy(alpha = if (frosted) 0.86f else 1f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppearanceCopy(title, title = true)
                if (granted) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        workspaceParent(path, root)?.let { parent ->
                            AppearanceAction(stringResource(R.string.file_picker_parent), { navigate(parent) }, enabled = !busy)
                        }
                        volumes.forEach { volume ->
                            AppearanceAction(volume.title, {
                                root = volume.path
                                navigate(volume.path)
                            }, enabled = !busy)
                        }
                        quickFolders.forEach { folder ->
                            AppearanceAction(folder, { navigate(File(root, folder).path) }, enabled = !busy)
                        }
                    }
                    Text(path, color = fileWorkspaceInk().copy(alpha = 0.8f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (!imageGrid) {
                        WorkspaceField(query, { if (!busy) query = it }, stringResource(R.string.workspace_filter))
                    }
                } else {
                    AppearanceCopy(stringResource(R.string.workspace_shared_grant))
                    AppearanceAction(stringResource(R.string.workspace_grant), ::requestAccess)
                }
                failure?.let { AppearanceCopy(it) }
                val message = when {
                    !granted -> null
                    entries == null -> R.string.file_picker_loading
                    candidates == null -> R.string.file_picker_unreadable
                    candidates.isEmpty() -> R.string.file_picker_empty
                    else -> null
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (message != null) AppearanceCopy(stringResource(message), Modifier.padding(8.dp))
                    if (candidates != null && granted) key(path) {
                        if (imageGrid && !multiple) {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(100.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                gridItems(candidates, key = { it.name }) { entry ->
                                    val child = File(path, entry.name).path
                                    PickerImageTile(entry, child, storage, !busy) {
                                        if (entry.directory) navigate(child) else select(listOf(child))
                                    }
                                }
                            }
                        } else LazyColumn {
                            items(candidates, key = { it.name }) { entry ->
                                val child = File(path, entry.name).path
                                val icon = if (entry.directory) Icons.Rounded.Folder else Icons.AutoMirrored.Rounded.InsertDriveFile
                                if (entry.directory) {
                                    AppearanceChoice(entry.name, leading = { Icon(icon, null, tint = fileWorkspaceInk()) },
                                        onClick = { navigate(child) }, enabled = !busy)
                                } else if (multiple) {
                                    AppearanceToggle(entry.name, child in marked, { checked ->
                                        marked = ArrayList(if (checked) (marked + child).distinct() else marked - child)
                                    }, summary = formatWorkspaceBytes(entry.bytes), enabled = !busy)
                                } else {
                                    AppearanceChoice(entry.name, summary = formatWorkspaceBytes(entry.bytes),
                                        leading = { Icon(icon, null, tint = fileWorkspaceInk()) },
                                        onClick = { select(listOf(child)) }, enabled = !busy)
                                }
                            }
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppearanceAction(stringResource(R.string.close), { onResult(null) }, enabled = !busy)
                    if (multiple) AppearanceAction(stringResource(R.string.file_picker_use_selected, marked.size), { select(marked.toList()) },
                        enabled = granted && !busy && marked.isNotEmpty())
                    if (busy) AppearanceCopy(stringResource(R.string.file_picker_loading))
                }
            }
        }
    }
}

@Composable
private fun PickerImageTile(entry: WorkspaceEntry, path: String, storage: WorkspaceStorage, enabled: Boolean, open: () -> Unit) {
    val bitmap by produceState<android.graphics.Bitmap?>(null, path, entry.modified, entry.bytes) {
        value = null
        if (!entry.directory) {
            value = try {
                storage.sharedThumbnail(path, 180)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    }
    val ink = fileWorkspaceInk()
    Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable(enabled = enabled, onClick = open)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp))
            .background(ink.copy(alpha = 0.07f)), contentAlignment = Alignment.Center) {
            val image = remember(bitmap) { bitmap?.asImageBitmap() }
            if (image == null) {
                Icon(if (entry.directory) Icons.Rounded.Folder else Icons.Rounded.Image, null,
                    Modifier.size(30.dp), tint = ink.copy(alpha = 0.7f))
            } else {
                Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Text(entry.name, Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun filePickerBlurEnabled(): Boolean {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    val blur = LocalEnableBlur.current
    val radius = with(LocalDensity.current) { 20.dp.roundToPx() }.coerceAtMost(100)
    var frosted by remember(window) { mutableStateOf(false) }
    DisposableEffect(window, blur, radius) {
        val manager = window?.windowManager
        val listener = Consumer<Boolean> { supported ->
            frosted = blur && supported
            if (frosted) window?.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            else window?.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window?.let { w -> w.attributes = w.attributes.apply { blurBehindRadius = if (frosted) radius else 0 } }
        }
        if (manager != null && blur) {
            listener.accept(manager.isCrossWindowBlurEnabled)
            manager.addCrossWindowBlurEnabledListener(listener)
        } else listener.accept(false)
        onDispose {
            if (manager != null && blur) manager.removeCrossWindowBlurEnabledListener(listener)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        }
    }
    return frosted
}
