package me.weishu.kernelsu.ui.screen.home

import androidx.compose.runtime.Immutable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

@Immutable
data class PreviewModule(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String,
    val enabled: Boolean?,
)

internal fun parsePreviewModules(json: String): List<PreviewModule> =
    Json.parseToJsonElement(json).jsonArray.map { item ->
        val module = item.jsonObject
        fun value(key: String) = module[key] as? JsonPrimitive
        fun text(key: String) = value(key)?.contentOrNull.orEmpty()
        val id = text("id").also { require(it.isNotBlank()) }
        PreviewModule(
            id = id,
            name = text("name").ifBlank { id },
            version = text("version"),
            author = text("author"),
            description = text("description"),
            enabled = value("enabled")?.booleanOrNull,
        )
    }
