package me.weishu.kernelsu.ui.screen.colorpalette

import android.os.Build
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.materialkolor.dynamiccolor.ColorSpec
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.screen.appearance.AppearanceControls
import me.weishu.kernelsu.ui.screen.appearance.AppearanceCopy
import me.weishu.kernelsu.ui.screen.appearance.AppearancePage
import me.weishu.kernelsu.ui.screen.appearance.AppearancePanel
import me.weishu.kernelsu.ui.screen.appearance.AppearancePreview
import me.weishu.kernelsu.ui.screen.appearance.AppearanceSection
import me.weishu.kernelsu.ui.screen.appearance.AppearanceSlider
import me.weishu.kernelsu.ui.screen.appearance.AppearanceTabs
import me.weishu.kernelsu.ui.screen.appearance.AppearanceToggle
import me.weishu.kernelsu.ui.screen.appearance.CouiChoicePreference
import me.weishu.kernelsu.ui.screen.appearance.StartupAnimationSetting
import me.weishu.kernelsu.ui.screen.home.HomeUiState
import me.weishu.kernelsu.ui.theme.ColorMode
import me.weishu.kernelsu.ui.theme.PaletteStyle
import me.weishu.kernelsu.ui.theme.keyColorOptions
import kotlin.math.roundToInt

@Composable
internal fun ColorPaletteScreenCoui(
    state: ColorPaletteUiState,
    actions: ColorPaletteScreenActions,
    homeState: HomeUiState,
) {
    var section by rememberSaveable { mutableStateOf(AppearanceSection.Colors) }
    val settings = state.uiState
    val preview: (@Composable () -> Unit)? = if (section == AppearanceSection.Colors || section == AppearanceSection.Home) {
        { AppearancePreview(homeState) }
    } else null
    AppearancePage(R.string.settings_theme, onBack = actions.onBack, widePreview = preview) {
        item(key = "sections") { AppearanceTabs(section) { section = it } }
        item(key = section.name) {
            when (section) {
                AppearanceSection.Home, AppearanceSection.Labels -> AppearanceControls(section, homeState)
                AppearanceSection.Colors -> AppearancePanel(Modifier.fillMaxWidth()) {
                    val modes = listOf(ColorMode.SYSTEM, ColorMode.LIGHT, ColorMode.DARK)
                    CouiChoicePreference(
                        stringResource(R.string.settings_theme), null,
                        listOf(R.string.settings_theme_mode_system, R.string.settings_theme_mode_light,
                            R.string.settings_theme_mode_dark).map { stringResource(it) },
                        modes.indexOf(ColorMode.fromValue(state.currentColorMode.toNonMonetMode())).coerceAtLeast(0),
                        { actions.onSetThemeMode(modes[it].value) },
                    )
                    AppearanceToggle(stringResource(R.string.settings_monet), settings.miuixMonet, actions.onSetMiuixMonet)
                    if (settings.miuixMonet) {
                        val seeds = listOf(0) + keyColorOptions
                        val labels = listOf(R.string.settings_key_color_default, R.string.color_red, R.string.color_pink,
                            R.string.color_purple, R.string.color_deep_purple, R.string.color_indigo, R.string.color_blue,
                            R.string.color_cyan, R.string.color_teal, R.string.color_green, R.string.color_yellow,
                            R.string.color_amber, R.string.color_orange, R.string.color_brown, R.string.color_blue_grey,
                            R.string.color_sakura)
                        CouiChoicePreference(stringResource(R.string.settings_key_color), null,
                            labels.map { stringResource(it) }, seeds.indexOf(settings.keyColor).coerceAtLeast(0),
                            { actions.onSetKeyColor(seeds[it]) })
                        val styles = PaletteStyle.entries
                        CouiChoicePreference(stringResource(R.string.settings_color_style), null, styles.map { it.name },
                            state.currentPaletteStyle.ordinal, { actions.onSetColorStyle(styles[it].name) })
                        val isCmf = state.currentPaletteStyle == PaletteStyle.Cmf
                        val specs = ColorSpec.SpecVersion.entries.filter { (it == ColorSpec.SpecVersion.SPEC_2026) == isCmf }
                        CouiChoicePreference(stringResource(R.string.settings_color_spec), null, specs.map { it.name },
                            specs.indexOf(state.currentColorSpec).coerceAtLeast(0), { actions.onSetColorSpec(specs[it].name) },
                            enabled = !isCmf)
                        AppearanceToggle(stringResource(R.string.settings_theme_pure_black), settings.miuixPureBlack,
                            actions.onSetMiuixPureBlack, stringResource(R.string.settings_theme_pure_black_summary))
                    }
                }
                AppearanceSection.Navigation -> AppearancePanel(Modifier.fillMaxWidth()) {
                    AppearanceToggle(stringResource(R.string.settings_floating_bottom_bar), settings.enableFloatingBottomBar,
                        actions.onSetEnableFloatingBottomBar)
                    if (settings.enableFloatingBottomBar && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        AppearanceToggle(
                            stringResource(R.string.settings_enable_blur), settings.enableBlur, actions.onSetEnableBlur,
                            summary = stringResource(R.string.settings_enable_blur_summary),
                        )
                    }
                    AppearanceToggle(stringResource(R.string.settings_navigation_badge), settings.enableNavigationBadge,
                        actions.onSetEnableNavigationBadge, stringResource(R.string.settings_navigation_badge_summary))
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        AppearanceToggle(stringResource(R.string.settings_enable_predictive_back), settings.enablePredictiveBack,
                            actions.onSetEnablePredictiveBack, stringResource(R.string.settings_enable_predictive_back_summary))
                    }
                    AppearanceToggle(stringResource(R.string.settings_enable_swipe_dismiss), settings.enableSwipeDismiss,
                        actions.onSetEnableSwipeDismiss, stringResource(R.string.settings_enable_swipe_dismiss_summary))
                    CouiChoicePreference(stringResource(R.string.settings_pager_gesture_mode), null,
                        listOf(stringResource(R.string.settings_pager_gesture_native), stringResource(R.string.settings_pager_gesture_cross_axis)),
                        settings.pagerInterceptionMode, actions.onSetPagerInterceptionMode)
                }
                AppearanceSection.Interface -> AppearancePanel(Modifier.fillMaxWidth()) {
                    StartupAnimationSetting()
                    var scale by remember(settings.pageScale) { mutableFloatStateOf(settings.pageScale) }
                    AppearanceCopy("${stringResource(R.string.settings_page_scale)} · ${(scale * 100).roundToInt()}%",
                        Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), title = true)
                    AppearanceCopy(stringResource(R.string.settings_page_scale_summary), Modifier.padding(horizontal = 16.dp))
                    androidx.compose.foundation.layout.Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        AppearanceSlider(scale, { scale = it }, { actions.onSetPageScale(scale) }, 0.8f..1.1f)
                    }
                }
                AppearanceSection.Details -> AppearancePanel(Modifier.fillMaxWidth()) {
                    var lines by remember(settings.moduleDescriptionMaxLines) { mutableFloatStateOf(settings.moduleDescriptionMaxLines.toFloat()) }
                    AppearanceCopy("${stringResource(R.string.settings_module_description_max_lines)} · ${lines.roundToInt()}",
                        Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), title = true)
                    AppearanceCopy(stringResource(R.string.settings_module_description_max_lines_summary), Modifier.padding(horizontal = 16.dp))
                    androidx.compose.foundation.layout.Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        AppearanceSlider(lines, { lines = it.roundToInt().toFloat() },
                            { actions.onSetModuleDescriptionMaxLines(lines.roundToInt()) }, 1f..5f)
                    }
                }
            }
        }
    }
}
