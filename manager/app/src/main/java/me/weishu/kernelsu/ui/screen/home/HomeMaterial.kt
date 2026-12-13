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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import me.weishu.kernelsu.ui.component.material.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.material.expressiveTopAppBarColors
import me.weishu.kernelsu.ui.component.rebootlistpopup.RebootListPopup

@Composable
fun HomePagerMaterial(state: HomeUiState, actions: HomeActions, bottomInnerPadding: Dp) {
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val landscape = isLandscapeWindow()
    ExpressiveScaffold(
        topBar = {
            TopAppBar(
                title = { if (landscape) Text(appearanceLabel(R.string.app_name)) },
                actions = { RebootListPopup() },
                colors = expressiveTopAppBarColors(),
                windowInsets = insets,
            )
        },
        contentWindowInsets = insets,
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
