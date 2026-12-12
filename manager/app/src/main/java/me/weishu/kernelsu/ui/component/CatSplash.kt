package me.weishu.kernelsu.ui.component

import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreenViewProvider

/** Play only after the first frame is ready, then hand the screen back to Android. */
internal fun animateCatSplash(splash: SplashScreenViewProvider) {
    ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 500L
        interpolator = LinearInterpolator()
        addUpdateListener { frame ->
            val t = frame.animatedFraction
            val hop = kotlin.math.sin(Math.PI * (t / 0.72f).coerceAtMost(1f)).toFloat()
            val settle = ((t - 0.64f) / 0.36f).coerceIn(0f, 1f)
            splash.iconView.apply {
                translationY = -height * 0.14f * hop
                scaleX = 1f + 0.08f * hop
                scaleY = 1f + 0.13f * hop
                rotation = -8f * hop
            }
            splash.view.alpha = 1f - settle * settle
        }
        doOnEnd { splash.remove() }
        start()
    }
}
