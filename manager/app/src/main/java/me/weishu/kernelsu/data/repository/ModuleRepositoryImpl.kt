package me.weishu.kernelsu.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.data.model.Module
import me.weishu.kernelsu.data.model.ModuleUpdateInfo
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.util.listModules
import me.weishu.kernelsu.ui.util.module.sanitizeVersionString
import me.weishu.kernelsu.ui.util.readResponse
import okhttp3.CacheControl
import okhttp3.HttpUrl
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

class ModuleRepositoryImpl : ModuleRepository {

    override suspend fun getModules(): Result<List<Module>> = withContext(Dispatchers.IO) {
        runCatching {
            val result = listModules(requireSuccess = true)
            val array = JSONArray(result)
            (0 until array.length())
                .asSequence()
                .map { array.getJSONObject(it) }
                .map { obj ->
                    Module(
                        id = obj.getString("id"),
                        name = obj.optString("name"),
                        author = obj.optString("author", "Unknown"),
                        version = obj.optString("version", "Unknown"),
                        versionCode = obj.optInt("versionCode", 0),
                        description = obj.optString("description"),
                        enabled = obj.getBoolean("enabled"),
                        update = obj.optBoolean("update"),
                        remove = obj.getBoolean("remove"),
                        updateJson = obj.optString("updateJson"),
                        hasWebUi = obj.optBoolean("web"),
                        hasActionScript = obj.optBoolean("action"),
                        metamodule = (obj.optInt("metamodule") != 0) || obj.optBoolean("metamodule"),
                        actionIconPath = obj.optString("actionIcon").takeIf { it.isNotBlank() },
                        webUiIconPath = obj.optString("webuiIcon").takeIf { it.isNotBlank() },
                        banner = obj.optString("banner").takeIf { it.isNotBlank() },
                        preinit = obj.optString("preinit")
                    )
                }.toList()
        }
    }

    override suspend fun checkUpdate(module: Module): Result<ModuleUpdateInfo> = runCatching {
        if (module.updateJson.isBlank() || module.remove || module.update) {
            return@runCatching ModuleUpdateInfo.Empty
        }

        val request = Request.Builder().url(module.updateJson.trim())
            .cacheControl(CacheControl.Builder().noCache().build())
            .build()
        ksuApp.updateHttpClient.newCall(request).readResponse(timeoutMillis = 15_000) {
            parseModuleUpdate(JSONObject(it.body.string()), it.request.url, module.versionCode)
        }
    }.onFailure { if (it is CancellationException) throw it }
}

internal fun parseModuleUpdate(json: JSONObject, manifestUrl: HttpUrl, installedCode: Int): ModuleUpdateInfo {
    val versionCode = json.optString("versionCode").trim().toIntOrNull()
        ?: throw IOException("Missing or invalid module versionCode")
    if (versionCode <= installedCode) return ModuleUpdateInfo.Empty

    val zipUrl = json.optString("zipUrl").trim()
        .takeUnless { it.isBlank() || json.isNull("zipUrl") }
        ?.let { manifestUrl.resolve(it) }
        ?: throw IOException("Missing or invalid module ZIP URL")
    val version = sanitizeVersionString(json.optString("version").trim())
    val rawChangelog = if (json.isNull("changelog")) "" else json.optString("changelog").trim()
    val changelog = when {
        rawChangelog.isEmpty() || rawChangelog.startsWith("#") && '@' in rawChangelog -> rawChangelog
        else -> manifestUrl.resolve(rawChangelog)?.toString().orEmpty()
    }
    return ModuleUpdateInfo(zipUrl.toString(), version, changelog, versionCode)
}
