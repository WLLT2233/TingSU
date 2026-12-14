package me.weishu.kernelsu.ui.screen.appearance

import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

internal data class WallpaperColorAdjustments(
    val brightness: Int = 0,
    val contrast: Int = 100,
    val saturation: Int = 100,
) {
    fun colorFilter(): ColorFilter? {
        if (this == WallpaperColorAdjustments()) return null

        val gain = contrast / 100f
        val offset = 127.5f * (1f - gain) + 255f * (brightness / 100f)
        // Apply saturation before adjusting the contrast and brightness of each RGB channel.
        val matrix = ColorMatrix(floatArrayOf(
            gain, 0f, 0f, 0f, offset,
            0f, gain, 0f, 0f, offset,
            0f, 0f, gain, 0f, offset,
            0f, 0f, 0f, 1f, 0f,
        ))
        matrix *= ColorMatrix().apply { setToSaturation(saturation / 100f) }
        return ColorFilter.colorMatrix(matrix)
    }
}
