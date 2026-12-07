package com.pocketagent.domain.repo

import com.pocketagent.domain.model.Message
import com.pocketagent.domain.model.MessageRole
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    /** Deterministyczny identyfikator sesji głównej projektu (F-24: wznawianie po restarcie). */
    fun sessionIdFor(projectId: String): String

    /** Tworzy sesję dla projektu, jeśli nie istnieje; zwraca jej id. */
    suspend fun getOrCreateSessionId(projectId: String): String

    fun observeMessages(sessionId: String): Flow<List<Message>>

    suspend fun getMessages(sessionId: String): List<Message>

    suspend fun saveMessage(
        sessionId: String,
        role: MessageRole,
        content: String,
        toolCalls: String? = null,
        toolResults: String? = null,
        tokensUsed: Int? = null
    ): Message
}
