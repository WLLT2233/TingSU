package me.weishu.kernelsu.ui.util

import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.nav.runtime.NavChange
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition

// Adapted from SukiSU-Nova's BackgroundNavTransition (GPL-3.0). Covered pages
// must not remain visible through a transparent destination.
internal val BackgroundNavTransition = navGraphicsTransition { scope ->
    val width = scope.layoutSize.width.toFloat()
    val depth = scope.relativeDepth
    val direction = if (scope.layoutDirection == LayoutDirection.Rtl) -1 else 1
    if (depth <= 0f) {
        translationX = (direction * (-depth).coerceIn(0f, 1f) * width).roundToInt().toFloat()
    } else {
        val progress = depth.coerceIn(0f, 1f)
        translationX = -direction * progress * width * 0.25f
        val push = scope.change is NavChange.Push || scope.change is NavChange.MultiPush
        alpha = if (push && scope.gesture == null) 0f else 1f - progress
    }
}
