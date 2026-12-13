package me.weishu.kernelsu.ui.screen.preview

import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.Scaffold as CouiScaffold
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.TextField as CouiTextField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.component.AppIconImage
import me.weishu.kernelsu.ui.component.bottombar.BottomBarDestination
import me.weishu.kernelsu.ui.screen.appearance.AppearanceChoice
import me.weishu.kernelsu.ui.screen.appearance.AppearanceIconButton
import me.weishu.kernelsu.ui.screen.appearance.AppearancePanel
import me.weishu.kernelsu.ui.screen.appearance.appPageColor
import me.weishu.kernelsu.ui.screen.appearance.appBackgroundColor
import me.weishu.kernelsu.ui.screen.appearance.wallpaperBarColor
import me.weishu.kernelsu.ui.screen.appearance.LocalWallpaperBackdrop
import me.weishu.kernelsu.ui.screen.appearance.wallpaperGlassTopAlpha
import me.weishu.kernelsu.ui.component.material.expressiveTopAppBarColors
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel
import me.weishu.kernelsu.ui.screen.home.PreviewModule
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.glass.GlassTopAppBar

/** Root and module state are never inferred from the Android package list. */
@Composable
internal fun ManagementPreview(
    destination: BottomBarDestination,
    modules: List<PreviewModule>?,
    bottomInset: Dp,
    isCurrentPage: Boolean,
    onRefreshModules: () -> Unit,
) {
    val isSuperUser = destination == BottomBarDestination.SuperUser
    val title = appearanceLabel(destination.label)
    val query = rememberTextFieldState()
    val search = query.text.toString().trim()
    val context = LocalContext.current
    var appRefresh by remember { mutableIntStateOf(0) }
    val appResult by produceState<Result<List<PreviewApp>>?>(null, isCurrentPage, appRefresh, context) {
        if (!isSuperUser || !isCurrentPage) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val pm = context.packageManager
                val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                pm.queryIntentActivities(launcher, 0)
                    .mapNotNull { it.activityInfo?.applicationInfo }
                    .distinctBy { it.packageName }
                    .map { PreviewApp(pm.getApplicationLabel(it).toString(), it) }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
            }
        }
    }
    val visibleApps = remember(search, appResult) {
        appResult?.getOrNull()?.filter { it.label.contains(search, true) || it.info.packageName.contains(search, true) }
    }
    val visibleModules = remember(search, modules) {
        modules?.filter { module ->
            module.name.contains(search, true) || module.id.contains(search, true) || module.author.contains(search, true)
        }?.distinctBy { it.id }?.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }
    val refresh: @Composable () -> Unit = {
        AppearanceIconButton(Icons.Rounded.Refresh, stringResource(R.string.preview_refresh)) {
            if (isSuperUser) appRefresh++ else onRefreshModules()
        }
    }
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val content: @Composable (PaddingValues) -> Unit = { insetsPadding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(insetsPadding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                PreviewCard(stringResource(R.string.management_preview), stringResource(
                    if (isSuperUser) R.string.preview_superuser_unavailable else R.string.module_backend_unavailable,
                ))
            }
            item {
                val modifier = Modifier.fillMaxWidth()
                val label = stringResource(if (isSuperUser) R.string.preview_search_apps else R.string.preview_search_modules)
                when (LocalUiStyle.current) {
                    UiStyle.Coui -> CouiTextField(state = query, modifier = modifier,
                        label = label, lineLimits = TextFieldLineLimits.SingleLine)
                    UiStyle.Miuix -> MiuixTextField(state = query, modifier = modifier,
                        label = label, lineLimits = TextFieldLineLimits.SingleLine)
                    UiStyle.Material -> OutlinedTextField(state = query, modifier = modifier,
                        placeholder = { Text(label) }, lineLimits = TextFieldLineLimits.SingleLine)
                }
            }
            if (isSuperUser) {
                when {
                    appResult == null -> item { PreviewCard(title, stringResource(R.string.refresh_refresh)) }
                    appResult?.isFailure == true -> item { PreviewCard(title, stringResource(R.string.preview_apps_unavailable)) }
                    appResult?.getOrNull().isNullOrEmpty() -> item { PreviewCard(title, stringResource(R.string.preview_apps_empty)) }
                    visibleApps.isNullOrEmpty() -> item { PreviewCard(title, stringResource(R.string.preview_no_matches)) }
                    else -> items(visibleApps, key = { it.info.packageName }) { app ->
                        PreviewCard(app.label, app.info.packageName, leading = {
                            AppIconImage(Modifier.size(40.dp), app.info, app.label)
                        })
                    }
                }
            } else {
                val message = when {
                    modules == null -> R.string.preview_modules_unavailable
                    modules.isEmpty() -> R.string.module_empty
                    visibleModules.isNullOrEmpty() -> R.string.preview_no_matches
                    else -> null
                }
                if (message != null) item { PreviewCard(title, stringResource(message)) }
                else items(visibleModules.orEmpty(), key = { it.id }) { module ->
                    val status = stringResource(when (module.enabled) {
                        true -> R.string.preview_module_enabled
                        false -> R.string.preview_module_disabled
                        null -> R.string.preview_module_status_unavailable
                    })
                    PreviewCard(module.name, listOf(
                        listOf(module.id, module.version, module.author, status).filter { it.isNotBlank() }.joinToString(" · "),
                        module.description,
                    ).filter { it.isNotBlank() }.joinToString("\n"))
                }
            }
        }
    }
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiScaffold(containerColor = appPageColor(), contentWindowInsets = insets,
            topBar = { SmallTopAppBar(title = title, color = wallpaperBarColor(appBackgroundColor()), actions = { refresh() }) }, content = content)
        UiStyle.Material -> Scaffold(containerColor = appPageColor(), contentWindowInsets = insets,
            topBar = { TopAppBar(title = { Text(title) }, colors = expressiveTopAppBarColors(), actions = { refresh() }) }, content = content)
        UiStyle.Miuix -> MiuixScaffold(containerColor = appPageColor(), contentWindowInsets = insets, popupHost = {},
            topBar = { GlassTopAppBar(title = title, expandable = false, backdrop = LocalWallpaperBackdrop.current,
                backgroundAlpha = wallpaperGlassTopAlpha(), actions = { refresh() }) }, content = content)
    }
}

private data class PreviewApp(val label: String, val info: ApplicationInfo)

@Composable
private fun PreviewCard(title: String, summary: String, leading: (@Composable () -> Unit)? = null) {
    AppearancePanel(Modifier.fillMaxWidth()) {
        AppearanceChoice(title, summary, leading = leading)
    }
}
