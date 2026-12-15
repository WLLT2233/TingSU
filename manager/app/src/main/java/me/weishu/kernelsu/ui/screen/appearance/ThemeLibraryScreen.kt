package me.weishu.kernelsu.ui.screen.appearance

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.suqi8.coui.kmp.basic.TextField as CouiTextField
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalUiMode
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.component.ImportFileType
import me.weishu.kernelsu.ui.component.rememberFloatingSingleFilePicker
import me.weishu.kernelsu.ui.screen.home.HomeUiState
import me.weishu.kernelsu.ui.theme.KernelSUTheme
import me.weishu.kernelsu.ui.theme.LocalColorMode
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.theme.LocalEnableFloatingBottomBar
import java.io.File
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField

private const val THEME_MIME = "application/octet-stream"

@Composable
internal fun ThemeLibraryScreen(homeState: HomeUiState) {
    val context = LocalContext.current
    val library = remember(context) { ThemeLibrary(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var presets by remember { mutableStateOf(emptyList<ThemePreset>()) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var exportingId by rememberSaveable { mutableStateOf<String?>(null) }
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val selected = presets.find { it.id == selectedId }

    fun notify(@StringRes message: Int) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    fun <T> run(success: (T) -> Unit, task: () -> T) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                success(withContext(Dispatchers.IO) { task() })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                notify(R.string.theme_operation_failed)
            } finally {
                busy = false
            }
        }
    }

    suspend fun load() { presets = withContext(Dispatchers.IO) { library.list() } }
    LaunchedEffect(library) { load() }

    fun saved(preset: ThemePreset) {
        presets = listOf(preset) + presets
        selectedId = preset.id
        notify(R.string.theme_saved)
    }

    val import = rememberFloatingSingleFilePicker(R.string.theme_import, ImportFileType.Theme) { uri ->
        run(::saved) { checkNotNull(context.contentResolver.openInputStream(uri)).use(library::import) }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(THEME_MIME)) { uri ->
        val preset = presets.find { it.id == exportingId }
        exportingId = null
        if (uri != null && preset != null) run({ notify(R.string.theme_exported) }) {
            checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { library.export(preset, it) }
        }
    }
    fun share(preset: ThemePreset) {
        run({ file: File ->
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = THEME_MIME
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(preset.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, context.getString(R.string.theme_share)))
        }) {
            val directory = File(context.cacheDir, "theme-share").apply { mkdirs() }
            directory.listFiles().orEmpty().filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }
                .forEach { it.delete() }
            val file = File(directory, preset.exportName())
            file.outputStream().use { library.export(preset, it) }
            file
        }
    }

    val portrait = currentWallpaperOrientation() == WallpaperOrientation.Portrait
    val preview: (@Composable () -> Unit)? = selected?.let { preset ->
        {
            ThemePresetPreview(preset, homeState, portrait, busy,
                onApply = { dialog = "apply" },
                onExport = { exportingId = preset.id; export.launch(preset.exportName()) },
                onShare = { share(preset) },
                onRemove = { dialog = "remove" },
            )
        }
    }
    AppearancePage(R.string.theme_library, widePreview = preview, overlay = {
        if (dialog == "save") {
            val field = rememberTextFieldState()
            AppearanceDialog(
                title = stringResource(R.string.theme_save),
                onDismiss = { dialog = null },
                confirmLabel = stringResource(android.R.string.ok),
                cancelLabel = stringResource(android.R.string.cancel),
                onConfirm = {
                    val name = field.text.toString().trim()
                    if (name.length !in 1..64) notify(R.string.theme_name_invalid) else {
                        dialog = null
                        run(::saved) { library.save(name) }
                    }
                },
                content = {
                    when (LocalUiStyle.current) {
                        UiStyle.Coui -> CouiTextField(state = field, lineLimits = TextFieldLineLimits.SingleLine)
                        UiStyle.Miuix -> MiuixTextField(state = field, lineLimits = TextFieldLineLimits.SingleLine)
                        UiStyle.Material -> OutlinedTextField(state = field, lineLimits = TextFieldLineLimits.SingleLine)
                    }
                },
            )
        }
        if (selected != null && dialog in listOf("apply", "remove")) {
            val apply = dialog == "apply"
            AppearanceDialog(
                title = stringResource(if (apply) R.string.theme_apply else R.string.theme_remove),
                onDismiss = { dialog = null },
                confirmLabel = stringResource(android.R.string.ok),
                cancelLabel = stringResource(android.R.string.cancel),
                content = { AppearanceCopy(stringResource(if (apply) R.string.theme_apply_confirm else R.string.theme_remove_confirm, selected.name)) },
                onConfirm = {
                    dialog = null
                    if (apply) run({
                        notify(R.string.theme_applied)
                    }) { library.apply(selected) }
                    else run({
                        presets = presets.filterNot { it.id == selected.id }
                        selectedId = null
                    }) { library.remove(selected) }
                },
            )
        }
    }) {
        item("actions") {
            AppearancePanel(Modifier.fillMaxWidth()) {
                AppearanceCopy(stringResource(R.string.theme_library_summary), Modifier.padding(14.dp))
                FlowRow(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppearanceAction(stringResource(R.string.theme_save), { dialog = "save" }, !busy)
                    AppearanceAction(stringResource(R.string.theme_import), import, !busy)
                }
            }
        }
        if (presets.isEmpty()) item("empty") {
            AppearanceCopy(stringResource(R.string.theme_empty), Modifier.padding(10.dp))
        }
        items(presets, key = { it.id }) { preset ->
            AppearancePanel(Modifier.fillMaxWidth()) {
                AppearanceChoice(preset.name, if (preset.id == selectedId) stringResource(R.string.theme_preview)
                    else preset.style.label, enabled = !busy, onClick = { selectedId = preset.id })
            }
        }
    }
}

@Composable
private fun ThemePresetPreview(
    preset: ThemePreset,
    state: HomeUiState,
    portrait: Boolean,
    busy: Boolean,
    onApply: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    val appearance = remember(preset, context) { AppearancePreferences.preview(context, preset.values) }
    val size = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    var previewPortrait by rememberSaveable(preset.id, portrait) { mutableStateOf(portrait) }
    AppearancePanel(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppearanceCopy(preset.name, title = true)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AppearanceAction(stringResource(R.string.wallpaper_portrait), { previewPortrait = true }, !previewPortrait)
                AppearanceAction(stringResource(R.string.wallpaper_landscape), { previewPortrait = false }, previewPortrait)
            }
            key(preset.id, previewPortrait) {
                val theme = preset.appSettings
                val prefs = ThemeValues(preset.values)
                CompositionLocalProvider(
                    LocalThemeImageDirectory provides preset.directory,
                    LocalThemeAppearance provides appearance,
                    LocalWallpaperOrientation provides if (previewPortrait) WallpaperOrientation.Portrait else WallpaperOrientation.Landscape,
                    LocalUiStyle provides preset.style,
                    LocalUiMode provides preset.style.compatibilityMode,
                    LocalColorMode provides theme.colorMode.value,
                    LocalEnableBlur provides prefs.getBoolean("enable_blur", true),
                    LocalEnableFloatingBottomBar provides false,
                ) {
                    KernelSUTheme(theme, preset.style.compatibilityMode) {
                        HomeAppearanceDetails(state,
                            Modifier.height((size * if (previewPortrait) .42f else .32f).coerceIn(124.dp, 320.dp)))
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AppearanceAction(stringResource(R.string.theme_apply), onApply, !busy)
                AppearanceAction(stringResource(R.string.theme_export), onExport, !busy)
                AppearanceAction(stringResource(R.string.theme_share), onShare, !busy)
                AppearanceAction(stringResource(R.string.theme_remove), onRemove, !busy)
            }
        }
    }
}

private fun ThemePreset.exportName(): String =
    name.replace(Regex("[^\\p{L}\\p{N}_. -]"), "_").trim('.', ' ').ifBlank { id } + ".tingsutheme"
