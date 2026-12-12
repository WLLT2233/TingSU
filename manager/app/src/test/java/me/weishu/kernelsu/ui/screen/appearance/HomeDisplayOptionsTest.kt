package me.weishu.kernelsu.ui.screen.appearance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDisplayOptionsTest {
    @Test
    fun legacyFullStatusMigratesWithoutChangingAppearance() {
        assertEquals(HomeDisplayItem.entries.toSet(), readHomeDisplay(null, completeStatus = true))
        val compact = readHomeDisplay(null, completeStatus = false)
        assertTrue(HomeDisplayItem.ManagerVersion in compact)
        assertTrue(HomeDisplayItem.ModuleCount in compact)
        assertFalse(HomeDisplayItem.Fingerprint in compact)
        assertFalse(HomeDisplayItem.SELinux in compact)
        assertFalse(HomeDisplayItem.Seccomp in compact)
    }

    @Test
    fun explicitSelectionOverridesLegacySwitchIncludingEmptySelection() {
        val selection = setOf(HomeDisplayItem.Fingerprint, HomeDisplayItem.SELinux)
        assertEquals(selection, readHomeDisplay(selection.mapTo(mutableSetOf()) { it.key }, completeStatus = false))
        assertTrue(readHomeDisplay(emptySet(), completeStatus = true).isEmpty())
        assertTrue(readHomeDisplay(setOf("future_item"), completeStatus = true).isEmpty())
    }

    @Test
    fun disabledRowsLeaveNoEmptyGroups() {
        assertTrue(homeInfoGroupsShown(emptySet()).isEmpty())
        val selection = setOf(HomeDisplayItem.Seccomp, HomeDisplayItem.SELinux, HomeDisplayItem.ModuleCount)
        assertEquals(listOf(listOf(HomeDisplayItem.SELinux, HomeDisplayItem.Seccomp)), homeInfoGroupsShown(selection))
    }
}
