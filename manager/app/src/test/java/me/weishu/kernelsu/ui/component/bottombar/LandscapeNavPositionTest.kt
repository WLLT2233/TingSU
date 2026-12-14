package me.weishu.kernelsu.ui.component.bottombar

import org.junit.Assert.assertEquals
import org.junit.Test

class LandscapeNavPositionTest {
    @Test fun restoresLegacyTopOnlyWithoutValidNewValue() {
        assertEquals(LandscapeNavPosition.Side, LandscapeNavPosition.restore(null, false))
        assertEquals(LandscapeNavPosition.Top, LandscapeNavPosition.restore(null, true))
        assertEquals(LandscapeNavPosition.Bottom, LandscapeNavPosition.restore("bottom", true))
        assertEquals(LandscapeNavPosition.Side, LandscapeNavPosition.restore("unknown", false))
    }

    @Test fun cyclesThroughEveryPlacement() {
        val side = LandscapeNavPosition.Side
        assertEquals(LandscapeNavPosition.Top, side.next())
        assertEquals(LandscapeNavPosition.Bottom, side.next().next())
        assertEquals(side, side.next().next().next())
    }
}
