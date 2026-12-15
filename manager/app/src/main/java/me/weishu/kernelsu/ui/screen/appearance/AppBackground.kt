package me.weishu.kernelsu.ui.screen.appearance

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.blur.LayerBackdrop as CouiLayerBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop as couiLayerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop as rememberCouiLayerBackdrop
import io.github.suqi8.coui.kmp.shader.isRuntimeShaderSupported as isCouiShaderSupported
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.theme.LocalEnableFloatingBottomBar
import me.weishu.kernelsu.ui.util.isLandscapeWindow
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import kotlin.math.roundToInt

internal val LocalHasWallpaper = staticCompositionLocalOf { false }
internal val LocalWallpaperBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
internal val LocalCouiWallpaperBackdrop = staticCompositionLocalOf<CouiLayerBackdrop?> { null }
internal val LocalWallpaperOrientation = staticCompositionLocalOf<WallpaperOrientation?> { null }

@Composable
internal fun hasAppWallpaper(): Boolean = LocalHasWallpaper.current

@Composable
internal fun currentWallpaperOrientation(): WallpaperOrientation =
    LocalWallpaperOrientation.current ?:
        if (isLandscapeWindow()) WallpaperOrientation.Landscape else WallpaperOrientation.Portrait

@Composable
internal fun appPageColor(default: Color = appBackgroundColor()): Color =
    if (LocalHasWallpaper.current) Color.Transparent else default

@Composable
internal fun wallpaperBarColor(default: Color, bottom: Boolean = false): Color {
    if (!LocalHasWallpaper.current) return default
    val prefs = currentAppearance()
    return default.copy(alpha = if (bottom) prefs.wallpaperBottomTint else prefs.wallpaperTopTint)
}

@Composable
internal fun wallpaperGlassTopAlpha(default: () -> Float = { 1f }): () -> Float {
    if (!LocalHasWallpaper.current) return default
    val alpha = wallpaperBarColor(Color.White).alpha
    return { alpha }
}

@Composable
internal fun WallpaperImage(
    bitmap: ImageBitmap,
    modifier: Modifier,
    fit: Boolean,
    framing: WallpaperFraming,
    alpha: Float = 1f,
    blur: Float = 0f,
    colors: WallpaperColorAdjustments = WallpaperColorAdjustments(),
) {
    val colorFilter = remember(colors) { colors.colorFilter() }
    Canvas(modifier.clipToBounds().blur(blur.dp, BlurredEdgeTreatment.Rectangle)) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val crop = framing.ratio?.let { wallpaperCropViewport(size.width, size.height, it.aspect, fit) }
            ?: WallpaperPlacement(size.width, size.height, 0f, 0f)
        val placement = wallpaperPlacement(
            crop.width, crop.height, bitmap.width, bitmap.height,
            fit = fit && framing.ratio == null, frame = framing,
        )
        clipRect(crop.left, crop.top, crop.left + crop.width, crop.top + crop.height) {
            drawImage(
                image = bitmap,
                dstOffset = IntOffset((crop.left + placement.left).roundToInt(), (crop.top + placement.top).roundToInt()),
                dstSize = IntSize(placement.width.roundToInt().coerceAtLeast(1), placement.height.roundToInt().coerceAtLeast(1)),
                alpha = alpha,
                colorFilter = colorFilter,
            )
        }
    }
}

@Composable
internal fun appBackgroundColor(): Color = when (LocalUiStyle.current) {
    UiStyle.Coui -> COUITheme.colorScheme.backgroundWithCard
    UiStyle.Miuix -> MiuixTheme.colorScheme.surface
    UiStyle.Material -> MaterialTheme.colorScheme.surfaceContainer
}

@Composable
internal fun AppBackground(contentModifier: Modifier = Modifier, content: @Composable (hasWallpaper: Boolean) -> Unit) {
    val prefs = currentAppearance()
    val orientation = currentWallpaperOrientation()
    val wallpaper = prefs.activeWallpaper(orientation)
    val bitmap = rememberAppearanceBitmap(wallpaper.filename)
    val baseColor = appBackgroundColor()
    val style = LocalUiStyle.current
    val needsMiuixBackdrop = style == UiStyle.Miuix || LocalEnableBlur.current
    val wallpaperBackdrop = if (bitmap != null && needsMiuixBackdrop && isRuntimeShaderSupported()) {
        rememberLayerBackdrop()
    } else null
    val couiWallpaperBackdrop = if (bitmap != null && style == UiStyle.Coui &&
        LocalEnableFloatingBottomBar.current && LocalEnableBlur.current && isCouiShaderSupported()
    ) {
        rememberCouiLayerBackdrop()
    } else null
    Box(Modifier.fillMaxSize().background(baseColor)) {
        if (bitmap != null) {
            val capture = Modifier
                .then(if (couiWallpaperBackdrop != null) Modifier.couiLayerBackdrop(couiWallpaperBackdrop) else Modifier)
                .then(if (wallpaperBackdrop != null) Modifier.layerBackdrop(wallpaperBackdrop) else Modifier)
            Box(Modifier.matchParentSize().then(capture).background(baseColor)) {
                WallpaperImage(
                    bitmap, modifier = Modifier.matchParentSize(),
                    fit = wallpaper.fit, framing = wallpaper.framing,
                    alpha = prefs.homeBackgroundStrength,
                    blur = prefs.wallpaperBlur,
                    colors = prefs.wallpaperColors,
                )
            }
        }
        CompositionLocalProvider(
            LocalHasWallpaper provides (bitmap != null),
            LocalWallpaperBackdrop provides wallpaperBackdrop,
            LocalCouiWallpaperBackdrop provides couiWallpaperBackdrop,
        ) {
            Box(contentModifier.fillMaxSize()) { content(bitmap != null) }
        }
    }
}
