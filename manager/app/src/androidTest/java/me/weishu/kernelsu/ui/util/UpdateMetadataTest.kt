package me.weishu.kernelsu.ui.util

import me.weishu.kernelsu.data.model.ManagerUpdateChannel
import me.weishu.kernelsu.data.model.ModuleUpdateInfo
import me.weishu.kernelsu.data.repository.parseModuleUpdate
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class UpdateMetadataTest {
    @Test
    fun resolvesRelativeModuleUrlsAndAcceptsStringVersionCodes() {
        val json = JSONObject("""{"version":"v3","versionCode":"3","zipUrl":" ../module.zip ","changelog":"notes.md"}""")
        val manifest = "https://example.com/latest/metadata/update.json".toHttpUrl()
        val update = parseModuleUpdate(json, manifest, 2)
        assertEquals("https://example.com/latest/module.zip", update.downloadUrl)
        assertEquals("https://example.com/latest/metadata/notes.md", update.changelog)
        assertEquals(3, update.versionCode)
        assertEquals(ModuleUpdateInfo.Empty, parseModuleUpdate(json, manifest, 3))
        assertThrows(IOException::class.java) {
            parseModuleUpdate(json.put("zipUrl", JSONObject.NULL), manifest, 2)
        }
    }

    @Test
    fun requiresAStableReleaseWithAnUploadedTingSuApk() {
        val tag = "v1.0.0-21-f894f9a9"
        val release = JSONObject(
            """{"tag_name":"$tag","body":"Release notes","assets":[
                {"name":"TingSu_${tag}_32824-debug.apk","state":"uploaded"},
                {"name":"TingSu_${tag}_32824-release.apk","state":"uploaded"}]}"""
        )
        val update = parseManagerRelease(release)
        assertEquals(tag, update.versionName)
        assertEquals(32824, update.versionCode)
        assertEquals("https://github.com/WLLT2233/TingSU/releases/tag/$tag", update.downloadUrl)
        assertEquals("Release notes", update.changelog)
        assertThrows(IOException::class.java) { parseManagerRelease(release.put("prerelease", true)) }
    }

    @Test
    fun selectsNewestUsableBetaByAndroidCodeAndPreservesItsReleasePage() {
        val older = betaRelease("v1.0.0-22-10aa2c8a", 32828, suffix = "release")
        val newer = betaRelease("v1.0.0-23-01234567", 32829)
        val draft = betaRelease("v1.0.0-24-01234567", 32830).put("draft", true)
        val incomplete = betaRelease("v1.0.0-25-01234567", 32831, state = "new")
        val stable = betaRelease("v1.0.0-26-01234567", 32832).put("prerelease", false)
        val noTestPrefix = betaRelease("v1.0.0-27-01234567", 32833)
            .put("tag_name", "v1.0.0-27-01234567")
        val malformed = JSONObject("""{"prerelease":true}""")
        val result = newestBetaRelease(JSONArray(listOf(older, draft, stable, newer, incomplete, malformed, noTestPrefix)))
        assertEquals("v1.0.0-23-01234567", result?.versionName)
        assertEquals(32829, result?.versionCode)
        assertEquals("https://github.com/WLLT2233/TingSU/releases/tag/test/v1.0.0-23-01234567", result?.downloadUrl)
        assertThrows(IOException::class.java) { parseManagerRelease(newer) }
        assertNull(newestBetaRelease(JSONArray(listOf(draft, stable, incomplete, malformed, noTestPrefix))))
    }

    @Test
    fun rejectsAmbiguousBetaDownloads() {
        val version = "v1.0.0-23-01234567"
        val release = betaRelease(version, 32829)
        release.getJSONArray("assets").put(
            JSONObject("""{"name":"TingSu_${version}_32829-release.apk","state":"uploaded"}""")
        )
        assertThrows(IOException::class.java) { parseManagerRelease(release, ManagerUpdateChannel.Beta) }
    }

    private fun betaRelease(version: String, code: Int, suffix: String = "beta", state: String = "uploaded") =
        JSONObject(
            """{"tag_name":"test/$version","prerelease":true,"assets":[
                {"name":"TingSu_${version}_$code-$suffix.apk","state":"$state"}]}"""
        )
}
