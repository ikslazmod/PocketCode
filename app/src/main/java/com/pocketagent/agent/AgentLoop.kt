package com.pocketagent.agent

import com.pocketagent.domain.model.MessageRole
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pętla agenta: LLM → tool calls → wynik → LLM (F-05).
 * Na razie stub — prawdziwa integracja z providerem LLM w Fazie 1.
 */
@Singleton
class AgentLoop @Inject constructor() {

    private val _events = MutableSharedFlow<AgentEvent>()
    val events: SharedFlow<AgentEvent> = _events

    suspend fun run(prompt: String, projectId: String, sessionId: String) {
        _events.emit(AgentEvent.Started(sessionId))
        // TODO(F-05): build context (messages + AGENT.md + skills) → LLM API (SSE) → tool calls
        _events.emit(AgentEvent.Token("Echo: $prompt"))
        _events.emit(AgentEvent.Finished(sessionId))
    }

    suspend fun stop() {
        // TODO(F-08): anulowanie generowania
    }
}

sealed interface AgentEvent {
    data class Started(val sessionId: String) : AgentEvent
    data class Token(val text: String) : AgentEvent
    data class ToolCall(val name: String, val args: String) : AgentEvent
    data class Finished(val sessionId: String) : AgentEvent
}
