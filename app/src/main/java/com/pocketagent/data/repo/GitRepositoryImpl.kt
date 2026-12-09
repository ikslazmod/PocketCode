package com.pocketagent.data.repo

import com.pocketagent.data.git.GitClient
import com.pocketagent.data.local.dao.ProjectDao
import com.pocketagent.domain.model.GitFileChange
import com.pocketagent.domain.model.GitStatusInfo
import com.pocketagent.domain.model.PullOutcome
import com.pocketagent.domain.repo.GitRepository
import com.pocketagent.domain.repo.ProjectRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class GitRepositoryImpl @Inject constructor(
    private val gitClient: GitClient,
    private val projectDao: ProjectDao,
    private val projectRepository: ProjectRepository
) : GitRepository {

    private suspend fun projectDir(projectId: String): File {
        val project = projectDao.getById(projectId)
            ?: throw IllegalArgumentException("Nie znaleziono projektu $projectId")
        return File(project.localPath)
    }

    override suspend fun status(projectId: String): GitStatusInfo = withContext(Dispatchers.IO) {
        val dir = projectDir(projectId)
        if (!gitClient.isRepo(dir)) {
            gitClient.init(dir)
        }
        val status = gitClient.status(dir)
        val changes = buildList {
            status.added.forEach { add(GitFileChange(it, "added")) }
            status.changed.forEach { add(GitFileChange(it, "modified")) }
            status.removed.forEach { add(GitFileChange(it, "deleted")) }
            status.untracked.forEach { add(GitFileChange(it, "untracked")) }
        }
        val branch = gitClient.open(dir).repository.branch ?: "main"
        GitStatusInfo(changes, branch, files = listProjectFiles(dir))
    }

    override suspend fun readProjectFile(projectId: String, path: String): String =
        withContext(Dispatchers.IO) {
            val file = projectFile(projectDir(projectId), path)
            if (!file.isFile) throw IllegalArgumentException("Brak pliku: $path")
            if (file.length() > MAX_EDITOR_BYTES) {
                throw IllegalArgumentException(
                    "Plik za duży na edytor (${file.length()} B, limit ${MAX_EDITOR_BYTES / 1024} KB): $path"
                )
            }
            file.readText()
        }

    override suspend fun writeProjectFile(projectId: String, path: String, content: String) =
        withContext(Dispatchers.IO) {
            val file = projectFile(projectDir(projectId), path)
            file.parentFile?.mkdirs()
            file.writeText(content)
        }

    /** Plik projektu z kontrolą sandboxu: canonical path musi zostać pod rootem projektu. */
    private fun projectFile(dir: File, path: String): File {
        val base = dir.canonicalFile
        val target = File(base, path).canonicalFile
        if (target != base && !target.path.startsWith(base.path + File.separator)) {
            throw IllegalArgumentException("Ścieżka poza projektem: $path")
        }
        return target
    }

    override suspend fun pull(projectId: String, token: String?): PullOutcome =
        withContext(Dispatchers.IO) {
            val dir = projectDir(projectId)
            if (!gitClient.isRepo(dir)) gitClient.init(dir)
            gitClient.pull(dir, token = token)
        }

    /** Rekurencyjna lista plików projektu (bez .git/build/.gradle/.cxx), limit 2000 pozycji. */
    private fun listProjectFiles(root: File): List<String> {
        val base = root.canonicalFile
        val out = mutableListOf<String>()
        fun walk(dir: File) {
            if (out.size >= MAX_FILE_ENTRIES) return
            val children = dir.listFiles()?.sortedBy { it.name.lowercase() } ?: return
            for (child in children) {
                if (out.size >= MAX_FILE_ENTRIES) return
                if (child.name in IGNORED_DIRS) continue
                val canonical = child.canonicalFile
                if (canonical != base && !canonical.path.startsWith(base.path + File.separator)) continue
                val relative = canonical.toRelativeString(base).replace(File.separatorChar, '/')
                if (child.isDirectory) {
                    out.add("$relative/")
                    walk(canonical)
                } else if (child.isFile) {
                    out.add(relative)
                }
            }
        }
        if (base.isDirectory) walk(base)
        return out
    }

    override suspend fun commitAll(projectId: String, message: String) = withContext(Dispatchers.IO) {
        val dir = projectDir(projectId)
        gitClient.init(dir)
        gitClient.addAll(dir)
        gitClient.commit(dir, message)
    }

    override suspend fun commitAndPush(
        projectId: String,
        message: String,
        token: String,
        username: String
    ) = withContext(Dispatchers.IO) {
        val dir = projectDir(projectId)
        gitClient.init(dir)
        gitClient.addAll(dir)
        gitClient.commit(dir, message)
        gitClient.push(dir, token = token, username = username)
    }

    override suspend fun cloneToNewProject(
        url: String,
        name: String,
        token: String?,
        githubFullName: String?
    ): String = withContext(Dispatchers.IO) {
        val project = projectRepository.createProject(name)
        val dest = File(project.localPath)
        dest.deleteRecursively()
        try {
            gitClient.clone(url, dest, token)
        } catch (e: Exception) {
            // nie zostawiaj "martwego" projektu po nieudanym clone
            projectRepository.deleteProject(project.id)
            throw e
        }
        if (githubFullName != null) {
            projectRepository.setGithubRepo(project.id, githubFullName)
        }
        project.id
    }

    override suspend fun getRemoteUrl(projectId: String): String? = withContext(Dispatchers.IO) {
        val dir = projectDir(projectId)
        if (!gitClient.isRepo(dir)) null
        else gitClient.getRemoteUrl(dir)
    }

    override suspend fun setRemoteUrl(projectId: String, url: String) = withContext(Dispatchers.IO) {
        val dir = projectDir(projectId)
        gitClient.init(dir)
        gitClient.setRemote(dir, "origin", url)
    }

    private companion object {
        val IGNORED_DIRS = setOf(".git", "build", ".gradle", ".cxx")
        const val MAX_FILE_ENTRIES = 2000
        const val MAX_EDITOR_BYTES = 1024L * 1024L
    }
}
