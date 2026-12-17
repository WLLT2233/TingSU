package me.weishu.kernelsu.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManagerUpdateTest {
    private val tag = "v0.0.4-018-06602637832c"

    @Test
    fun readsAndroidVersionCodeFromPublishedApk() {
        assertEquals(32824, managerApkVersionCode(tag, "TingSu_${tag}_32824-release.apk"))
    }

    @Test
    fun ignoresUnrelatedOrNonInstallableAssets() {
        for (name in listOf(
            "KernelSU_${tag}_32824-release.apk",
            "TingSu_${tag}_32824-debug.apk",
            "TingSu_${tag}_32824-release.apk.sha256",
            "TingSu_v0.0.3-016-0c1175f0318a_32824-release.apk",
            "TingSu_${tag}_99999999999-release.apk",
        )) {
            assertNull(name, managerApkVersionCode(tag, name))
        }
        assertNull(managerApkVersionCode("test/$tag", "TingSu_test/${tag}_32824-release.apk"))
    }
}
