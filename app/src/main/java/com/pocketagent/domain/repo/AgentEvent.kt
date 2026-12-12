package com.pocketagent.domain.repo

/**
 * Kontrakt eventów pętli agenta dla UI (F-05).
 * Zdefiniowane w domenie, aby warstwa ui mogła na nie zależeć bez importu z agent/.
 */
sealed interface AgentEvent {
    data class Started(val sessionId: String) : AgentEvent
    data class Token(val text: String) : AgentEvent
    data class ToolCall(val name: String, val args: String) : AgentEvent
    data class ToolResult(val name: String, val summary: String, val isError: Boolean) : AgentEvent
    data class Error(val message: String) : AgentEvent
    data class Finished(val sessionId: String, val cancelled: Boolean = false) : AgentEvent
}
