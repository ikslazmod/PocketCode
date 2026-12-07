package com.pocketagent.domain.model

/** Repozytorium z GitHub API (F-11): minimalne dane do listy i clone. */
data class GitHubRepo(
    val id: Long,
    val fullName: String,        // "owner/repo"
    val name: String,
    val cloneUrl: String,        // https://github.com/owner/repo.git
    val isPrivate: Boolean,
    val defaultBranch: String,
    val description: String?,
    val updatedAt: String        // ISO-8601 z API
)
