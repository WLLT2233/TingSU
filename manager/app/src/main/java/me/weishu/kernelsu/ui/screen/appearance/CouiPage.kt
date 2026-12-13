package me.weishu.kernelsu.ui.screen.appearance

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar

@Composable
internal fun CouiPage(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        containerColor = appPageColor(),
        floatingActionButton = floatingActionButton,
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
        ),
        topBar = {
            SmallTopAppBar(
                title = title,
                color = wallpaperBarColor(appBackgroundColor()),
                navigationIcon = {
                    if (onBack != null) {
                        AppearanceIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(android.R.string.cancel), onBack)
                    }
                },
                actions = { actions() },
            )
        },
        content = content,
    )
}
