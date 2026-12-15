package me.weishu.kernelsu.ui.component

import android.app.Activity
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.screen.appearance.AppearanceAction
import me.weishu.kernelsu.ui.screen.appearance.AppearanceChoice
import me.weishu.kernelsu.ui.screen.appearance.AppearanceCopy
import me.weishu.kernelsu.ui.screen.appearance.AppearanceDialog
import me.weishu.kernelsu.ui.screen.appearance.fileWorkspaceInk
import me.weishu.kernelsu.ui.screen.appearance.AppearanceToggle
import me.weishu.kernelsu.ui.screen.appearance.appBackgroundColor
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.util.isLandscapeWindow
import java.util.function.Consumer

internal enum class ImportFileType(
    val systemMimeTypes: List<String>,
    private val extensions: Set<String>,
    private val localMimeTypes: List<String> = systemMimeTypes,
) {
    Wallpaper(listOf("image/png", "image/jpeg", "image/webp"), setOf("png", "jpeg", "jpg", "webp")),
    Image(listOf("image/*"), emptySet()),
    Font(listOf("font/*", "application/x-font-ttf", "application/x-font-opentype", "application/octet-stream"),
        setOf("ttf", "otf"), listOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-opentype")),
    Zip(listOf("application/zip", "application/x-zip", "application/x-zip-compressed", "application/octet-stream"),
        setOf("zip"), listOf("application/zip", "application/x-zip", "application/x-zip-compressed")),
    Theme(listOf("*/*"), setOf("tingsutheme"), emptyList()),
    BootImage(listOf("*/*"), setOf("img"), emptyList()),
    Lkm(listOf("*/*"), setOf("ko"), emptyList()),
    All(listOf("*/*"), emptySet());

    fun accepts(name: String, mime: String): Boolean =
        this == All || extensions.any { name.endsWith(".$it", ignoreCase = true) } ||
            localMimeTypes.any { it == mime || (it.endsWith("/*") && mime.startsWith(it.dropLast(1))) }
}

// Reuse the folder only in this manager process. Never persist a broad storage grant.
private var importFolder by mutableStateOf<Uri?>(null)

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
    val systemPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val files = result.data?.let { data ->
                data.clipData?.let { clips -> List(clips.itemCount) { clips.getItemAt(it).uri } }
                    ?: listOfNotNull(data.data)
            }.orEmpty().filterNotNull().filter { it.scheme == ContentResolver.SCHEME_CONTENT }.distinct()
            if (files.isNotEmpty()) {
                open = false
                onPicked(if (multiple) files else files.take(1))
            }
        }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) importFolder = uri
    }
    if (open) {
        FloatingFilePicker(
            title = stringResource(title),
            type = type,
            multiple = multiple,
            onDismiss = { open = false },
            onSystemPicker = {
                systemPicker.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    this.type = type.systemMimeTypes.singleOrNull() ?: "*/*"
                    if (type.systemMimeTypes.size > 1) putExtra(Intent.EXTRA_MIME_TYPES, type.systemMimeTypes.toTypedArray())
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, multiple)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                })
            },
            onFolderPicker = { folderPicker.launch(null) },
            onPicked = { files ->
                open = false
                onPicked(files)
            },
        )
    }
    return remember { { open = true } }
}

private data class ImportEntry(val id: String, val name: String, val directory: Boolean, val flags: Int) {
    val canRename get() = flags and DocumentsContract.Document.FLAG_SUPPORTS_RENAME != 0
    val canDelete get() = flags and DocumentsContract.Document.FLAG_SUPPORTS_DELETE != 0
}

@Composable
private fun FloatingFilePicker(
    title: String,
    type: ImportFileType,
    multiple: Boolean,
    onDismiss: () -> Unit,
    onSystemPicker: () -> Unit,
    onFolderPicker: () -> Unit,
    onPicked: (List<Uri>) -> Unit,
) {
    val resolver = LocalContext.current.contentResolver
    val tree = importFolder
    val scope = rememberCoroutineScope()
    var folders by rememberSaveable(tree) { mutableStateOf(arrayListOf<String>()) }
    var folderNames by rememberSaveable(tree) { mutableStateOf(arrayListOf<String>()) }
    var marked by rememberSaveable(tree) { mutableStateOf(arrayListOf<Uri>()) }
    var revision by remember(tree) { mutableStateOf(0) }
    var editing by remember(tree) { mutableStateOf<ImportEntry?>(null) }
    var deleting by remember(tree) { mutableStateOf<ImportEntry?>(null) }
    var creating by remember(tree) { mutableStateOf(false) }
    var name by remember(tree) { mutableStateOf("") }
    var busy by remember(tree) { mutableStateOf(false) }
    var failed by remember(tree) { mutableStateOf(false) }
    val folder = folders.lastOrNull()
    val entries by produceState<Result<List<ImportEntry>>?>(null, tree, folder, type, revision) {
        value = null
        if (tree != null) {
            value = withContext(Dispatchers.IO) {
                try {
                    Result.success(loadImportEntries(resolver, tree, folder, type))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }
    }
    val landscape = isLandscapeWindow()
    fun editDocument(operation: (Uri) -> Boolean) {
        val root = tree ?: return
        if (busy) return
        busy = true
        failed = false
        scope.launch {
            try {
                failed = !withContext(Dispatchers.IO) { operation(root) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                busy = false
                revision++
            }
        }
    }
    fun saveName() {
        val newName = name.trim()
        if (newName.isEmpty() || newName == "." || newName == ".." || '/' in newName || '\\' in newName) return
        val entry = editing
        editDocument { root ->
            val uri = DocumentsContract.buildDocumentUriUsingTree(root, entry?.id ?: folder ?: DocumentsContract.getTreeDocumentId(root))
            if (entry != null) DocumentsContract.renameDocument(resolver, uri, newName) != null
            else DocumentsContract.createDocument(resolver, uri, DocumentsContract.Document.MIME_TYPE_DIR, newName) != null
        }
        editing = null
        creating = false
    }
    val dismiss by rememberUpdatedState(onDismiss)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val frosted = filePickerBlurEnabled()
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
            val twoPane = landscape && maxWidth >= 520.dp
            Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { dismiss() } })
            Column(
                Modifier
                    .align(if (landscape) Alignment.Center else Alignment.BottomCenter)
                    .widthIn(max = if (landscape) 940.dp else 600.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(if (landscape) 1f else 0.67f)
                    .clip(RoundedCornerShape(26.dp))
                    .background(appBackgroundColor().copy(alpha = if (frosted) 0.86f else 1f))
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppearanceCopy(title, title = true)
                val controls: @Composable () -> Unit = {
                    AppearanceAction(stringResource(R.string.file_picker_folder), onFolderPicker, enabled = !busy)
                    AppearanceAction(stringResource(R.string.file_picker_system), onSystemPicker)
                    if (folders.isNotEmpty()) AppearanceAction(stringResource(R.string.file_picker_parent), {
                        folders = ArrayList(folders.dropLast(1))
                        folderNames = ArrayList(folderNames.dropLast(1))
                    })
                    if (type == ImportFileType.All && tree != null) AppearanceAction(stringResource(R.string.file_picker_new_folder), {
                        name = ""
                        creating = true
                    }, enabled = !busy)
                }
                if (!twoPane) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { controls() }
                val files = entries?.getOrNull()
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (twoPane) LazyColumn(Modifier.widthIn(max = 180.dp)) {
                    item { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { controls() } }
                }
                LazyColumn(Modifier.weight(1f).fillMaxHeight()) {
                    if (folderNames.isNotEmpty()) item { AppearanceCopy(folderNames.joinToString(" / "), Modifier.padding(8.dp)) }
                    if (failed) item { AppearanceCopy(stringResource(R.string.file_picker_write_failed), Modifier.padding(8.dp)) }
                    val message = when {
                        tree == null -> R.string.file_picker_hint
                        entries == null -> R.string.file_picker_loading
                        files == null -> R.string.file_picker_unreadable
                        files.isEmpty() -> R.string.file_picker_empty
                        else -> null
                    }
                    if (message != null) item { AppearanceCopy(stringResource(message), Modifier.padding(8.dp)) }
                    if (tree != null && files != null) items(files, key = { it.id }) { file ->
                        if (file.directory) {
                            AppearanceChoice(file.name, summary = stringResource(R.string.file_picker_directory), onClick = {
                                folders = ArrayList(folders + file.id)
                                folderNames = ArrayList(folderNames + file.name)
                            })
                        } else {
                            val uri = remember(tree, file.id) { DocumentsContract.buildDocumentUriUsingTree(tree, file.id) }
                            if (multiple) {
                                AppearanceToggle(file.name, uri in marked, { checked ->
                                    marked = ArrayList(if (checked) (marked + uri).distinct() else marked - uri)
                                })
                            } else AppearanceChoice(file.name, onClick = { onPicked(listOf(uri)) })
                        }
                        if (type == ImportFileType.All) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (file.canRename) AppearanceAction(stringResource(R.string.file_picker_rename), {
                                name = file.name
                                editing = file
                            }, enabled = !busy)
                            if (file.canDelete) AppearanceAction(stringResource(R.string.file_picker_delete), { deleting = file }, enabled = !busy)
                        }
                    }
                }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppearanceAction(stringResource(R.string.close), onDismiss)
                    if (multiple) AppearanceAction(stringResource(R.string.confirm), { onPicked(marked.toList()) },
                        enabled = marked.isNotEmpty())
                }
            }
        }
    }
    if (creating || editing != null) AppearanceDialog(
        title = stringResource(if (creating) R.string.file_picker_new_folder else R.string.file_picker_rename),
        onDismiss = { creating = false; editing = null },
        confirmLabel = stringResource(R.string.confirm),
        onConfirm = ::saveName,
        cancelLabel = stringResource(android.R.string.cancel),
    ) {
        val ink = fileWorkspaceInk()
        BasicTextField(name, { name = it.take(200) }, modifier = Modifier.fillMaxWidth().padding(12.dp),
            singleLine = true, textStyle = TextStyle(color = ink), cursorBrush = SolidColor(ink))
    }
    deleting?.let { file ->
        AppearanceDialog(
            title = stringResource(R.string.file_picker_delete),
            onDismiss = { deleting = null },
            confirmLabel = stringResource(R.string.file_picker_delete),
            cancelLabel = stringResource(android.R.string.cancel),
            onConfirm = {
                deleting = null
                editDocument { root ->
                    DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(root, file.id))
                }
            },
        ) { AppearanceCopy(stringResource(R.string.file_picker_delete_prompt, file.name)) }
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

private fun loadImportEntries(resolver: ContentResolver, tree: Uri, folder: String?, type: ImportFileType): List<ImportEntry> {
    val parent = folder ?: DocumentsContract.getTreeDocumentId(tree)
    val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parent)
    val projection = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_FLAGS,
    )
    val cursor = checkNotNull(resolver.query(children, projection, null, null, null))
    return cursor.use {
        buildList {
            while (it.moveToNext()) {
                val id = it.getString(0) ?: continue
                val name = it.getString(1) ?: continue
                val mime = it.getString(2).orEmpty()
                val directory = mime == DocumentsContract.Document.MIME_TYPE_DIR
                val flags = it.getInt(3)
                val virtual = flags and DocumentsContract.Document.FLAG_VIRTUAL_DOCUMENT != 0
                if (directory || (!virtual && type.accepts(name, mime))) add(ImportEntry(id, name, directory, flags))
            }
        }.distinctBy { it.id }.sortedWith(compareByDescending<ImportEntry> { it.directory }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }
}
