package com.pocketagent.ui.files

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketagent.data.local.SecurePrefs
import com.pocketagent.domain.model.GitStatusInfo
import com.pocketagent.domain.model.PullOutcome
import com.pocketagent.domain.repo.GitRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FilesViewModel @Inject constructor(
    private val gitRepository: GitRepository,
    private val securePrefs: SecurePrefs
) : ViewModel() {

    private val _gitStatus = MutableStateFlow<GitStatusInfo?>(null)
    val gitStatus: StateFlow<GitStatusInfo?> = _gitStatus.asStateFlow()

    val commitMessage = MutableStateFlow("")
    val busy = MutableStateFlow(false)
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _messages = MutableSharedFlow<FilesMessage>(extraBufferCapacity = 1)
    val messages: SharedFlow<FilesMessage> = _messages.asSharedFlow()

    /** Otwarty edytor pliku; null = lista plików. */
    private val _editor = MutableStateFlow<FileEditorState?>(null)
    val editor: StateFlow<FileEditorState?> = _editor.asStateFlow()

    fun openFile(projectId: String, path: String) {
        viewModelScope.launch {
            _error.value = null
            busy.value = true
            try {
                _editor.value = FileEditorState(path, gitRepository.readProjectFile(projectId, path))
            } catch (e: Exception) {
                _error.value = e.message ?: e.javaClass.simpleName
            } finally {
                busy.value = false
            }
        }
    }

    fun onEditorContentChange(value: String) {
        _editor.value = _editor.value?.copy(content = value)
    }

    fun saveFile(projectId: String) {
        val current = _editor.value ?: return
        viewModelScope.launch {
            _error.value = null
            busy.value = true
            try {
                gitRepository.writeProjectFile(projectId, current.path, current.content)
                _messages.emit(FilesMessage.FILE_SAVED)
                load(projectId)
            } catch (e: Exception) {
                _error.value = e.message ?: e.javaClass.simpleName
            } finally {
                busy.value = false
            }
        }
    }

    fun closeFile() {
        _editor.value = null
    }

    suspend fun readProjectFileContent(projectId: String, path: String): String =
        gitRepository.readProjectFile(projectId, path)

    suspend fun saveFile(projectId: String, path: String, content: String) {
        gitRepository.writeProjectFile(projectId, path, content)
        _messages.emit(FilesMessage.FILE_SAVED)
    }

    /** URL remote `origin`; null = nieustawiony (wtedy pokazujemy pole konfiguracji). */
    private val _remoteUrl = MutableStateFlow<String?>(null)
    val remoteUrl: StateFlow<String?> = _remoteUrl.asStateFlow()

    fun load(projectId: String) {
        viewModelScope.launch {
            _error.value = null
            busy.value = true
            try {
                // Najpierw pobierz oba, potem ustaw — inaczej UI przez chwilę widzi
                // status bez remote i pokazuje formularz "brak remote" przy istniejącym configu.
                val newStatus = gitRepository.status(projectId)
                val newRemote = gitRepository.getRemoteUrl(projectId)
                _gitStatus.value = newStatus
                _remoteUrl.value = newRemote
            } catch (e: Exception) {
                _error.value = e.message ?: e.javaClass.simpleName
            } finally {
                busy.value = false
            }
        }
    }

    /** Odświeżenie: ponowny skan plików projektu + status git (np. po pullu albo edycji przez agenta). */
    fun refresh(projectId: String) = load(projectId)

    fun pull(projectId: String) {
        viewModelScope.launch {
            _error.value = null
            busy.value = true
            try {
                if (_remoteUrl.value.isNullOrBlank()) {
                    _messages.emit(FilesMessage.NO_REMOTE)
                    return@launch
                }
                // Token opcjonalny: publiczne repo pobierze się bez niego, prywatne pokaże błąd JGit.
                val token = securePrefs.getSecret(SecurePrefs.KEY_GITHUB_TOKEN)
                val outcome = gitRepository.pull(projectId, token)
                _messages.emit(
                    if (outcome == PullOutcome.UPDATED) FilesMessage.PULLED else FilesMessage.UP_TO_DATE
                )
                load(projectId)
            } catch (e: Exception) {
                _error.value = e.message ?: e.javaClass.simpleName
            } finally {
                busy.value = false
            }
        }
    }

    fun saveRemote(projectId: String, url: String) {
        viewModelScope.launch {
            _error.value = null
            busy.value = true
            try {
                gitRepository.setRemoteUrl(projectId, url.trim())
                _remoteUrl.value = gitRepository.getRemoteUrl(projectId)
                _messages.emit(FilesMessage.REMOTE_SAVED)
            } catch (e: Exception) {
                _error.value = e.message ?: e.javaClass.simpleName
            } finally {
                busy.value = false
            }
        }
    }

    fun commit(projectId: String) {
        viewModelScope.launch {
            _error.value = null
            busy.value = true
            try {
                gitRepository.commitAll(projectId, commitMessage.value)
                commitMessage.value = ""
                _messages.emit(FilesMessage.COMMITTED)
                load(projectId)
            } catch (e: Exception) {
                _error.value = e.message ?: e.javaClass.simpleName
            } finally {
                busy.value = false
            }
        }
    }

    fun commitAndPush(projectId: String) {
        viewModelScope.launch {
            _error.value = null
            busy.value = true
            try {
                val token = securePrefs.getSecret(SecurePrefs.KEY_GITHUB_TOKEN)
                if (token.isNullOrBlank()) {
                    _messages.emit(FilesMessage.NO_TOKEN)
                    return@launch
                }
                if (_remoteUrl.value.isNullOrBlank()) {
                    _messages.emit(FilesMessage.NO_REMOTE)
                    return@launch
                }
                gitRepository.commitAndPush(projectId, commitMessage.value, token, "x-access-token")
                commitMessage.value = ""
                _messages.emit(FilesMessage.PUSHED)
                load(projectId)
            } catch (e: Exception) {
                _error.value = e.message ?: e.javaClass.simpleName
            } finally {
                busy.value = false
            }
        }
    }
}

enum class FilesMessage { COMMITTED, PUSHED, NO_TOKEN, NO_REMOTE, REMOTE_SAVED, PULLED, UP_TO_DATE, FILE_SAVED }

data class FileEditorState(val path: String, val content: String)
