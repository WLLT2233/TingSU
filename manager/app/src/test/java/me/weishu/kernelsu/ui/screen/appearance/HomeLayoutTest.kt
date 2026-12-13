package me.weishu.kernelsu.ui.screen.appearance

import org.junit.Assert.assertEquals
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
}
