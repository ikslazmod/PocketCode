package com.pocketagent.data.repo

import android.content.Context
import com.pocketagent.data.local.dao.ProjectDao
import com.pocketagent.data.local.entity.ProjectEntity
import com.pocketagent.domain.model.Project
import com.pocketagent.domain.repo.ProjectRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import java.util.UUID
import javax.inject.Inject

class ProjectRepositoryImpl @Inject constructor(
    private val projectDao: ProjectDao,
    @ApplicationContext private val context: Context
) : ProjectRepository {

    override fun observeProjects(): Flow<List<Project>> =
        projectDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeProject(id: String): Flow<Project?> =
        projectDao.observeById(id).map { it?.toDomain() }

    override suspend fun getProject(id: String): Project? =
        projectDao.getById(id)?.toDomain()

    override suspend fun createProject(name: String): Project = createProjectWithDir(name)

    override suspend fun createProjectWithDir(name: String): Project {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val localPath = File(context.filesDir, "projects/$id").apply { mkdirs() }.absolutePath
        val entity = ProjectEntity(
            id = id,
            name = name,
            localPath = localPath,
            githubRepo = null,
            agentMd = null,
            createdAt = now,
            lastActiveAt = now
        )
        projectDao.insert(entity)
        return entity.toDomain()
    }

    override suspend fun createDemoProject(name: String): Project {
        val project = createProjectWithDir(name)
        val dir = File(project.localPath)
        File(dir, "README.md").writeText("# Demo Workspace\n\nProjekt demo PocketCode.\n")
        File(dir, "Main.kt").writeText("fun main() {\n    println(\"Hello from PocketCode\")\n}\n")
        File(dir, "build.gradle.kts").writeText("plugins { kotlin(\"jvm\") }\n")
        return project
    }

    override suspend fun renameProject(id: String, newName: String) {
        projectDao.rename(id, newName)
    }

    override suspend fun setGithubRepo(id: String, fullName: String?) {
        projectDao.getById(id)?.let { projectDao.update(it.copy(githubRepo = fullName)) }
    }

    override suspend fun deleteProject(id: String) {
        projectDao.getById(id)?.let {
            File(it.localPath).deleteRecursively()
            projectDao.delete(it)
        }
    }

    override suspend fun touchProject(id: String) {
        projectDao.touch(id, System.currentTimeMillis())
    }

    private fun ProjectEntity.toDomain() = Project(
        id = id,
        name = name,
        localPath = localPath,
        githubRepo = githubRepo,
        agentMd = agentMd,
        createdAt = createdAt,
        lastActiveAt = lastActiveAt
    )
}
