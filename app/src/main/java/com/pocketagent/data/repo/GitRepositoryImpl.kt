package com.pocketagent.data.repo

import com.pocketagent.data.git.GitClient
import com.pocketagent.data.local.dao.ProjectDao
import com.pocketagent.domain.model.GitFileChange
import com.pocketagent.domain.model.GitStatusInfo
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
        GitStatusInfo(changes, branch)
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
}
