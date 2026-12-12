package com.pocketagent.domain.repo

import kotlinx.coroutines.flow.SharedFlow

/**
 * Interfejs domenowy dla pętli agenta (F-05).
 * UI zależy od tego interfejsu, a nie od konkretnej implementacji [AgentLoop].
 */
interface AgentRunner {
    /** Strumień eventów pętli agenta dla UI. */
    val events: SharedFlow<AgentEvent>

    /** Startuje pętlę agenta w tle dla podanej sesji; do UI służą [AgentEvent] emitowane przez implementację. */
    fun runAsync(prompt: String, projectId: String, sessionId: String)

    /** Anuluje bieżące generowanie (F-08). */
    suspend fun stop()
}
