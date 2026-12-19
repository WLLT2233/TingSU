package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.ui.util.isLandscapeWindow
import me.weishu.kernelsu.ui.util.shouldShowSplitPane
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import me.weishu.kernelsu.ui.component.bottombar.LocalRailCenterObstructionStart
import me.weishu.kernelsu.ui.component.bottombar.LocalRailTitleAlpha
import me.weishu.kernelsu.ui.component.bottombar.miuixPageHorizontalInsets
import me.weishu.kernelsu.ui.component.bottombar.miuixPageTopBarInsets
import me.weishu.kernelsu.ui.component.rebootlistpopup.RebootListPopupMiuix
import me.weishu.kernelsu.ui.screen.appearance.LocalWallpaperBackdrop
import me.weishu.kernelsu.ui.screen.appearance.appPageColor
import me.weishu.kernelsu.ui.screen.appearance.wallpaperGlassTopAlpha
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.util.overScrollTopAppBar
import me.weishu.kernelsu.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun HomePagerMiuix(bottomInnerPadding: Dp, pageTitle: String, modeButton: @Composable () -> Unit, dashboard: @Composable (Dp) -> Unit) {
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberBlurBackdrop(LocalEnableBlur.current)
    val landscape = isLandscapeWindow()
    Scaffold(
        containerColor = appPageColor(),
        topBar = {
            GlassTopAppBar(
                expandable = !landscape && !shouldShowSplitPane(),
                titleAlpha = LocalRailTitleAlpha.current,
                centerObstructionStart = LocalRailCenterObstructionStart.current(),
                contentModifier = Modifier.miuixPageTopBarInsets(),
                defaultWindowInsetsPadding = false,
                backdrop = LocalWallpaperBackdrop.current ?: backdrop,
                backgroundAlpha = wallpaperGlassTopAlpha(),
                progressiveBlur = true,
                title = pageTitle,
                actions = { modeButton(); RebootListPopupMiuix() },
                scrollBehavior = scrollBehavior,
            )
        },
        popupHost = {},
        contentWindowInsets = miuixPageHorizontalInsets(),
    ) { innerPadding ->
        BoxWithConstraints(Modifier.fillMaxSize().then(if (backdrop == null) Modifier else Modifier.layerBackdrop(backdrop))) {
            val viewportHeight = maxHeight - innerPadding.calculateTopPadding() - innerPadding.calculateBottomPadding()
            LazyColumn(
                modifier = Modifier.fillMaxSize().focusRestorer().scrollEndHaptic().overScrollTopAppBar(scrollBehavior)
                    .nestedScroll(scrollBehavior.nestedScrollConnection).padding(horizontal = 16.dp),
                contentPadding = innerPadding,
                overscrollEffect = null,
            ) {
                item { dashboard(viewportHeight) }
                item { Spacer(Modifier.height(bottomInnerPadding + 12.dp)) }
            }
        }
    }
}
