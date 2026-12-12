package com.pocketagent.domain.repo

import com.pocketagent.domain.model.GitStatusInfo
import com.pocketagent.domain.model.PullOutcome

interface GitRepository {
    suspend fun status(projectId: String): GitStatusInfo
    suspend fun commitAll(projectId: String, message: String)
    suspend fun commitAndPush(projectId: String, message: String, token: String, username: String)

    /** `git pull` (fetch + merge zdalnego brancha); token null = repo publiczne. */
    suspend fun pull(projectId: String, token: String?): PullOutcome
    suspend fun cloneToNewProject(
        url: String,
        name: String,
        token: String?,
        githubFullName: String? = null // zapisywane w Project.githubRepo (F-12)
    ): String // zwraca projectId

    /** Treść pliku projektu (sandbox względem roota; limit 1 MB na potrzeby edytora). */
    suspend fun readProjectFile(projectId: String, path: String): String

    /** Zapis treści pliku projektu (sandbox względem roota; katalogi tworzone w razie potrzeby). */
    suspend fun writeProjectFile(projectId: String, path: String, content: String)

    /** URL remote `origin` z .git/config projektu; null gdy nieustawiony. */
    suspend fun getRemoteUrl(projectId: String): String?
    suspend fun setRemoteUrl(projectId: String, url: String)
}
