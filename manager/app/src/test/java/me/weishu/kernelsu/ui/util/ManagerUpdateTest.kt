package me.weishu.kernelsu.ui.util

import me.weishu.kernelsu.data.model.ManagerUpdateChannel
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

    @Test
    fun keepsBetaAndReleaseTagsSeparateAndAcceptsOlderSignedBetaFilename() {
        val beta = ManagerUpdateChannel.Beta
        val legacy = "v1.0.0-22-10aa2c8a"
        val version = "v1.0.0-23-01234567"
        val betaApk = "TingSu_${version}_32829-beta.apk"
        assertEquals(32829, managerApkVersionCode("test/$version", betaApk, beta))
        assertEquals(32828, managerApkVersionCode("test/$legacy", "TingSu_${legacy}_32828-release.apk", beta))
        assertNull(managerApkVersionCode("test/$version", betaApk))
        assertNull(managerApkVersionCode(version, betaApk))
        assertNull(managerApkVersionCode(version, betaApk, beta))
        assertNull(managerApkVersionCode("test/$version", "$betaApk.sha256", beta))
    }

    @Test
    fun defaultsToReleaseWithoutAnExplicitBetaPreference() {
        assertEquals(ManagerUpdateChannel.Release, ManagerUpdateChannel.fromPreference(null))
        assertEquals(ManagerUpdateChannel.Release, ManagerUpdateChannel.fromPreference("unknown"))
        assertEquals(ManagerUpdateChannel.Beta, ManagerUpdateChannel.fromPreference("beta"))
        assertEquals(ManagerUpdateChannel.Beta, ManagerUpdateChannel.fromPreference(null, ManagerUpdateChannel.Beta))
        assertEquals(ManagerUpdateChannel.Release, ManagerUpdateChannel.fromPreference("release", ManagerUpdateChannel.Beta))
    }

    @Test
    fun downloadsOnlyTheExactVerifiedAssetFromTheOfficialRelease() {
        val betaTag = "test/v1.0.0-24-c5cc7f55"
        val name = "TingSu_v1.0.0-24-c5cc7f55_32832-beta.apk"
        val url = "https://github.com/WLLT2233/TingSU/releases/download/$betaTag/$name"
        val hash = "a".repeat(64)
        val apk = requireNotNull(managerApkAsset(betaTag, name, url, 100, "sha256:$hash"))
        assertEquals(url, apk.url)
        assertEquals(100L, apk.expected.size)
        assertEquals(hash, apk.expected.sha256)
        assertEquals(ManagerUpdateChannel.RELEASE_PACKAGE, apk.packageName)
        assertNull(managerApkAsset(betaTag, name, url.replace("WLLT2233", "someone-else"), 100, "sha256:$hash"))
        assertNull(managerApkAsset(betaTag, name, "$url?mirror=1", 100, "sha256:$hash"))
        assertNull(managerApkAsset(betaTag, name, url, 0, "sha256:$hash"))
        assertNull(managerApkAsset(betaTag, name, url, 100, hash))
    }

    @Test
    fun onlyPublishedBeta26UsesTheSeparatePackage() {
        for ((version, expectedPackage) in listOf(
            "v1.0.0-25-6f5380c2" to "ft.ting",
            "v1.0.0-26-400c97a5" to "ft.ting.su",
            "v1.0.0-26-abcdef12" to "ft.ting",
            "v1.0.0-27-abcdef12" to "ft.ting",
        )) {
            val tag = "test/$version"
            val name = "TingSu_${version}_32836-beta.apk"
            val url = "https://github.com/WLLT2233/TingSU/releases/download/$tag/$name"
            val apk = requireNotNull(managerApkAsset(tag, name, url, 100, "sha256:${"a".repeat(64)}"))
            assertEquals(version, expectedPackage, apk.packageName)
        }
    }
}
