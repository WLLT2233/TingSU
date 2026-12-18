package me.weishu.kernelsu.ui.component.bottombar

import org.junit.Assert.assertEquals
import org.junit.Test

class MainPagerDestinationsTest {
    @Test
    fun restrictedModeKeepsFilesWithoutRoot() {
        val destinations = mainPagerDestinations(fullFeatured = false)
        assertEquals(listOf(BottomBarDestination.Home, BottomBarDestination.Files, BottomBarDestination.Setting), destinations)
        assertEquals(2, destinations.indexForSavedPage(BottomBarDestination.Setting.ordinal))
        assertEquals(0, destinations.indexForSavedPage(BottomBarDestination.SuperUser.ordinal))
        assertEquals(0, destinations.indexForSavedPage(BottomBarDestination.Module.ordinal))
    }

    @Test
    fun previewExposesBothManagementTabsAndPreservesSavedSelection() {
        val destinations = mainPagerDestinations(fullFeatured = false, preview = true)
        assertEquals(listOf(BottomBarDestination.Home, BottomBarDestination.SuperUser, BottomBarDestination.Module,
            BottomBarDestination.Files, BottomBarDestination.Setting), destinations)
        assertEquals(BottomBarDestination.Module.ordinal, destinations.indexForSavedPage(BottomBarDestination.Module.ordinal))
    }

    @Test
    fun shizukuHidesSuTabsEvenWithRootOrPreview() {
        assertEquals(
            mainPagerDestinations(fullFeatured = false),
            mainPagerDestinations(fullFeatured = true, preview = true, bridgeMode = true),
        )
    }

    @Test
    fun fullModePreservesSavedPageIndices() {
        val destinations = mainPagerDestinations(fullFeatured = true)
        BottomBarDestination.entries.forEach { destination ->
            assertEquals(destination, destinations[destinations.indexForSavedPage(destination.ordinal)])
        }
    }
}
