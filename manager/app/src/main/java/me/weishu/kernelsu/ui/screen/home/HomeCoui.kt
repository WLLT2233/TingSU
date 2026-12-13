package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.screen.appearance.appearanceLabel
import me.weishu.kernelsu.ui.util.isLandscapeWindow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import me.weishu.kernelsu.ui.component.rebootlistpopup.RebootListPopupCoui
import me.weishu.kernelsu.ui.screen.appearance.CouiPage

@Composable
internal fun HomePagerCoui(state: HomeUiState, actions: HomeActions, bottomInnerPadding: Dp) {
    CouiPage(
        title = if (isLandscapeWindow()) appearanceLabel(R.string.app_name) else "",
        actions = { RebootListPopupCoui() },
    ) { innerPadding ->
        Column(
            Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding)
                .verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        ) {
            HomeDashboard(state, actions, Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(bottomInnerPadding + 12.dp))
        }
    }
}
