package com.pocketagent.data.repo

import com.pocketagent.data.local.dao.MessageDao
import com.pocketagent.data.local.dao.SessionDao
import com.pocketagent.data.local.entity.MessageEntity
import com.pocketagent.data.local.entity.SessionEntity
import com.pocketagent.domain.model.Message
import com.pocketagent.domain.model.MessageRole
import com.pocketagent.domain.repo.ChatRepository
import com.pocketagent.domain.repo.Session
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

    override suspend fun sessionIdFor(projectId: String): String? {
        return sessionDao.getLatestByProject(projectId)?.id
    }

    override suspend fun getSessions(projectId: String): List<Session> {
        return sessionDao.getByProject(projectId).map { entity ->
            Session(entity.id, entity.projectId, entity.title, entity.createdAt)
        }
    }

    override suspend fun createSession(projectId: String, title: String): String {
        val id = UUID.randomUUID().toString()
        sessionDao.insert(
            SessionEntity(
                id = id,
                projectId = projectId,
                title = title,
                createdAt = System.currentTimeMillis()
            )
        )
        return id
    }

    override suspend fun deleteSession(sessionId: String) {
        messageDao.deleteBySession(sessionId)
        val session = sessionDao.getById(sessionId)
        if (session != null) {
            sessionDao.delete(session)
        }
    }

    override suspend fun getOrCreateSessionId(projectId: String): String {
        val existing = sessionDao.getLatestByProject(projectId)
        if (existing != null) return existing.id
        return createSession(projectId, "Sesja główna")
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
