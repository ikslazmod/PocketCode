package com.pocketagent.domain.repo

import com.pocketagent.domain.model.Message
import com.pocketagent.domain.model.MessageRole
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    /** Identyfikator najnowszej sesji projektu (null jeśli brak sesji). */
    suspend fun sessionIdFor(projectId: String): String?

    /** Wszystkie sesje projektu (nowsze pierwsze). */
    suspend fun getSessions(projectId: String): List<Session>

    /** Tworzy nową sesję dla projektu i zwraca jej id. */
    suspend fun createSession(projectId: String, title: String): String

    /** Usuwa sesję i jej wiadomości. */
    suspend fun deleteSession(sessionId: String)

    /** Zwraca istniejącą sesję lub tworzy nową (wsteczna kompatybilność). */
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

data class Session(
    val id: String,
    val projectId: String,
    val title: String,
    val createdAt: Long
)
