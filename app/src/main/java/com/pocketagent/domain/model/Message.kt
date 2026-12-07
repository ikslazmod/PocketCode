package com.pocketagent.domain.model

enum class MessageRole { USER, ASSISTANT, TOOL }

data class Message(
    val id: String,
    val sessionId: String,
    val role: MessageRole,
    val content: String,
    val toolCalls: String? = null,
    val toolResults: String? = null,
    val tokensUsed: Int? = null,
    val createdAt: Long
)
