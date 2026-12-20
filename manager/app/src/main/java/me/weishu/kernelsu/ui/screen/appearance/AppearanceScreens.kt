package me.weishu.kernelsu.ui.screen.appearance

import android.os.Build
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.ImportFileType
import me.weishu.kernelsu.ui.component.rememberFloatingSingleFilePicker
import io.github.suqi8.coui.kmp.basic.Icon as CouiIcon
import io.github.suqi8.coui.kmp.basic.IconButton as CouiIconButton
import me.weishu.kernelsu.ui.component.material.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.material.expressiveTopAppBarColors
import io.github.suqi8.coui.kmp.basic.TextField as CouiTextField
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.screen.home.HomeUiState
import me.weishu.kernelsu.ui.util.isLandscapeWindow
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal enum class AppearanceSection(@param:StringRes val label: Int) {
    Colors(R.string.appearance_colors), Labels(R.string.appearance_actions), Home(R.string.appearance_home),
    Navigation(R.string.settings_theme_group_navigation), Interface(R.string.settings_theme_group_interface),
    Details(R.string.module),
}

@Composable
internal fun AppearanceTabs(selected: AppearanceSection, onSelect: (AppearanceSection) -> Unit) {
    val style = LocalUiStyle.current
    val navigator = LocalNavigator.current
    AppearancePanel(Modifier.fillMaxWidth()) {
        AppearanceChoice(stringResource(R.string.theme_library), stringResource(R.string.theme_library_summary),
            onClick = { navigator.push(Route.ThemeLibrary) })
    }
    if (style == UiStyle.Coui) {
        AppearancePanel(Modifier.fillMaxWidth()) {
            CouiChoicePreference(stringResource(R.string.appearance_section), summary = null,
                items = AppearanceSection.entries.map { stringResource(it.label) }, selectedIndex = selected.ordinal,
                onSelect = { onSelect(AppearanceSection.entries[it]) })
        }
    } else if (style == UiStyle.Miuix) {
        MiuixAppearanceTabs(selected, onSelect)
    } else {
        Column(Modifier.fillMaxWidth()) {
            AppearanceSection.entries.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { section ->
                        FilterChip(selected == section, { onSelect(section) }, {
                            Text(stringResource(section.label), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        },
                            modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MiuixAppearanceTabs(selected: AppearanceSection, onSelect: (AppearanceSection) -> Unit) {
    val tabs = AppearanceSection.entries.map { stringResource(it.label) }
    val measurer = rememberTextMeasurer()
    val style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Bold)
    // MiuiX uses equal-width tabs and bolds the selected label.
    val sizes = remember(tabs, style, measurer) {
        tabs.map { measurer.measure(it, style = style, maxLines = 1).size }
    }
    val density = LocalDensity.current
    val labelWidth = with(density) { sizes.maxOf { it.width }.toDp() }
    val labelHeight = with(density) { sizes.maxOf { it.height }.toDp() }
    TabRowWithContour(
        modifier = Modifier.padding(top = 12.dp),
        tabs = tabs,
        selectedTabIndex = selected.ordinal,
        onTabSelected = { onSelect(AppearanceSection.entries[it]) },
        minWidth = labelWidth + 12.dp,
        maxWidth = Dp.Infinity,
        height = maxOf(TabRowDefaults.TabRowWithContourHeight, labelHeight + 20.dp),
    )
}

@Composable
internal fun AppearanceControls(section: AppearanceSection, homeState: HomeUiState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = AppearancePreferences.get(context)
    val navigator = LocalNavigator.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (section) {
            AppearanceSection.Labels -> {
                AppearancePanel {
                    AppearanceChoice(appearanceLabel(R.string.appearance_icons), onClick = { navigator.push(Route.AppearanceIcons) })
                    AppearanceChoice(appearanceLabel(R.string.appearance_text), onClick = { navigator.push(Route.AppearanceText) })
                }
                AppearanceFontControls(prefs.font)
            }
            AppearanceSection.Home -> {
                HomeLayoutControls(prefs, homeState)
                StatusBackgroundControls(prefs)
                HomeTitleControls(prefs)
                HomeBackgroundControls(prefs)
                HomeDisplayControls(prefs)
                StickerEditor(prefs, homeState) { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
            }
            else -> Unit
        }
    }
}

private val textGroups = listOf(
    R.string.appearance_home_group to listOf(R.string.app_name, R.string.home_working,
        R.string.home_not_installed, R.string.home_click_to_install, R.string.home_unsupported,
        R.string.home_lkm_custom, R.string.safe_mode, R.string.home_kernel, R.string.home_manager_version,
        R.string.home_device_model, R.string.home_fingerprint, R.string.home_selinux_status,
        R.string.home_seccomp_status, R.string.home_preview_module_count),
    R.string.appearance_navigation_group to listOf(R.string.home, R.string.superuser, R.string.module,
        R.string.settings, R.string.settings_theme, R.string.appearance_text, R.string.appearance_icons,
        R.string.about, R.string.install, R.string.settings_profile_template, R.string.module_repos),
    R.string.appearance_settings_group to listOf(R.string.settings_ui_mode, R.string.settings_check_update,
        R.string.settings_module_check_update, R.string.settings_enable_predictive_back,
        R.string.settings_enable_swipe_dismiss, R.string.settings_page_scale,
        R.string.settings_navigation_badge, R.string.appearance_hide_notices)
)

@Composable
internal fun AppearanceTextScreen() {
    val context = LocalContext.current
    val prefs = AppearancePreferences.get(context)
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var reset by rememberSaveable { mutableStateOf(false) }
    AppearancePage(R.string.appearance_text,
        actions = { AppearanceIconButton(Icons.Rounded.Restore, stringResource(R.string.appearance_reset_text)) { reset = true } },
        overlay = {
            if (reset) AppearanceDialog(
                title = stringResource(R.string.appearance_reset_text),
                onDismiss = { reset = false },
                confirmLabel = stringResource(android.R.string.ok),
                onConfirm = { prefs.resetLabels(); reset = false },
                cancelLabel = stringResource(android.R.string.cancel),
            )
            editing?.let { id ->
                val key = context.resources.getResourceEntryName(id)
                androidx.compose.runtime.key(id) {
                    val field = rememberTextFieldState(prefs.getLabel(key).orEmpty())
                    AppearanceDialog(
                        title = stringResource(id),
                        onDismiss = { editing = null },
                        confirmLabel = stringResource(android.R.string.ok),
                        onConfirm = { prefs.setLabel(key, field.text.toString()); editing = null },
                        cancelLabel = stringResource(android.R.string.cancel),
                        content = {
                            when (LocalUiStyle.current) {
                                UiStyle.Coui -> CouiTextField(state = field, lineLimits = TextFieldLineLimits.SingleLine)
                                UiStyle.Miuix -> MiuixTextField(state = field, lineLimits = TextFieldLineLimits.SingleLine)
                                UiStyle.Material -> OutlinedTextField(state = field, lineLimits = TextFieldLineLimits.SingleLine,
                                    placeholder = { Text(stringResource(id)) })
                            }
                        },
                    )
                }
            }
        }
    ) {
        textGroups.forEach { (section, labels) ->
            item {
                AppearanceCopy(stringResource(section), Modifier.padding(4.dp), title = true)
                AppearancePanel {
                    labels.forEach { id ->
                        AppearanceChoice(appearanceLabel(id), stringResource(R.string.appearance_default_text, stringResource(id)),
                            onClick = { editing = id })
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppearanceIconScreen() {
    val context = LocalContext.current
    val prefs = AppearancePreferences.get(context)
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    fun notify(id: Int) { Toast.makeText(context, id, Toast.LENGTH_SHORT).show() }
    val importZip = rememberFloatingSingleFilePicker(R.string.appearance_import_icons, ImportFileType.Zip) { uri ->
        if (!importing) scope.launch {
            importing = true
            try {
                val remaining = AppearancePreferences.MAX_CUSTOM_ICONS - prefs.customIcons.size
                val names = withContext(Dispatchers.IO) { runCatching { importIcons(context, uri, remaining) }.getOrNull() }
                if (names.isNullOrEmpty()) notify(R.string.appearance_import_failed)
                else prefs.updateCustomIcons(prefs.customIcons + names)
            } finally {
                importing = false
            }
        }
    }
    fun applyIcon(icon: Int, themed: Boolean) {
        if (runCatching { setLauncherIcon(context, icon, themed) }.isSuccess) prefs.setIcon(icon, themed)
        else notify(R.string.appearance_launcher_unsupported)
    }
    AppearancePage(R.string.appearance_icons) {
        item { AppearancePanel {
            AppearanceToggle(appearanceLabel(R.string.appearance_themed_icons), prefs.themedIcon, {
                applyIcon(prefs.launcherIcon, it)
            }, stringResource(R.string.appearance_themed_icons_summary), enabled = Build.VERSION.SDK_INT >= 33)
        } }
        item { AppearancePanel {
            AppearanceCopy(stringResource(R.string.appearance_builtin_icons), Modifier.padding(14.dp), title = true)
            listOf(R.string.appearance_default_icon, R.string.appearance_classic_icon).forEachIndexed { index, label ->
                AppearanceChoice(
                    title = stringResource(label),
                    summary = if (prefs.launcherIcon == index) stringResource(R.string.appearance_selected_icon) else null,
                    leading = {
                        val drawable = if (index == 0) R.drawable.ic_launcher_foreground else R.drawable.ic_launcher_classic_foreground
                        Image(painterResource(drawable), null, Modifier.size(36.dp))
                    },
                    onClick = { applyIcon(index, prefs.themedIcon) },
                )
            }
        } }
        item { AppearancePanel {
            val enabled = !importing && prefs.customIcons.size < AppearancePreferences.MAX_CUSTOM_ICONS
            AppearanceChoice(stringResource(R.string.appearance_import_icons), stringResource(R.string.appearance_import_icons_summary),
                enabled = enabled, onClick = importZip)
        } }
        item { AppearancePanel {
            if (prefs.customIcons.isEmpty()) AppearanceChoice(stringResource(R.string.appearance_no_icons))
            prefs.customIcons.forEachIndexed { index, name ->
                AppearanceChoice(stringResource(R.string.appearance_icon_number, index + 1),
                    summary = stringResource(R.string.appearance_shortcut),
                    leading = { AppearanceImage(name, Modifier.size(46.dp)) },
                    onClick = {
                        if (!runCatching { pinCustomIcon(context, name) }.getOrDefault(false)) {
                            notify(R.string.appearance_launcher_unsupported)
                        }
                    })
            }
            AppearanceCopy(stringResource(R.string.appearance_shortcut_summary), Modifier.padding(14.dp))
        } }
    }
}

@Composable
internal fun AppearancePage(
    @StringRes title: Int,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    overlay: @Composable () -> Unit = {},
    onBack: (() -> Unit)? = null,
    widePreview: (@Composable () -> Unit)? = null,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    val navigator = LocalNavigator.current
    val goBack: () -> Unit = onBack ?: { navigator.pop() }
    val backButton = @Composable {
        AppearanceIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.appearance_back), goBack)
    }
    val page = @Composable { padding: androidx.compose.foundation.layout.PaddingValues ->
        AppearanceAdaptiveLayout(Modifier.fillMaxSize().padding(padding), widePreview) { inline ->
            LazyColumn(
                Modifier.fillMaxSize().couiPageScroll().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (inline && widePreview != null) item("inline-preview") { widePreview() }
                content()
            }
        }
    }
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiPage(
            title = appearanceLabel(title), includeBottomInsets = true, onBack = goBack,
            actions = actions, overlays = overlay,
            content = page,
        )
        UiStyle.Miuix -> MiuixScaffold(
            containerColor = appPageColor(),
            popupHost = {},
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = { GlassTopAppBar(title = appearanceLabel(title), navigationIcon = backButton, actions = actions, expandable = false) },
            content = page,
        )
        UiStyle.Material -> ExpressiveScaffold(
            topBar = { TopAppBar(title = { Text(appearanceLabel(title)) }, navigationIcon = backButton,
                actions = actions, colors = expressiveTopAppBarColors()) },
            contentWindowInsets = WindowInsets.safeDrawing,
            content = page,
        )
    }
    if (LocalUiStyle.current != UiStyle.Coui) overlay()
}

@Composable
internal fun AppearanceAdaptiveLayout(
    modifier: Modifier,
    preview: (@Composable () -> Unit)?,
    verticalPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable (inlinePreview: Boolean) -> Unit,
) {
    val landscape = isLandscapeWindow()
    BoxWithConstraints(modifier) {
        val availableHeight = maxHeight - verticalPadding.calculateTopPadding() - verticalPadding.calculateBottomPadding()
        val split = preview != null && availableHeight >= 200.dp && maxWidth >= (if (landscape) 620.dp else 780.dp)
        if (split) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(0.55f).fillMaxSize()) { content(false) }
                Column(Modifier.weight(0.45f).fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(verticalPadding)
                    .padding(start = 4.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)) { preview() }
            }
        } else {
            content(true)
        }
    }
}

@Composable
internal fun AppearanceIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiIconButton(onClick = onClick) { CouiIcon(icon, description) }
        UiStyle.Miuix -> GlassIconButton(onClick = onClick) { MiuixIcon(icon, description) }
        UiStyle.Material -> IconButton(onClick = onClick) { Icon(icon, description) }
    }
}
