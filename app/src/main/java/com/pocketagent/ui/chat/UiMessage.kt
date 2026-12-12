package com.pocketagent.ui.chat

data class UiMessage(
    val id: String,
    val role: String,
    val content: String,
    val toolCalls: List<String> = emptyList()
)
