package me.weishu.kernelsu.ui.util

import android.util.Log
import kotlinx.coroutines.CancellationException
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.util.module.LatestVersionInfo
import okhttp3.CacheControl
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

private const val RELEASES = "https://github.com/WLLT2233/TingSU/releases"
private const val LATEST = "https://api.github.com/repos/WLLT2233/TingSU/releases/latest"
private val managerTag = Regex("""v[0-9]+\.[0-9]+\.[0-9]+-[1-9][0-9]*-[0-9a-f]{4,40}""")

internal fun managerApkVersionCode(tag: String, fileName: String): Int? {
    if (!managerTag.matches(tag) || !fileName.startsWith("TingSu_${tag}_") ||
        !fileName.endsWith("-release.apk")
    ) return null
    return fileName.removePrefix("TingSu_${tag}_").removeSuffix("-release.apk")
        .takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' } }
        ?.toIntOrNull()?.takeIf { it > 0 }
}

internal fun parseManagerRelease(json: JSONObject): LatestVersionInfo {
    val tag = json.getString("tag_name")
    if (json.optBoolean("draft") || json.optBoolean("prerelease")) {
        throw IOException("Expected a stable TingSU release")
    }
    val assets = json.getJSONArray("assets")
    val code = (0 until assets.length()).mapNotNull { index ->
        val asset = assets.getJSONObject(index)
        if (asset.optString("state") != "uploaded") null
        else managerApkVersionCode(tag, asset.optString("name"))
    }.singleOrNull() ?: throw IOException("Expected one TingSU release APK for $tag")

    return LatestVersionInfo(
        versionCode = code,
        versionName = tag,
        downloadUrl = "$RELEASES/tag/$tag",
        changelog = if (json.isNull("body")) "" else json.optString("body"),
    )
}

internal suspend fun checkNewVersion(): LatestVersionInfo = try {
    val request = Request.Builder().url(LATEST)
        .header("Accept", "application/vnd.github+json")
        .cacheControl(CacheControl.FORCE_NETWORK)
        .build()
    parseManagerRelease(ksuApp.updateHttpClient.newCall(request).readJson(timeoutMillis = 15_000))
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.w("ManagerUpdate", "Could not check for a TingSU release", e)
    LatestVersionInfo()
}
