package me.weishu.kernelsu.ui.screen.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.Scaffold as CouiScaffold
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.component.bottombar.BottomBarDestination
import me.weishu.kernelsu.ui.screen.appearance.AppearanceCopy
import me.weishu.kernelsu.ui.screen.appearance.AppearancePanel
import me.weishu.kernelsu.ui.screen.appearance.appPageColor
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel
import me.weishu.kernelsu.ui.screen.home.PreviewModule
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.glass.GlassTopAppBar

/** Only renders data from the existing status refresh; no management callbacks. */
@Composable
internal fun ManagementPreview(
    destination: BottomBarDestination,
    modules: List<PreviewModule>?,
    bottomInset: Dp,
) {
    val title = appearanceLabel(destination.label)
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val content: @Composable (PaddingValues) -> Unit = { insetsPadding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(insetsPadding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { PreviewCard(stringResource(R.string.management_preview), stringResource(R.string.home_root_preview)) }
            if (destination == BottomBarDestination.SuperUser) {
                item { PreviewCard(title, stringResource(R.string.preview_superuser_unavailable)) }
            } else if (modules.isNullOrEmpty()) {
                item { PreviewCard(title, stringResource(if (modules == null) R.string.preview_modules_unavailable else R.string.module_empty)) }
            } else {
                items(modules) { module ->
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
            topBar = { SmallTopAppBar(title = title) }, content = content)
        UiStyle.Material -> Scaffold(containerColor = appPageColor(), contentWindowInsets = insets,
            topBar = { TopAppBar(title = { Text(title) }) }, content = content)
        UiStyle.Miuix -> MiuixScaffold(containerColor = appPageColor(), contentWindowInsets = insets, popupHost = {},
            topBar = { GlassTopAppBar(title = title, expandable = false) }, content = content)
    }
}

@Composable
private fun PreviewCard(title: String, summary: String) {
    AppearancePanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AppearanceCopy(title, title = true)
            AppearanceCopy(summary)
        }
    }
}
