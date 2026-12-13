package me.weishu.kernelsu.ui.screen.appearance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WallpaperOptionsTest {
    @Test
    fun landscapeFallbackPreservesPortraitFitAndCrop() {
        val portrait = WallpaperOptions("portrait.webp", WallpaperFraming(2f, 0.5f, -0.5f), fit = true)
        val landscape = WallpaperOptions("landscape.webp", WallpaperFraming(3f, -0.5f, 0.6f))
        assertEquals(portrait, selectWallpaper(WallpaperOrientation.Portrait, portrait, landscape))
        assertEquals(landscape, selectWallpaper(WallpaperOrientation.Landscape, portrait, landscape))
        val removed = landscape.withImage(null)
        assertNull(removed.filename)
        assertEquals(WallpaperFraming(), removed.framing)
        assertEquals(portrait, selectWallpaper(WallpaperOrientation.Landscape, portrait, removed))
    }

    @Test
    fun cropBoundsFollowTheEditedOrientationNotTheCurrentWindow() {
        assertEquals(2f, WallpaperOrientation.Landscape.cropAspectRatio(400, 800), 0f)
        assertEquals(0.5f, WallpaperOrientation.Portrait.cropAspectRatio(800, 400), 0f)
    }
}
