package com.pocketagent.agent

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * DTOs dla Anthropic Messages API (F-05).
 * `content` wiadomości to JsonElement, bo może być stringiem (plain) albo
 * tablicą bloków (text / tool_use / tool_result).
 */
@Serializable
data class MessagesRequest(
    val model: String,
    @SerialName("max_tokens") val maxTokens: Int,
    val messages: List<ApiMessage>,
    val system: String? = null,
    val tools: List<ApiTool>? = null,
    val stream: Boolean = true
)

@Serializable
data class ApiMessage(val role: String, val content: JsonElement)

@Serializable
data class ApiTool(
    val name: String,
    val description: String,
    @SerialName("input_schema") val inputSchema: JsonElement
)

/** Zdarzenia strumienia SSE (Server-Sent Events) z /v1/messages. */
sealed interface StreamEvent {
    data object MessageStart : StreamEvent
    data class TextDelta(val text: String) : StreamEvent
    data class ToolUseStart(val id: String, val name: String) : StreamEvent
    data class ToolInputDelta(val partialJson: String) : StreamEvent
    data object BlockStop : StreamEvent
    data class Usage(val inputTokens: Int, val outputTokens: Int) : StreamEvent
    data object MessageStop : StreamEvent
    data class Error(val message: String) : StreamEvent
}
