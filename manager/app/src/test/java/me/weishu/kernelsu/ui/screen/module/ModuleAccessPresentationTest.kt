package me.weishu.kernelsu.ui.screen.module

import me.weishu.kernelsu.data.model.Module
import me.weishu.kernelsu.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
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
        val working = loaded.withAccess(preview = false)
        val preview = loaded.copy(previewAccess = PreviewModuleAccess(R.string.module_backend_unavailable))
            .withAccess(preview = true)
        assertEquals(working.moduleList, preview.moduleList)
        assertEquals(working.searchResults, preview.searchResults)
        assertEquals(R.string.module_backend_unavailable, preview.installBlockedReason)
        assertNull(working.installBlockedReason)
    }

    @Test
    fun failedReadDoesNotLookLikeAnEmptySuccessfulList() {
        val allowed = ModuleUiState(previewAccess = PreviewModuleAccess(null))
        val failed = allowed.copy(loadFailed = true).withAccess(preview = true)
        val empty = allowed.copy(hasLoaded = true).withAccess(preview = true)
        assertTrue(failed.loadFailed)
        assertFalse(failed.hasLoaded)
        assertEquals(R.string.preview_modules_unavailable, failed.installBlockedReason)
        assertFalse(empty.loadFailed)
        assertNull(empty.installBlockedReason)
    }

    @Test
    fun safeModeDoesNotEnablePreviewManagement() {
        val state = ModuleUiState(hasLoaded = true, isSafeMode = true).withAccess(preview = true)
        assertFalse(state.canManage)
        assertEquals(R.string.safe_mode_module_disabled, state.installBlockedReason)
    }

    @Test
    fun pendingAndMissingRootHaveDifferentMessages() {
        val pending = ModuleUiState(hasLoaded = true).withAccess(preview = true)
        val denied = pending.copy(previewAccess = PreviewModuleAccess(R.string.module_root_permission_required))
            .withAccess(preview = true)
        assertEquals(R.string.module_access_pending, pending.installBlockedReason)
        assertEquals(R.string.module_root_permission_required, denied.installBlockedReason)
    }
}
