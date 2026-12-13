package me.weishu.kernelsu.ui.screen.appearance

import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperFramingTest {
    @Test
    fun fillCanCropToEitherEdgeWithoutExposingBackground() {
        val left = wallpaperPlacement(200f, 200f, 400, 200, false, WallpaperFraming(x = -1f))
        val right = wallpaperPlacement(200f, 200f, 400, 200, false, WallpaperFraming(x = 1f))

        assertEquals(WallpaperPlacement(400f, 200f, 0f, 0f), left)
        assertEquals(WallpaperPlacement(400f, 200f, -200f, 0f), right)
    }

    @Test
    fun fitKeepsTheEntireImageAndIgnoresCropSettings() {
        val placement = wallpaperPlacement(200f, 200f, 400, 200, true, WallpaperFraming(4f, 1f, -1f))

        assertEquals(WallpaperPlacement(200f, 100f, 0f, 50f), placement)
    }

    @Test
    fun gestureClampsZoomAndPanAndCentersAxesWithoutTravel() {
        val frame = WallpaperFraming().transform(200f, 200f, 400, 200, 10f, 10_000f, -10_000f)
        val resetZoom = frame.transform(200f, 200f, 400, 200, 0.01f, 0f, 0f)

        assertEquals(WallpaperFraming(4f, -1f, 1f), frame)
        assertEquals(WallpaperFraming(1f, -1f, 0f), resetZoom)
    }
}
