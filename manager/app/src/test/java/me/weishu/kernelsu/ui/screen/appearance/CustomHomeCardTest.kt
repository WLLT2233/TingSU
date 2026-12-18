package me.weishu.kernelsu.ui.screen.appearance

import org.junit.Assert.assertEquals
import org.junit.Test

class CustomHomeCardTest {
    @Test fun distinguishesMissingOrderFromOrderWithOnlyRequiredStatus() {
        assertEquals(CustomHomeCard.defaults, CustomHomeCard.restore(null))
        assertEquals(listOf(CustomHomeCard.Status), CustomHomeCard.restore(""))
    }

    @Test fun keepsOrderAndSkipsDuplicatesOrObsoleteCards() {
        assertEquals(listOf(CustomHomeCard.Status, CustomHomeCard.Files, CustomHomeCard.System),
            CustomHomeCard.restore("Files,old,System,Files"))
    }

    @Test fun bringingStatusToFrontPreservesItsPositionAndPersistsLayerOrder() {
        val frames = initialHomeFrames(CustomHomeCard.defaults, false)
        val order = frames.raiseHomeWidget(CustomHomeCard.Status)
        assertEquals(frames[1], order.last())
        assertEquals(order, decodeHomeFrames(order.encodeHomeFrames()))
    }
}
