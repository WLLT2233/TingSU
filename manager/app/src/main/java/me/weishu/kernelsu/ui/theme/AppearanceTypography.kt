package me.weishu.kernelsu.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import io.github.suqi8.coui.kmp.theme.TextStyles as CouiTextStyles
import me.weishu.kernelsu.ui.screen.appearance.AppearancePreferences
import top.yukonga.miuix.kmp.theme.TextStyles as MiuixTextStyles

@Composable
internal fun appearanceFontFamily(): FontFamily? =
    AppearancePreferences.get(LocalContext.current).font.family

internal fun Typography.withFont(family: FontFamily): Typography = copy(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family),
)

internal fun MiuixTextStyles.withFont(family: FontFamily): MiuixTextStyles = copy(
    main = main.copy(fontFamily = family),
    paragraph = paragraph.copy(fontFamily = family),
    body1 = body1.copy(fontFamily = family),
    body2 = body2.copy(fontFamily = family),
    button = button.copy(fontFamily = family),
    footnote1 = footnote1.copy(fontFamily = family),
    footnote2 = footnote2.copy(fontFamily = family),
    headline1 = headline1.copy(fontFamily = family),
    headline2 = headline2.copy(fontFamily = family),
    subtitle = subtitle.copy(fontFamily = family),
    title1 = title1.copy(fontFamily = family),
    title2 = title2.copy(fontFamily = family),
    title3 = title3.copy(fontFamily = family),
    title4 = title4.copy(fontFamily = family),
)

internal fun CouiTextStyles.withFont(family: FontFamily): CouiTextStyles = copy(
    displayL = displayL.copy(fontFamily = family),
    display = display.copy(fontFamily = family),
    displayM = displayM.copy(fontFamily = family),
    displayS = displayS.copy(fontFamily = family),
    displayXS = displayXS.copy(fontFamily = family),
    headlineL = headlineL.copy(fontFamily = family),
    headlineM = headlineM.copy(fontFamily = family),
    headlineS = headlineS.copy(fontFamily = family),
    headlineXS = headlineXS.copy(fontFamily = family),
    bodyXL = bodyXL.copy(fontFamily = family),
    bodyL = bodyL.copy(fontFamily = family),
    bodyM = bodyM.copy(fontFamily = family),
    bodyS = bodyS.copy(fontFamily = family),
    bodyXS = bodyXS.copy(fontFamily = family),
    buttonL = buttonL.copy(fontFamily = family),
    buttonM = buttonM.copy(fontFamily = family),
    buttonS = buttonS.copy(fontFamily = family),
    description = description.copy(fontFamily = family),
    caption = caption.copy(fontFamily = family),
    tag = tag.copy(fontFamily = family),
)
