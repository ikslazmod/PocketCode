package com.pocketagent.domain.model

data class Project(
    val id: String,
    val name: String,
    val localPath: String,
    val githubRepo: String?,
    val agentMd: String?,
    val createdAt: Long,
    val lastActiveAt: Long
) {
    companion object {
        const val DEFAULT_PROJECT_NAME = "Nowy projekt"
    }
}
