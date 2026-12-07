package com.pocketagent.data.repo

import com.pocketagent.data.local.dao.MessageDao
import com.pocketagent.data.local.dao.SessionDao
import com.pocketagent.data.local.entity.MessageEntity
import com.pocketagent.data.local.entity.SessionEntity
import com.pocketagent.domain.model.Message
import com.pocketagent.domain.model.MessageRole
import com.pocketagent.domain.repo.ChatRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepositoryImpl @Inject constructor(
    private val sessionDao: SessionDao,
    private val messageDao: MessageDao
) : ChatRepository {

    override fun sessionIdFor(projectId: String) = "session-$projectId"

    override suspend fun getOrCreateSessionId(projectId: String): String {
        val existing = sessionDao.getLatestByProject(projectId)
        if (existing != null) return existing.id
        val id = sessionIdFor(projectId)
        sessionDao.insert(
            SessionEntity(
                id = id,
                projectId = projectId,
                title = "Sesja główna",
                createdAt = System.currentTimeMillis()
            )
        )
        return id
    }

    override fun observeMessages(sessionId: String): Flow<List<Message>> =
        messageDao.observeBySession(sessionId).map { list -> list.map { it.toDomain() } }

    override suspend fun getMessages(sessionId: String): List<Message> =
        messageDao.getBySession(sessionId).map { it.toDomain() }

    override suspend fun saveMessage(
        sessionId: String,
        role: MessageRole,
        content: String,
        toolCalls: String?,
        toolResults: String?,
        tokensUsed: Int?
    ): Message {
        val entity = MessageEntity(
            id = UUID.randomUUID().toString(),
            sessionId = sessionId,
            role = role.name.lowercase(),
            content = content,
            toolCalls = toolCalls,
            toolResults = toolResults,
            tokensUsed = tokensUsed,
            createdAt = System.currentTimeMillis()
        )
        messageDao.insert(entity)
        return entity.toDomain()
    }

    private fun MessageEntity.toDomain() = Message(
        id = id,
        sessionId = sessionId,
        role = when (role) {
            "assistant" -> MessageRole.ASSISTANT
            "tool" -> MessageRole.TOOL
            else -> MessageRole.USER
        },
        content = content,
        toolCalls = toolCalls,
        toolResults = toolResults,
        tokensUsed = tokensUsed,
        createdAt = createdAt
    )
}
