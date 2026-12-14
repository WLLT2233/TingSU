package me.weishu.kernelsu.ui.screen.appearance

import org.junit.Assert.assertEquals
import org.junit.Test

class CustomHomeCardTest {
    @Test fun distinguishesMissingOrderFromDeliberatelyEmptyOrder() {
        assertEquals(CustomHomeCard.defaults, CustomHomeCard.restore(null))
        assertEquals(emptyList<CustomHomeCard>(), CustomHomeCard.restore(""))
    }

    @Test fun keepsOrderAndSkipsDuplicatesOrObsoleteCards() {
        assertEquals(listOf(CustomHomeCard.Files, CustomHomeCard.System), CustomHomeCard.restore("Files,old,System,Files"))
    }
}
