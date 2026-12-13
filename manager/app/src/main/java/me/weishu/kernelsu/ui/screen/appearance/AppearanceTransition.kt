package me.weishu.kernelsu.ui.screen.appearance

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.theme.AppSettings

@Composable
internal fun rememberAppearanceTransition(style: UiStyle, settings: AppSettings, dark: Boolean): Modifier {
    val enabled = AppearancePreferences.get(LocalContext.current).interfaceAnimation
    val orientation = LocalConfiguration.current.orientation
    val key = "$orientation/${style.value}/$settings/$dark"
    var previous by rememberSaveable { mutableStateOf(key) }
    val changed = previous != key
    val progress = remember(key) { Animatable(if (changed && enabled && ValueAnimator.areAnimatorsEnabled()) 0f else 1f) }
    LaunchedEffect(progress, enabled) {
        previous = key
        if (enabled && progress.value < 1f) progress.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        else progress.snapTo(1f)
    }
    return Modifier.graphicsLayer { alpha = 0.72f + 0.28f * progress.value }
}
