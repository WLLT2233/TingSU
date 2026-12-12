package me.weishu.kernelsu.ui.component.bottombar

import org.junit.Assert.assertEquals
import org.junit.Test

class MainPagerDestinationsTest {
    @Test
    fun restrictedModeShowsOnlyHomeAndSettings() {
        val destinations = mainPagerDestinations(fullFeatured = false)
        assertEquals(listOf(BottomBarDestination.Home, BottomBarDestination.Setting), destinations)
        assertEquals(1, destinations.indexForSavedPage(BottomBarDestination.Setting.ordinal))
        assertEquals(0, destinations.indexForSavedPage(BottomBarDestination.SuperUser.ordinal))
        assertEquals(0, destinations.indexForSavedPage(BottomBarDestination.Module.ordinal))
    }

    @Test
    fun previewExposesBothManagementTabsAndPreservesSavedSelection() {
        val destinations = mainPagerDestinations(fullFeatured = false, preview = true)
        assertEquals(BottomBarDestination.entries, destinations)
        assertEquals(BottomBarDestination.Module.ordinal, destinations.indexForSavedPage(BottomBarDestination.Module.ordinal))
    }

    @Test
    fun fullModePreservesSavedPageIndices() {
        val destinations = mainPagerDestinations(fullFeatured = true)
        BottomBarDestination.entries.forEach { destination ->
            assertEquals(destination, destinations[destinations.indexForSavedPage(destination.ordinal)])
        }
    }
}
