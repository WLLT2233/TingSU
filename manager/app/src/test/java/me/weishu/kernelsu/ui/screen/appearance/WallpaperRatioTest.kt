package me.weishu.kernelsu.ui.screen.appearance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperRatioTest {
    @Test
    fun fixedCropPreservesRatioInBothOrientationsAndFillModes() {
        for ((w, h) in listOf(1080f to 2400f, 2400f to 1080f)) {
            for ((x, y) in listOf(1 to 1, 3 to 4, 4 to 3, 9 to 16, 16 to 9, 11 to 19)) {
                val ratio = checkNotNull(WallpaperRatio.create(x, y)).aspect
                val fit = wallpaperCropViewport(w, h, ratio, fit = true)
                val fill = wallpaperCropViewport(w, h, ratio, fit = false)
                assertEquals(ratio, fit.width / fit.height, 0.001f)
                assertEquals(ratio, fill.width / fill.height, 0.001f)
                assertTrue(fit.left >= -0.001f && fit.top >= -0.001f)
                assertTrue(fill.left <= 0.001f && fill.top <= 0.001f)
            }
        }
    }

    @Test
    fun customRatioIsValidatedAndReduced() {
        assertEquals(WallpaperRatio.create(4, 3), WallpaperRatio.create(400, 300))
        assertNotNull(WallpaperRatio.create(23, 11))
        assertNull(WallpaperRatio.create(0, 11))
        assertNull(WallpaperRatio.create(11, 10000))
    }
}
