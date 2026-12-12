package com.pocketagent.common

import java.io.File

/**
 * Wspólna walidacja ścieżek w sandboxie projektu.
 * Eliminuje duplikację logiki między [com.pocketagent.agent.AgentTools] a [com.pocketagent.data.repo.GitRepositoryImpl].
 */
object SandboxPath {

    /** Katalogi ignorowane przy skanowaniu plików i glob. */
    val IGNORED_DIRS: Set<String> = setOf(".git", "build", ".gradle", ".cxx")

    /**
     * Rozwiązuje ścieżkę względem roota projektu i odrzuca ucieczki z sandboxu.
     * Rzuca [IllegalArgumentException] gdy ścieżka jest pusta lub wychodzi poza root projektu.
     */
    fun resolve(root: File, path: String): File {
        if (path.isBlank()) throw IllegalArgumentException("Pusta ścieżka")
        val base = root.canonicalFile
        val candidate = File(path)
        val resolved = (if (candidate.isAbsolute) candidate else File(base, path)).canonicalFile
        if (resolved != base && !resolved.path.startsWith(base.path + File.separator)) {
            throw IllegalArgumentException("Ścieżka poza projektem: $path")
        }
        return resolved
    }
}
