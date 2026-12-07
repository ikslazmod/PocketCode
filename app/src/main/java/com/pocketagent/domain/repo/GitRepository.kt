package com.pocketagent.domain.repo

import com.pocketagent.domain.model.GitStatusInfo

interface GitRepository {
    suspend fun status(projectId: String): GitStatusInfo
    suspend fun commitAll(projectId: String, message: String)
    suspend fun commitAndPush(projectId: String, message: String, token: String, username: String)
    suspend fun cloneToNewProject(url: String, name: String, token: String?): String // zwraca projectId
}
