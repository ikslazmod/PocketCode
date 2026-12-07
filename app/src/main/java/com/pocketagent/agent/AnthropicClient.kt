package com.pocketagent.agent

import com.pocketagent.domain.model.LlmConfig
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Strumieniowy klient Anthropic Messages API (SSE) na OkHttp (F-05).
 * Read timeout = 0 (brak limitu) bo stream może długo "milczeć" między eventami.
 * Anulowanie kolektora zamyka flow, a finally anuluje wywołanie HTTP (F-08).
 */
@Singleton
class AnthropicClient @Inject constructor(
    private val httpClient: OkHttpClient,
    private val json: Json
) {
    fun stream(config: LlmConfig, request: MessagesRequest): Flow<StreamEvent> = callbackFlow {
        val payload = json.encodeToString(request)
        val httpRequest = Request.Builder()
            .url("${config.baseUrl.trimEnd('/')}/v1/messages")
            .header("x-api-key", config.apiKey)
            .header("anthropic-version", "2023-06-01")
            .header("content-type", "application/json")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()
        val call = httpClient.newCall(httpRequest)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = try { response.body?.string().orEmpty() } catch (_: Exception) { "" }
                    trySend(StreamEvent.Error("HTTP ${response.code}: ${errBody.take(500)}"))
                    return@use
                }
                val body = response.body
                if (body == null) {
                    trySend(StreamEvent.Error("Pusta odpowiedź HTTP ${response.code}"))
                    return@use
                }
                val reader = body.byteStream().bufferedReader(Charsets.UTF_8)
                var eventType = ""
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) continue
                    when {
                        line.startsWith("event:") -> eventType = line.removePrefix("event:").trim()
                        line.startsWith("data:") -> {
                            val data = line.removePrefix("data:").trim()
                            if (data.isNotEmpty()) parseEvent(eventType, data)?.let { trySend(it) }
                        }
                    }
                }
            }
        } catch (e: IOException) {
            // Anulowanie (stop) też przychodzi jako IOException — nie raportujemy tego jako błąd.
            if (currentCoroutineContext().isActive) {
                trySend(StreamEvent.Error("Błąd sieci: ${e.message ?: e.javaClass.simpleName}"))
            }
        } catch (e: Exception) {
            if (currentCoroutineContext().isActive) {
                trySend(StreamEvent.Error("Błąd klienta: ${e.message ?: e.javaClass.simpleName}"))
            }
        } finally {
            call.cancel()
            close()
        }
    }

    private fun parseEvent(eventType: String, data: String): StreamEvent? {
        val root = try {
            json.parseToJsonElement(data).jsonObject
        } catch (_: Exception) {
            return null
        }
        return when (eventType) {
            "message_start" -> StreamEvent.MessageStart
            "content_block_start" -> {
                val block = root["content_block"]?.jsonObject
                if (block?.get("type")?.jsonPrimitive?.content == "tool_use") {
                    StreamEvent.ToolUseStart(
                        id = block["id"]?.jsonPrimitive?.content.orEmpty(),
                        name = block["name"]?.jsonPrimitive?.content.orEmpty()
                    )
                } else null
            }
            "content_block_delta" -> {
                val delta = root["delta"]?.jsonObject ?: return null
                when (delta["type"]?.jsonPrimitive?.content) {
                    "text_delta" -> StreamEvent.TextDelta(delta["text"]?.jsonPrimitive?.content.orEmpty())
                    "input_json_delta" -> StreamEvent.ToolInputDelta(delta["partial_json"]?.jsonPrimitive?.content.orEmpty())
                    else -> null
                }
            }
            "content_block_stop" -> StreamEvent.BlockStop
            "message_delta" -> {
                val usage = root["usage"]?.jsonObject
                StreamEvent.Usage(
                    inputTokens = usage?.get("input_tokens")?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
                    outputTokens = usage?.get("output_tokens")?.jsonPrimitive?.content?.toIntOrNull() ?: 0
                )
            }
            "message_stop" -> StreamEvent.MessageStop
            "error" -> StreamEvent.Error(root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content ?: data.take(300))
            else -> null // ping i inne
        }
    }
}
