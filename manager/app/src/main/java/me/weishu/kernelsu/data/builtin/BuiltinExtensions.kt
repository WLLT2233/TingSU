package me.weishu.kernelsu.data.builtin

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ui.util.execKsudOutput
import org.json.JSONObject

data class ZygiskStatus(
    val enabled: Boolean,
    val active: Boolean,
    val monitorRunning: Boolean,
    val runtimeReady: Boolean,
    val version: String,
    val zygotes: Map<String, String>,
    val standaloneProvider: String?,
    val externalProviders: List<String>,
    val modulesByAbi: Map<String, List<String>> = emptyMap(),
)

data class SuiStatus(
    val enabled: Boolean,
    val state: String,
    val reason: String,
    val installed: Boolean,
    val payloadVersion: String,
    val daemonHealthy: Boolean,
    val zygiskEnabled: Boolean,
    val rebootRequired: Boolean,
    val externalProviders: List<String>,
    val bridgeVerified: Boolean,
    val conflicts: List<String>,
)

internal enum class ZygiskDisplay { External, Off, Stopping, Starting, Running, Unverified }

internal fun ZygiskStatus.display(): ZygiskDisplay = when {
    externalProviders.isNotEmpty() || !standaloneProvider.isNullOrBlank() -> ZygiskDisplay.External
    !enabled -> if (monitorRunning) ZygiskDisplay.Stopping else ZygiskDisplay.Off
    active && monitorRunning && runtimeReady -> ZygiskDisplay.Running
    monitorRunning -> ZygiskDisplay.Starting
    else -> ZygiskDisplay.Unverified
}

internal enum class SuiDisplay { Running, Unverified, Pending, Disabled, NotInstalled, Error }

internal fun SuiStatus.display(): SuiDisplay = when {
    conflicts.isNotEmpty() || state == "error" || state == "unavailable" -> SuiDisplay.Error
    enabled && (rebootRequired || state == "enabled_pending_reboot") -> SuiDisplay.Pending
    enabled && installed && bridgeVerified -> SuiDisplay.Running
    state == "enabled" || state == "enabled_external_unverified" ->
        SuiDisplay.Unverified
    state == "disabled" -> if (installed) SuiDisplay.Disabled else SuiDisplay.NotInstalled
    else -> SuiDisplay.Unverified
}

object BuiltinExtensions {
    private fun run(args: String): String {
        val result = execKsudOutput(args, requireRoot = true)
        if (!result.isSuccess) {
            val error = result.err.joinToString("\n").trim()
            throw IllegalStateException(error.ifEmpty { "ksud $args failed" })
        }
        return result.out.joinToString("\n").trim()
    }

    private fun stringArray(obj: JSONObject, key: String): List<String> {
        val array = obj.optJSONArray(key) ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                array.optString(index).takeIf { it.isNotEmpty() }?.let(::add)
            }
        }
    }

    suspend fun zygiskStatus(): ZygiskStatus = withContext(Dispatchers.IO) {
        val json = JSONObject(run("zygisk status --json"))
        val zygotes = mutableMapOf<String, String>()
        json.optJSONArray("zygotes")?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                zygotes[item.optString("key")] = item.optString("state")
            }
        }
        val modules = buildMap {
            val reports = json.optJSONObject("modules_by_abi")
            for (abi in listOf("64", "32")) {
                val array = reports?.optJSONArray(abi) ?: continue
                put(abi, (0 until array.length()).mapNotNull { index ->
                    array.optJSONObject(index)?.optString("name")?.takeIf(String::isNotBlank)
                }.distinct().sorted())
            }
        }
        ZygiskStatus(
            enabled = json.getBoolean("enabled"),
            active = json.getBoolean("active"),
            monitorRunning = json.getBoolean("monitor_running"),
            runtimeReady = json.optBoolean("runtime_ready"),
            version = json.optString("version"),
            zygotes = zygotes,
            standaloneProvider = (json.opt("standalone_provider") as? String)?.trim()?.takeIf { it.isNotEmpty() },
            externalProviders = stringArray(json, "external_providers"),
            modulesByAbi = modules,
        )
    }

    suspend fun setZygisk(enabled: Boolean) = withContext(Dispatchers.IO) {
        run(if (enabled) "zygisk on" else "zygisk off")
        Unit
    }

    suspend fun rearmZygisk() = withContext(Dispatchers.IO) {
        run("zygisk rearm")
        Unit
    }

    suspend fun suiStatus(): SuiStatus = withContext(Dispatchers.IO) {
        val json = JSONObject(run("sui status --json"))
        val bridge = json.optJSONObject("manager_diagnostics")?.optJSONObject("bridge")
        SuiStatus(
            enabled = json.getBoolean("expectation"),
            state = json.getString("state"),
            reason = json.optString("reason"),
            installed = json.getBoolean("installed"),
            payloadVersion = json.optString("payload_version"),
            daemonHealthy = json.optBoolean("daemon_healthy"),
            zygiskEnabled = json.optBoolean("zygisk_enabled"),
            rebootRequired = json.optBoolean("reboot_required"),
            externalProviders = stringArray(json, "external_providers"),
            bridgeVerified = bridge?.optBoolean("root_binder_alive") == true &&
                bridge.optBoolean("shell_binder_alive"),
            conflicts = stringArray(json, "conflicts"),
        )
    }

    suspend fun setSui(enabled: Boolean) = withContext(Dispatchers.IO) {
        run(if (enabled) "sui enable" else "sui disable")
        Unit
    }

    suspend fun repairSui() = withContext(Dispatchers.IO) {
        run("sui repair")
        Unit
    }
}
