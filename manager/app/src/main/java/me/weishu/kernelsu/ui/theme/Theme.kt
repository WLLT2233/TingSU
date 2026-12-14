package me.weishu.kernelsu.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.materialkolor.dynamiccolor.ColorSpec
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.COUIThemeColor
import io.github.suqi8.coui.kmp.theme.darkColorScheme as couiDarkScheme
import io.github.suqi8.coui.kmp.theme.lightColorScheme as couiLightScheme
import io.github.suqi8.coui.kmp.theme.withThemeColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import me.weishu.kernelsu.data.repository.SettingsRepository
import me.weishu.kernelsu.data.repository.SettingsRepositoryImpl
import me.weishu.kernelsu.ui.LocalUiMode
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiMode
import me.weishu.kernelsu.ui.UiStyle

enum class ColorMode(val value: Int) {
    SYSTEM(0),
    LIGHT(1),
    DARK(2),
    MONET_SYSTEM(3),
    MONET_LIGHT(4),
    MONET_DARK(5),
    DARK_AMOLED(6);

    companion object {
        fun fromValue(value: Int) = entries.find { it.value == value } ?: SYSTEM
    }

    val isSystem: Boolean get() = value == 0 || value == 3
    val isDark: Boolean get() = value == 2 || value == 5 || value == 6
    val isAmoled: Boolean get() = value == 6
    val isMonet: Boolean get() = value >= 3

    fun toNonMonetMode(): Int = when (this) {
        MONET_SYSTEM -> 0
        MONET_LIGHT -> 1
        MONET_DARK, DARK_AMOLED -> 2
        else -> value
    }

    fun toMonetMode(): Int = when (this) {
        SYSTEM -> 3
        LIGHT -> 4
        DARK -> 5
        else -> value
    }
}

enum class PaletteStyle {
    TonalSpot,
    Neutral,
    Vibrant,
    Expressive,
    Rainbow,
    FruitSalad,
    Monochrome,
    Fidelity,
    Content,
    Cmf,
}

data class AppSettings(
    val colorMode: ColorMode,
    val keyColor: Int,
    val paletteStyle: PaletteStyle,
    val colorSpec: ColorSpec.SpecVersion,
    val miuixPureBlack: Boolean = false,
)

val PaletteStyle.supportsSpec2025: Boolean
    get() = this == PaletteStyle.TonalSpot ||
            this == PaletteStyle.Neutral ||
            this == PaletteStyle.Vibrant ||
            this == PaletteStyle.Expressive

fun ColorSpec.SpecVersion.effectiveFor(style: PaletteStyle): ColorSpec.SpecVersion =
    when {
        style == PaletteStyle.Cmf -> ColorSpec.SpecVersion.SPEC_2026
        this == ColorSpec.SpecVersion.SPEC_2026 -> ColorSpec.SpecVersion.SPEC_2021
        this == ColorSpec.SpecVersion.SPEC_2025 && !style.supportsSpec2025 -> ColorSpec.SpecVersion.SPEC_2021
        else -> this
    }

object ThemeController {
    fun getAppSettings(repo: SettingsRepository = SettingsRepositoryImpl()): AppSettings {
        val uiMode = repo.uiMode
        var colorModeValue = repo.themeMode

        if (UiStyle.fromValue(uiMode).compatibilityMode == UiMode.Miuix) {
            val miuixMonet = repo.miuixMonet
            val colorMode = ColorMode.fromValue(colorModeValue)
            colorModeValue = if (!miuixMonet && colorMode.isMonet) {
                colorMode.toNonMonetMode()
            } else if (miuixMonet && !colorMode.isMonet) {
                colorMode.toMonetMode()
            } else {
                colorModeValue
            }
        }

        val colorMode = ColorMode.fromValue(colorModeValue)
        val keyColor = repo.keyColor
        val paletteStyleStr = repo.colorStyle
        val paletteStyle = try {
            PaletteStyle.valueOf(paletteStyleStr)
        } catch (_: Exception) {
            PaletteStyle.TonalSpot
        }
        val colorSpecStr = repo.colorSpec
        val colorSpec = try {
            ColorSpec.SpecVersion.valueOf(colorSpecStr)
        } catch (_: Exception) {
            ColorSpec.SpecVersion.SPEC_2025
        }

        return AppSettings(colorMode, keyColor, paletteStyle, colorSpec, repo.miuixPureBlack)
    }
}

@Composable
fun KernelSUTheme(
    appSettings: AppSettings = ThemeController.getAppSettings(),
    uiMode: UiMode = LocalUiMode.current,
    content: @Composable () -> Unit
) {

    when (uiMode) {
        UiMode.Miuix -> MiuixKernelSUTheme(
            appSettings = appSettings,
        ) {
            if (LocalUiStyle.current == UiStyle.Coui) CouiKernelSUTheme(content)
            else content()
        }

        UiMode.Material -> MaterialKernelSUTheme(
            appSettings = appSettings,
            content = content
        )
    }
}

@Composable
private fun CouiKernelSUTheme(content: @Composable () -> Unit) {
    val dark = isInDarkTheme()
    val miuix = MiuixTheme.colorScheme
    val accent = miuix.primary
    val base = remember(dark, accent) {
        (if (dark) couiDarkScheme() else couiLightScheme()).withThemeColor(COUIThemeColor.fromColor(accent))
    }
    val colors = base.copy(
            primary = miuix.primary,
            onPrimary = miuix.onPrimary,
            error = miuix.error,
            onError = miuix.onError,
            background = miuix.background,
            backgroundWithCard = miuix.surface,
            backgroundElevated = miuix.surfaceContainerHigh,
            backgroundElevatedWithCard = miuix.surfaceContainerHigh,
            surface = miuix.surfaceContainer,
            surfaceTop = miuix.surface,
            surfaceWithCard = miuix.surfaceContainer,
            surfaceContainerHighest = miuix.surfaceContainerHighest,
            card = miuix.surfaceContainer,
            cardBackground = miuix.surfaceContainer,
            cardPressed = miuix.surfaceContainerHigh,
            bar = miuix.surface,
            bottomBar = miuix.surfaceContainer,
            labelPrimary = miuix.onSurface,
            labelPrimaryVariant = miuix.onSurfaceContainer,
            labelSecondary = miuix.onSurfaceVariantSummary,
            labelSecondaryVariant = miuix.onSurfaceSecondary,
            labelTertiary = miuix.onSurfaceVariantActions,
            outline = miuix.outline,
            divider = miuix.dividerLine,
            containerTheme = miuix.primaryContainer,
            secondaryContainer = miuix.secondaryContainer,
    )
    val font = appearanceFontFamily()
    val defaults = COUITheme.textStyles
    val textStyles = remember(defaults, font) { font?.let { defaults.withFont(it) } ?: defaults }
    COUITheme(colors = colors, textStyles = textStyles, content = content)
}

@Composable
@ReadOnlyComposable
fun isInDarkTheme(): Boolean {
    return when (LocalColorMode.current) {
        1, 4 -> false  // Force light mode
        2, 5, 6 -> true   // Force dark mode
        else -> isSystemInDarkTheme()  // Follow system (0 or default)
    }
}

val LocalColorMode = staticCompositionLocalOf { 0 }

val LocalEnableBlur = staticCompositionLocalOf { false }

val LocalEnableFloatingBottomBar = staticCompositionLocalOf { false }


val LocalEnableNavigationBadge = staticCompositionLocalOf { true }

val LocalModuleDescriptionMaxLines = staticCompositionLocalOf { 4 }
