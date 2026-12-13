package me.weishu.kernelsu.ui.component.bottombar

import me.weishu.kernelsu.data.repository.floatingBottomBarKey
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.util.isLandscapeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveNavigationTest {
    @Test
    fun landscapeUsesRailEvenOnSmallWindowsWithFloatingBarEnabled() {
        assertTrue(isLandscapeWindow(720, 360))
        assertFalse(isLandscapeWindow(720, 0))
        assertFalse(isLandscapeWindow(600, 600))
        for (style in UiStyle.entries) {
            assertTrue(useNavigationRail(landscape = true, splitPane = false, style, floating = true))
            assertFalse(useNavigationRail(landscape = false, splitPane = false, style, floating = false))
            assertTrue(useNavigationRail(landscape = false, splitPane = true, style, floating = false))
            assertEquals(style == UiStyle.Material, useNavigationRail(landscape = false, splitPane = true, style, floating = true))
        }
    }

    @Test
    fun floatingBottomBarIsStoredPerSupportedTheme() {
        assertNotEquals(floatingBottomBarKey(UiStyle.Coui), floatingBottomBarKey(UiStyle.Miuix))
        assertNull(floatingBottomBarKey(UiStyle.Material))
    }
}
