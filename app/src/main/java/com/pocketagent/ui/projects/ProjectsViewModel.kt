package com.pocketagent.ui.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketagent.data.local.SecurePrefs
import com.pocketagent.domain.model.GitHubRepo
import com.pocketagent.domain.model.Project
import com.pocketagent.domain.repo.GitHubRepository
import com.pocketagent.domain.repo.GitRepository
import com.pocketagent.domain.repo.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProjectsViewModel @Inject constructor(
    private val repository: ProjectRepository,
    private val gitRepository: GitRepository,
    private val gitHubRepository: GitHubRepository,
    private val securePrefs: SecurePrefs
) : ViewModel() {

    val projects: StateFlow<List<Project>> = repository.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _events = MutableSharedFlow<ProjectsEvent>()
    val events = _events.asSharedFlow()

    /** Stan listy repozytoriów GitHub w sheecie `new-project` (F-11). */
    sealed interface RepoListState {
        data object Idle : RepoListState
        data object Loading : RepoListState
        data class Loaded(val repos: List<GitHubRepo>) : RepoListState
        data class Error(val message: String) : RepoListState
    }

    private val _repoList = MutableStateFlow<RepoListState>(RepoListState.Idle)
    val repoList: StateFlow<RepoListState> = _repoList.asStateFlow()

    private val _cloning = MutableStateFlow(false)
    val cloning: StateFlow<Boolean> = _cloning.asStateFlow()

    fun createProject(name: String, onCreated: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            val project = repository.createProject(name.ifBlank { "Nowy projekt" })
            onCreated?.invoke(project.id) ?: _events.emit(ProjectsEvent.OpenProject(project.id))
        }
    }

    fun createDemoProject(onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val project = repository.createProject("Demo Workspace")
            // F-54: pliki demo w sandboxie projektu
            val dir = File(project.localPath)
            File(dir, "README.md").writeText("# Demo Workspace\n\nProjekt demo PocketCode.\n")
            File(dir, "Main.kt").writeText("fun main() {\n    println(\"Hello from PocketCode\")\n}\n")
            File(dir, "build.gradle.kts").writeText("plugins { kotlin(\"jvm\") }\n")
            onCreated(project.id)
        }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch { repository.deleteProject(id) }
    }

    fun loadRepos() {
        viewModelScope.launch {
            _repoList.value = RepoListState.Loading
            _repoList.value = try {
                RepoListState.Loaded(gitHubRepository.listRepos())
            } catch (e: Exception) {
                RepoListState.Error(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    fun cloneRepo(repo: GitHubRepo, onCreated: (String) -> Unit) {
        if (_cloning.value) return
        viewModelScope.launch {
            _cloning.value = true
            try {
                val token = securePrefs.getSecret(SecurePrefs.KEY_GITHUB_TOKEN)
                val projectId = gitRepository.cloneToNewProject(
                    url = repo.cloneUrl,
                    name = repo.name,
                    token = token,
                    githubFullName = repo.fullName
                )
                onCreated(projectId)
            } catch (e: Exception) {
                _repoList.value = RepoListState.Error(e.message ?: e.javaClass.simpleName)
            } finally {
                _cloning.value = false
            }
        }
    }

    fun resetRepoList() {
        _repoList.value = RepoListState.Idle
    }
}

sealed interface ProjectsEvent {
    data class OpenProject(val projectId: String) : ProjectsEvent
}
