package com.pocketagent.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,           // UUID
    val name: String,
    val localPath: String,                 // ścieżka sandboxu
    val githubRepo: String? = null,        // "owner/repo"
    val agentMd: String? = null,           // treść AGENT.md
    val createdAt: Long,
    val lastActiveAt: Long
)

@Entity(
    tableName = "sessions",
    foreignKeys = [ForeignKey(
        entity = ProjectEntity::class,
        parentColumns = ["id"],
        childColumns = ["projectId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("projectId")]
)
data class SessionEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val title: String,                     // auto-generowany z pierwszego promptu
    val createdAt: Long
)

@Entity(
    tableName = "messages",
    foreignKeys = [ForeignKey(
        entity = SessionEntity::class,
        parentColumns = ["id"],
        childColumns = ["sessionId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("sessionId")]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val role: String,                      // "user" | "assistant" | "tool"
    val content: String,                   // markdown
    val toolCalls: String? = null,         // JSON
    val toolResults: String? = null,       // JSON
    val tokensUsed: Int? = null,
    val createdAt: Long
)

@Entity(
    tableName = "memory_entries",          // local/memory/
    foreignKeys = [ForeignKey(
        entity = ProjectEntity::class,
        parentColumns = ["id"],
        childColumns = ["projectId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("projectId")]
)
data class MemoryEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val key: String,                       // nazwa pliku
    val content: String,
    val updatedAt: Long
)
