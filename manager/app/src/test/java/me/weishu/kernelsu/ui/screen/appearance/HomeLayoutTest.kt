package me.weishu.kernelsu.ui.screen.appearance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutTest {
    @Test
    fun defaultAndUnknownValuesKeepTheTingSuLayout() {
        assertEquals(HomeLayout.TingSu, HomeLayout.fromToken(null))
        assertEquals(HomeLayout.TingSu, HomeLayout.fromToken("unsupported"))
    }

    @Test
    fun recognizesOriginalFinaSuLayoutTokens() {
        assertEquals(HomeLayout.Circle, HomeLayout.fromToken("circle"))
        assertEquals(HomeLayout.Grid, HomeLayout.fromToken("kernelsu"))
        assertEquals(HomeLayout.Focus, HomeLayout.fromToken("focus"))
        assertEquals(HomeLayout.Dashboard, HomeLayout.fromToken("dashboard_ui"))
        assertEquals(HomeLayout.Stats, HomeLayout.fromToken("stats"))
        assertEquals(HomeLayout.entries.size, HomeLayout.entries.map { it.token }.distinct().size)
    }

    @Test
    fun enablesDeviceSamplingOnlyInLayoutsWithReadings() {
        assertEquals(listOf(HomeLayout.Focus, HomeLayout.Stats), HomeLayout.entries.filter { it.showsDeviceStats })
    }

    @Test
    fun titleOpacityFollowsTheActiveColorMode() {
        val image = HomeTitleImage(dayOpacity = 0.63f, nightOpacity = 0.35f)
        assertEquals(0.63f, image.opacity(dark = false), 0f)
        assertEquals(0.35f, image.opacity(dark = true), 0f)
    }

    @Test fun freeformPositionsAndDimensionsSurviveSerialization() {
        val frames = initialHomeFrames(CustomHomeCard.defaults, false).mapIndexed { index, frame ->
            if (index == 1) frame.move(-0.01f, 0.18f).resize(-0.2f, 0.05f) else frame
        }
        assertEquals(frames, decodeHomeFrames(frames.encodeHomeFrames()))
        assertNull(decodeHomeFrames("Status,NaN,0.1,0.8,0.6"))
        assertNull(decodeHomeFrames("Title,0.1,0.1,0.8,0.6"))
    }

    @Test fun movementAndResizeStayOnCanvasButDoNotSnapToSlots() {
        val original = HomeWidgetFrame(CustomHomeCard.Status, 0.05f, 0.1f, 0.4f, 0.3f)
        val dragged = original.move(0.123f, 0.234f)
        assertEquals(0.173f, dragged.x, 0.0001f)
        assertEquals(0.334f, dragged.y, 0.0001f)
        val resized = dragged.resize(2f, 2f)
        assertEquals(dragged.x, resized.x, 0.0001f)
        assertEquals(1f, resized.x + resized.width, 0.0001f)
        assertEquals(1f, resized.y + resized.height, 0.0001f)
        assertEquals(0f, dragged.move(-2f, -2f).x, 0f)
    }

    @Test fun migratesLegacyWidgetOrderInBothOrientationsWithoutOverlap() {
        val cards = CustomHomeCard.restore("Title,Readings,Counts,System,Files,Status")
        for (wide in listOf(false, true)) {
            val frames = initialHomeFrames(cards, wide)
            assertEquals(cards, frames.map { it.card })
            assertTrue(frames.all { it.x >= 0f && it.y >= 0f && it.x + it.width <= 1f && it.y + it.height <= 1f })
            for ((index, frame) in frames.withIndex()) assertTrue(frames.drop(index + 1).none { other ->
                frame.x < other.x + other.width && other.x < frame.x + frame.width &&
                    frame.y < other.y + other.height && other.y < frame.y + frame.height
            })
        }
    }

    @Test fun presetsFollowTheirDescriptionsAtPhoneAndTabletWidths() {
        fun shown(layout: HomeLayout, width: Float = 390f) = homePresetPlan(layout, width, counts = true, info = true)
        assertEquals(listOf(HomePanel.Status, HomePanel.Warnings, HomePanel.Shortcuts, HomePanel.Info), shown(HomeLayout.TingSu).left)
        assertEquals(listOf(HomePanel.CenterStatus, HomePanel.Shortcuts, HomePanel.CombinedInfo), shown(HomeLayout.Circle).left.take(3))
        assertTrue(shown(HomeLayout.Grid).right.isEmpty())
        assertEquals(listOf(HomePanel.StackedCounts), shown(HomeLayout.Grid, 450f).right)
        assertEquals(listOf(HomePanel.Status, HomePanel.CombinedInfo, HomePanel.Readings), shown(HomeLayout.Focus).left.take(3))
        assertEquals(listOf(HomePanel.Status, HomePanel.Shortcuts), shown(HomeLayout.Dashboard, 700f).left)
        assertEquals(listOf(HomePanel.Info), shown(HomeLayout.Dashboard, 700f).right)
        assertTrue(homePresetPlan(HomeLayout.Dashboard, 700f, counts = false, info = false).right.isEmpty())
        assertEquals(listOf(HomePanel.Status, HomePanel.Readings, HomePanel.Shortcuts), shown(HomeLayout.Stats, 700f).left.take(3))
    }

    @Test fun draggingEachCornerKeepsTheOppositeCornerFixed() {
        val original = HomeWidgetFrame(CustomHomeCard.Status, 0.2f, 0.2f, 0.4f, 0.4f)
        for (fromLeft in listOf(false, true)) for (fromTop in listOf(false, true)) {
            val resized = original.resize(0.1f, 0.1f, fromLeft, fromTop)
            assertEquals(if (fromLeft) 0.6f else 0.2f, if (fromLeft) resized.x + resized.width else resized.x, 0.0001f)
            assertEquals(if (fromTop) 0.6f else 0.2f, if (fromTop) resized.y + resized.height else resized.y, 0.0001f)
        }
    }

    @Test fun initialCanvasUsesMeasuredContentInsteadOfStretchingEveryCard() {
        val cards = listOf(CustomHomeCard.Title, CustomHomeCard.Status, CustomHomeCard.System)
        val heights = mapOf(cards[0] to 40f, cards[1] to 180f, cards[2] to 275f)
        val portrait = homeCanvasDefaults(cards, false, 300f, heights::getValue)
        assertTrue(portrait.height > 495f)
        portrait.frames.forEach { frame -> assertEquals(heights.getValue(frame.card), frame.height * portrait.height, 0.001f) }
        val wider = homeCanvasDefaults(cards, true, 300f, heights::getValue)
        assertTrue(wider.height < portrait.height)
        assertTrue(wider.frames.last().x > wider.frames.first().x)
    }
}
