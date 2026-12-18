package me.weishu.kernelsu.ui.util

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import me.weishu.kernelsu.data.model.ManagerUpdateChannel
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.util.module.LatestVersionInfo
import okhttp3.CacheControl
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

private const val RELEASES = "https://github.com/WLLT2233/TingSU/releases"
private const val API_RELEASES = "https://api.github.com/repos/WLLT2233/TingSU/releases"
private const val BETA_PREFIX = "test/"
private val managerTag = Regex("""v[0-9]+\.[0-9]+\.[0-9]+-[1-9][0-9]*-[0-9a-f]{4,40}""")

internal fun managerApkVersionCode(
    tag: String,
    fileName: String,
    channel: ManagerUpdateChannel = ManagerUpdateChannel.Release,
): Int? {
    if ((channel == ManagerUpdateChannel.Beta) != tag.startsWith(BETA_PREFIX)) return null
    val version = tag.removePrefix(BETA_PREFIX)
    val prefix = "TingSu_${version}_"
    if (!managerTag.matches(version) || !fileName.startsWith(prefix)) return null
    val suffix = when {
        channel == ManagerUpdateChannel.Beta && fileName.endsWith("-beta.apk") -> "-beta.apk"
        fileName.endsWith("-release.apk") -> "-release.apk" // Also used by older Beta builds.
        else -> return null
    }
    return fileName.removePrefix(prefix).removeSuffix(suffix)
        .takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' } }
        ?.toIntOrNull()?.takeIf { it > 0 }
}

internal fun parseManagerRelease(
    json: JSONObject,
    channel: ManagerUpdateChannel = ManagerUpdateChannel.Release,
): LatestVersionInfo {
    val tag = json.getString("tag_name")
    if (json.optBoolean("draft") || json.optBoolean("prerelease") != (channel == ManagerUpdateChannel.Beta)) {
        throw IOException("Expected a published TingSU ${channel.preferenceValue} release")
    }
    val assets = json.getJSONArray("assets")
    val code = (0 until assets.length()).mapNotNull { index ->
        val asset = assets.getJSONObject(index)
        if (asset.optString("state") != "uploaded") null
        else managerApkVersionCode(tag, asset.optString("name"), channel)
    }.singleOrNull() ?: throw IOException("Expected one TingSU release APK for $tag")

    return LatestVersionInfo(
        versionCode = code,
        versionName = tag.removePrefix(BETA_PREFIX),
        downloadUrl = "$RELEASES/tag/$tag",
        changelog = if (json.isNull("body")) "" else json.optString("body"),
    )
}

internal fun newestBetaRelease(releases: JSONArray): LatestVersionInfo? =
    (0 until releases.length()).mapNotNull { index ->
        val release = releases.optJSONObject(index) ?: return@mapNotNull null
        try {
            parseManagerRelease(release, ManagerUpdateChannel.Beta)
        } catch (_: IOException) {
            null
        } catch (_: JSONException) {
            null
        }
    }.maxByOrNull { it.versionCode }

private fun releaseRequest(url: String): Request = Request.Builder().url(url)
    .header("Accept", "application/vnd.github+json")
    .cacheControl(CacheControl.FORCE_NETWORK)
    .build()

private suspend fun checkBetaVersion(): LatestVersionInfo {
    var page = 1
    var newest = LatestVersionInfo()
    do {
        val request = releaseRequest("$API_RELEASES?per_page=100&page=${page++}")
        val (beta, hasNext) = ksuApp.updateHttpClient.newCall(request).readResponse { response ->
            newestBetaRelease(JSONArray(response.body.string())) to
                (response.headers("Link").any { it.contains("rel=\"next\"") })
        }
        if (beta != null && beta.versionCode > newest.versionCode) newest = beta
    } while (hasNext)
    return newest
}

internal suspend fun checkNewVersion(channel: ManagerUpdateChannel): LatestVersionInfo = try {
    withTimeoutOrNull(15_000) {
        when (channel) {
            ManagerUpdateChannel.Release -> {
                val request = releaseRequest("$API_RELEASES/latest")
                parseManagerRelease(ksuApp.updateHttpClient.newCall(request).readJson())
            }
            ManagerUpdateChannel.Beta -> checkBetaVersion()
        }
    } ?: LatestVersionInfo()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.w("ManagerUpdate", "Could not check for TingSU ${channel.preferenceValue} updates", e)
    LatestVersionInfo()
}
