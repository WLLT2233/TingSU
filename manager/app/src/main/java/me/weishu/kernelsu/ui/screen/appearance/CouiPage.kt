package me.weishu.kernelsu.ui.screen.appearance

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.COUIScrollBehavior
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.ScrollBehavior
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.TopAppBar
import io.github.suqi8.coui.kmp.blur.MaterialBlendMode
import io.github.suqi8.coui.kmp.blur.MaterialBlurStyle
import io.github.suqi8.coui.kmp.blur.TopAppBarGlow
import io.github.suqi8.coui.kmp.blur.couiMaterialBlur
import io.github.suqi8.coui.kmp.blur.isRuntimeShaderSupported
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.effect.LocalPanelMaterialBlur
import io.github.suqi8.coui.kmp.effect.LocalPopupMaterialBlur
import io.github.suqi8.coui.kmp.effect.MaterialBlurBlendMode
import io.github.suqi8.coui.kmp.effect.MaterialBlurProvider
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.theme.LocalEnableBlur

private val LocalCouiPageScroll = staticCompositionLocalOf<ScrollBehavior?> { null }
internal val LocalCouiPageOverlay = staticCompositionLocalOf { false }

@Composable
internal fun Modifier.couiPageScroll(): Modifier {
    val scroll = LocalCouiPageScroll.current ?: return this
    return scrollEndHaptic().overScrollVertical().nestedScroll(scroll.nestedScrollConnection)
}

// Adapted from the COUI 17 coui-app page-scaffold recipe.
@Composable
internal fun CouiPage(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    compact: Boolean = false,
    includeBottomInsets: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    overlays: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val size = LocalWindowInfo.current.containerSize
    val wide = with(LocalDensity.current) {
        size.width.toDp() >= 840.dp || (size.width > size.height && size.width.toDp() >= 600.dp)
    }
    val colors = COUITheme.colorScheme
    val scroll = COUIScrollBehavior()
    val pageColor = colors.backgroundWithCard
    val backdrop = if (LocalEnableBlur.current && isRuntimeShaderSupported() && !hasAppWallpaper()) {
        rememberLayerBackdrop(backgroundColor = pageColor)
    } else null
    val panelBlur = remember(backdrop) {
        backdrop?.let { source ->
            MaterialBlurProvider { spec, shape ->
                Modifier.couiMaterialBlur(
                    backdrop = source,
                    style = MaterialBlurStyle(
                        blurRadiusPx = spec.blurRadiusPx,
                        mixColor = spec.mixColor,
                        blendColor = spec.blendColor,
                        blendMode = when (spec.blendMode) {
                            MaterialBlurBlendMode.Overlay -> MaterialBlendMode.Overlay
                            MaterialBlurBlendMode.ColorDodge -> MaterialBlendMode.ColorDodge
                            MaterialBlurBlendMode.GlowOverlay -> MaterialBlendMode.GlowOverlay
                            MaterialBlurBlendMode.GlowColorDodge -> MaterialBlendMode.GlowColorDodge
                        },
                    ),
                    shape = shape,
                )
            }
        }
    }
    val glow: (@Composable BoxScope.() -> Unit)? = backdrop?.let { source ->
        { TopAppBarGlow(source, { scroll.state.glowScrollOffsetPx }, colors.isDark, pageColor, enabled = true) }
    }
    val barColor = if (glow != null) Color.Transparent else wallpaperBarColor(pageColor)
    val navigation: @Composable () -> Unit = {
        if (onBack != null) {
            AppearanceIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.appearance_back), onBack)
        }
    }
    Scaffold(
        modifier = modifier,
        containerColor = appPageColor(pageColor),
        floatingActionButton = floatingActionButton,
        contentWindowInsets = if (includeBottomInsets) WindowInsets.safeDrawing else WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
        ),
        topBar = {
            if (compact || wide || title.isEmpty()) {
                SmallTopAppBar(title = title, color = barColor, scrollBehavior = scroll,
                    navigationIcon = navigation, actions = actions, glow = glow)
            } else {
                TopAppBar(title = title, color = barColor, scrollBehavior = scroll,
                    navigationIcon = navigation, actions = actions, glow = glow)
            }
        },
    ) { padding ->
        CompositionLocalProvider(
            LocalCouiPageScroll provides scroll,
            LocalCouiPageOverlay provides true,
            LocalPopupMaterialBlur provides panelBlur,
            LocalPanelMaterialBlur provides panelBlur,
        ) {
            Box(Modifier.fillMaxSize().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)) {
                content(padding)
            }
            overlays()
        }
    }
}
