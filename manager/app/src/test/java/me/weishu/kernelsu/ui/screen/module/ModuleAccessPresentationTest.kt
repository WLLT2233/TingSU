package me.weishu.kernelsu.ui.screen.module

import me.weishu.kernelsu.data.model.Module
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleAccessPresentationTest {
    @Test
    fun previewWithoutManagementKeepsTheFullModuleList() {
        val modules = listOf(Module(
            id = "demo", name = "Demo", author = "Example", version = "1", versionCode = 1,
            description = "Full metadata", enabled = true, update = false, remove = false,
            updateJson = "", hasWebUi = true, hasActionScript = false, metamodule = false,
            actionIconPath = null, webUiIconPath = null,
        ))
        val loaded = ModuleUiState(hasLoaded = true, modules = modules, moduleList = modules, searchResults = modules)
        val working = loaded.withAccess(preview = false, canManage = true)
        val preview = loaded.withAccess(preview = true, canManage = false)
        assertEquals(working.moduleList, preview.moduleList)
        assertEquals(working.searchResults, preview.searchResults)
        assertFalse(preview.installButtonVisible)
        assertTrue(working.installButtonVisible)
    }

    @Test
    fun failedReadDoesNotLookLikeAnEmptySuccessfulList() {
        val failed = ModuleUiState(loadFailed = true).withAccess(preview = true, canManage = true)
        val empty = ModuleUiState(hasLoaded = true).withAccess(preview = true, canManage = true)
        assertTrue(failed.loadFailed)
        assertFalse(failed.hasLoaded)
        assertFalse(failed.installButtonVisible)
        assertFalse(empty.loadFailed)
        assertTrue(empty.installButtonVisible)
    }

    @Test
    fun safeModeDoesNotEnablePreviewManagement() {
        val state = ModuleUiState(hasLoaded = true, isSafeMode = true).withAccess(preview = true, canManage = true)
        assertFalse(state.canManage)
        assertFalse(state.installButtonVisible)
    }
}
