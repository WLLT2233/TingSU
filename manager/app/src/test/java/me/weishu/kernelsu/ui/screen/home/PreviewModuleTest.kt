package me.weishu.kernelsu.ui.screen.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewModuleTest {
    @Test
    fun readsInstalledModuleMetadataWithoutActionFields() {
        val modules = parsePreviewModules(
            """[{"id":"example","name":"Example","version":"1.2","author":"Alice",
                "description":"Description","enabled":true,"hasActionScript":true,"hasWebUi":true},
                {"id":"other","enabled":"false"}]"""
        )
        assertEquals(PreviewModule("example", "Example", "1.2", "Alice", "Description", true), modules[0])
        assertEquals(PreviewModule("other", "other", "", "", "", false), modules[1])
    }

    @Test
    fun distinguishesUnknownEmptyAndInvalidData() {
        assertNull(parsePreviewModules("""[{"id":"example"}]""").single().enabled)
        assertTrue(parsePreviewModules("[]").isEmpty())
        assertTrue(runCatching { parsePreviewModules("") }.isFailure)
        assertTrue(runCatching { parsePreviewModules("[{}]") }.isFailure)
    }
}
