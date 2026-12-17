package me.weishu.kernelsu.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManagerUpdateTest {
    private val tag = "v1.0.0-21-06602637"

    @Test
    fun readsAndroidVersionCodeFromPublishedApk() {
        assertEquals(32824, managerApkVersionCode(tag, "TingSu_${tag}_32824-release.apk"))
    }

    @Test
    fun acceptsGitAbbreviationsOfDifferentLengthsWithoutAcceptingLegacySerialPadding() {
        val longerTag = "v1.0.1-22-066026378"
        assertEquals(32828, managerApkVersionCode(longerTag, "TingSu_${longerTag}_32828-release.apk"))
        val legacyTag = "v0.0.6-020-75c1d6f1133c"
        assertNull(managerApkVersionCode(legacyTag, "TingSu_${legacyTag}_32826-release.apk"))
        assertNull(managerApkVersionCode(tag, "TingSu_v1.0.0-021-06602637_32827-release.apk"))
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
