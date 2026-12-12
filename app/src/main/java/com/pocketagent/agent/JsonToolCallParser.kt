package com.pocketagent.agent

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * Wspólny helper do parsowania bloków `tool_use` / `tool_result`
 * (format historii wiadomości w Room, F-24).
 * Eliminuje duplikację logiki parsowania JSON między AgentLoop, AgentTools a ChatViewModel.
 */
class JsonToolCallParser(private val json: Json) {

    /** Deserializuje JSON tablicę do listy [JsonObject]. Zwraca pustą listę przy błędzie. */
    fun parse(jsonString: String): List<JsonObject> = try {
        json.parseToJsonElement(jsonString).jsonArray.map { it.jsonObject }
    } catch (_: Exception) { emptyList() }

    /** Wyciąga pole "name" jako string. */
    fun name(block: JsonObject): String = block["name"]?.jsonPrimitive?.content.orEmpty()

    /** Wyciąga pole "id" jako string. */
    fun id(block: JsonObject): String = block["id"]?.jsonPrimitive?.content.orEmpty()

    /** Wyciąga pole "tool_use_id" jako string. */
    fun toolUseId(block: JsonObject): String = block["tool_use_id"]?.jsonPrimitive?.content.orEmpty()

    /** Wyciąga pole "input" jako [JsonObject]. */
    fun input(block: JsonObject): JsonObject = block["input"] as? JsonObject ?: JsonObject(emptyMap())

    /** Wyciąga pole "content" jako string. */
    fun content(block: JsonObject): String =
        (block["content"] as? JsonPrimitive)?.content
            ?: block["content"]?.toString().orEmpty()

    /** Wyciąga pole "is_error" jako boolean. */
    fun isError(block: JsonObject): Boolean =
        (block["is_error"] as? JsonPrimitive)?.booleanOrNull ?: false
}
