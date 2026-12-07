package com.pocketagent.ui.files

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketagent.data.local.SecurePrefs
import com.pocketagent.domain.model.GitStatusInfo
import com.pocketagent.domain.repo.GitRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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

    fun load(projectId: String) {
        viewModelScope.launch {
            try {
                _gitStatus.value = gitRepository.status(projectId)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun commit(projectId: String) {
        viewModelScope.launch {
            busy.value = true
            try {
                gitRepository.commitAll(projectId, commitMessage.value)
                commitMessage.value = ""
                load(projectId)
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                busy.value = false
            }
        }
    }

    fun commitAndPush(projectId: String) {
        viewModelScope.launch {
            busy.value = true
            try {
                val token = securePrefs.getSecret(SecurePrefs.KEY_GITHUB_TOKEN)
                    ?: throw IllegalStateException("Brak tokena GitHub w ustawieniach")
                gitRepository.commitAndPush(projectId, commitMessage.value, token, "x-access-token")
                commitMessage.value = ""
                load(projectId)
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                busy.value = false
            }
        }
    }
}
