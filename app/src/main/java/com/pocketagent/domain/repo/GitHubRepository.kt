package com.pocketagent.domain.repo

import com.pocketagent.domain.model.GitHubRepo

/** GitHub REST API (F-11). Token (PAT) przechodzi wyłącznie do nagłówka Authorization. */
interface GitHubRepository {
    /** Repozytoria właściciela tokena, sortowane po aktualizacji. */
    suspend fun listRepos(): List<GitHubRepo>

    class NotAuthorized : Exception("Nieprawidłowy token GitHub")
    class ApiError(val code: Int) : Exception("GitHub API: HTTP $code")
}
