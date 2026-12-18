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

    @Test fun movesTheStatusCardAndRestoresItsNewPosition() {
        val order = CustomHomeCard.defaults.moveCard(CustomHomeCard.Status, CustomHomeCard.System)
        assertEquals(listOf(CustomHomeCard.Title, CustomHomeCard.Counts, CustomHomeCard.System, CustomHomeCard.Status), order)
        assertEquals(order, CustomHomeCard.restore(order.joinToString(",") { it.name }))
    }
}
