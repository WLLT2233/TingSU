package me.weishu.kernelsu.ui.util

import me.weishu.kernelsu.data.model.ModuleUpdateInfo
import me.weishu.kernelsu.data.repository.parseModuleUpdate
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import org.junit.Assert.assertEquals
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
        val tag = "v0.0.4-018-06602637832c"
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
}
