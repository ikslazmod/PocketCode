package com.pocketagent.domain.model

data class GitFileChange(
    val path: String,
    val status: String   // "added" | "modified" | "deleted" | "untracked"
)

data class GitStatusInfo(
    val changes: List<GitFileChange>,
    val branch: String,
    /** Pliki i katalogi projektu względem roota (katalogi z końcowym "/"), bez .git/build. */
    val files: List<String> = emptyList()
)

enum class PullOutcome { UPDATED, UP_TO_DATE }
