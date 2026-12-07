package com.pocketagent.domain.model

data class GitFileChange(
    val path: String,
    val status: String   // "added" | "modified" | "deleted" | "untracked"
)

data class GitStatusInfo(
    val changes: List<GitFileChange>,
    val branch: String
)
