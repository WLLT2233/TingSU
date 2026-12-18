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
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import me.weishu.kernelsu.ui.component.rebootlistpopup.RebootListPopupCoui
import me.weishu.kernelsu.ui.screen.appearance.CouiPage

@Composable
internal fun HomePagerCoui(bottomInnerPadding: Dp, pageTitle: String, modeButton: @Composable () -> Unit, dashboard: @Composable (Dp) -> Unit) {
    CouiPage(
        title = if (isLandscapeWindow()) pageTitle else "",
        actions = { modeButton(); RebootListPopupCoui() },
    ) { innerPadding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding)) {
            val viewportHeight = maxHeight
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                dashboard(viewportHeight)
                Spacer(Modifier.height(bottomInnerPadding + 12.dp))
            }
        }
    }
}
