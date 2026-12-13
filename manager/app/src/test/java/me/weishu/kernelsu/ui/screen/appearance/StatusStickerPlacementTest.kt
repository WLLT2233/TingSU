package me.weishu.kernelsu.ui.screen.appearance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class StatusStickerPlacementTest {
    @Test
    fun rectangularStickerKeepsAspectRatioAndUsesItsVisibleShortSideForCorners() {
        assertEquals(
            StickerImagePlacement(10, 32, 48, 24, 6f),
            fitStatusSticker(StickerPlacement(10, 20, 48), 200, 100, 25),
        )
    }

    @Test
    fun malformedStickerTransformsAreSkippedWithoutChangingLayout() {
        val slot = statusStickerPlacement(100, 40, 48f, 0.5f, 0.5f, 1f, Float.NaN)
        assertEquals(null, fitStatusSticker(slot, 100, 100, 22))
    }
    @Test
    fun centerUsesTheActualCardDimensions() {
        assertEquals(StickerPlacement(156, 12, 48), statusStickerPlacement(360, 72, 48f, 0.5f, 0.5f, 1f, 0f))
        assertEquals(StickerPlacement(126, 24, 48), statusStickerPlacement(300, 96, 48f, 0.5f, 0.5f, 1f, 0f))
    }

    @Test
    fun enlargedAndRotatedImagesStayInsideSmallCards() {
        for (width in listOf(1, 36, 200, 360)) {
            for (height in listOf(1, 48, 60, 78)) {
                for (rotation in -360..360 step 5) {
                    for (edge in listOf(0f, 1f)) {
                        val (left, top, side) = statusStickerPlacement(width, height, 48f, edge, edge, 2.5f, rotation.toFloat())
                        val angle = Math.toRadians(rotation.toDouble())
                        val overhang = side * (abs(cos(angle)) + abs(sin(angle)) - 1.0) / 2
                        assertTrue(left - overhang >= -0.001 && left + side + overhang <= width + 0.001)
                        assertTrue(top - overhang >= -0.001 && top + side + overhang <= height + 0.001)
                    }
                }
            }
        }
    }

    @Test
    fun emptyCardSkipsStickerPlacement() {
        assertEquals(StickerPlacement(0, 0, 0), statusStickerPlacement(200, 0, 48f, 0f, 0f, 1f, 0f))
    }
}
