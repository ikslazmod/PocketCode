package com.pocketagent.ui.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketagent.domain.model.Project
import com.pocketagent.domain.repo.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProjectsViewModel @Inject constructor(
    private val repository: ProjectRepository
) : ViewModel() {

    val projects: StateFlow<List<Project>> = repository.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _events = MutableSharedFlow<ProjectsEvent>()
    val events = _events.asSharedFlow()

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
}

sealed interface ProjectsEvent {
    data class OpenProject(val projectId: String) : ProjectsEvent
}
