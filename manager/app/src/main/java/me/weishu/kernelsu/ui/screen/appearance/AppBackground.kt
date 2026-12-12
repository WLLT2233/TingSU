package me.weishu.kernelsu.ui.screen.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import io.github.suqi8.coui.kmp.theme.COUITheme
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val LocalHasWallpaper = staticCompositionLocalOf { false }

@Composable
internal fun appPageColor(default: Color = appBackgroundColor()): Color =
    if (LocalHasWallpaper.current) Color.Transparent else default

@Composable
internal fun appBackgroundColor(): Color = when (LocalUiStyle.current) {
    UiStyle.Coui -> COUITheme.colorScheme.backgroundWithCard
    UiStyle.Miuix -> MiuixTheme.colorScheme.surface
    UiStyle.Material -> MaterialTheme.colorScheme.surfaceContainer
}

@Composable
internal fun AppBackground(content: @Composable () -> Unit) {
    val prefs = AppearancePreferences.get(LocalContext.current)
    Box(Modifier.fillMaxSize().background(appBackgroundColor())) {
        HomeBackgroundLayer(prefs)
        CompositionLocalProvider(LocalHasWallpaper provides (prefs.homeBackground != null), content = content)
    }
}
