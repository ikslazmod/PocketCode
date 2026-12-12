package com.pocketagent.domain.repo

import com.pocketagent.domain.model.Project
import kotlinx.coroutines.flow.Flow

interface ProjectRepository {
    fun observeProjects(): Flow<List<Project>>
    fun observeProject(id: String): Flow<Project?>
    suspend fun getProject(id: String): Project?
    suspend fun createProject(name: String): Project
    suspend fun createProjectWithDir(name: String): Project
    suspend fun createDemoProject(name: String): Project
    suspend fun renameProject(id: String, newName: String)
    suspend fun setGithubRepo(id: String, fullName: String?)
    suspend fun deleteProject(id: String)
    suspend fun touchProject(id: String)
}
