package com.pocketagent.ui.files

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketagent.data.local.SecurePrefs
import com.pocketagent.domain.model.GitStatusInfo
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

    /** URL remote `origin`; null = nieustawiony (wtedy pokazujemy pole konfiguracji). */
    private val _remoteUrl = MutableStateFlow<String?>(null)
    val remoteUrl: StateFlow<String?> = _remoteUrl.asStateFlow()

    fun load(projectId: String) {
        viewModelScope.launch {
            _error.value = null
            try {
                _gitStatus.value = gitRepository.status(projectId)
                _remoteUrl.value = gitRepository.getRemoteUrl(projectId)
            } catch (e: Exception) {
                _error.value = e.message ?: e.javaClass.simpleName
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

enum class FilesMessage { COMMITTED, PUSHED, NO_TOKEN, NO_REMOTE, REMOTE_SAVED }
