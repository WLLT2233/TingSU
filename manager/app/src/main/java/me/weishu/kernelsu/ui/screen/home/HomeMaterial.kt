package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.ui.util.isLandscapeWindow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import me.weishu.kernelsu.ui.component.material.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.material.expressiveTopAppBarColors
import me.weishu.kernelsu.ui.component.rebootlistpopup.RebootListPopup

@Composable
fun HomePagerMaterial(bottomInnerPadding: Dp, pageTitle: String, modeButton: @Composable () -> Unit, dashboard: @Composable (Dp) -> Unit) {
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val landscape = isLandscapeWindow()
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    ExpressiveScaffold(
        topBar = {
            if (landscape) {
                TopAppBar(title = { Text(pageTitle) }, actions = { modeButton(); RebootListPopup() },
                    colors = expressiveTopAppBarColors(), windowInsets = insets)
            } else {
                // SukiSU Nova's MD3 Expressive collapsing homepage, with TingSU's mode action.
                LargeFlexibleTopAppBar(title = { Text(pageTitle) }, actions = { modeButton(); RebootListPopup() },
                    scrollBehavior = scroll, colors = expressiveTopAppBarColors(), windowInsets = insets)
            }
        },
        contentWindowInsets = insets,
    ) { innerPadding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding)) {
            val viewportHeight = maxHeight
            Column(Modifier.fillMaxSize()
                .then(if (landscape) Modifier else Modifier.nestedScroll(scroll.nestedScrollConnection))
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                dashboard(viewportHeight)
                Spacer(Modifier.height(bottomInnerPadding + 12.dp))
            }
        }
    }
}
