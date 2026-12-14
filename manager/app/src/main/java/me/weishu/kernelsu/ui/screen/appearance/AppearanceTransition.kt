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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.theme.AppSettings

@Composable
internal fun interfaceAnimationsEnabled(): Boolean =
    AppearancePreferences.get(LocalContext.current).interfaceAnimation && ValueAnimator.areAnimatorsEnabled()

@Composable
internal fun rememberAppearanceTransition(style: UiStyle, settings: AppSettings, dark: Boolean): Modifier {
    val enabled = interfaceAnimationsEnabled()
    val shift = with(LocalDensity.current) { 20.dp.toPx() }
    val orientation = LocalConfiguration.current.orientation
    val key = "$orientation/${style.value}/$settings/$dark"
    var previous by rememberSaveable { mutableStateOf(key) }
    val changed = previous != key
    val progress = remember(key) { Animatable(if (changed && enabled) 0f else 1f) }
    LaunchedEffect(progress, enabled) {
        previous = key
        if (enabled && progress.value < 1f) progress.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        else progress.snapTo(1f)
    }
    return Modifier.graphicsLayer {
        val frame = if (enabled) progress.value else 1f
        alpha = 0.35f + 0.65f * frame
        translationY = shift * (1f - frame)
    }
}
