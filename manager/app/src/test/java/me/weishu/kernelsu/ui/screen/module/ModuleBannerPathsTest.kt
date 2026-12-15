package me.weishu.kernelsu.ui.screen.module

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleBannerPathsTest {
    @Test fun acceptsRelativeOrOwnedAbsoluteImage() {
        assertEquals(listOf("/data/adb/modules/sample/assets/a.png", "/data/adb/modules_update/sample/assets/a.png"),
            moduleBannerPaths("sample", "./assets/a.png"))
        assertEquals(listOf("/data/adb/modules_update/sample/Cover.webp"),
            moduleBannerPaths("sample", "/data/adb/modules_update/sample/Cover.webp"))
    }

    @Test fun rejectsUnownedAndNonImagePaths() {
        listOf("../other/path.png", "/data/adb/modules/sample_backup/photo.png", "/data/local/image.png",
            "https://example.test/cover.png", "assets/../../photo.png", "a\u0000.png", "script.sh", "x\\a.png")
            .forEach { assertTrue(it, moduleBannerPaths("sample", it).isEmpty()) }
        assertTrue(moduleBannerPaths("../other", "cover.png").isEmpty())
    }
}
