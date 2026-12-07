package com.pocketagent.ui.chat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketagent.agent.AgentEvent
import com.pocketagent.agent.AgentLoop
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val agentLoop: AgentLoop,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val projectId: String = checkNotNull(savedStateHandle["projectId"])

    private val _messages = MutableStateFlow<List<UiMessage>>(emptyList())
    val messages: StateFlow<List<UiMessage>> = _messages.asStateFlow()

    private val _isStreaming = MutableStateFlow(false)
    val isStreaming: StateFlow<Boolean> = _isStreaming.asStateFlow()

    init {
        viewModelScope.launch {
            agentLoop.events.collect { event ->
                when (event) {
                    is AgentEvent.Token -> appendToken(event.text)
                    is AgentEvent.Started -> _isStreaming.value = true
                    is AgentEvent.Finished -> _isStreaming.value = false
                    is AgentEvent.ToolCall -> Unit // TODO: render tool-call
                }
            }
        }
    }

    fun send(text: String) {
        if (text.isBlank()) return
        _messages.value = _messages.value + UiMessage(role = "user", content = text)
        viewModelScope.launch {
            agentLoop.run(prompt = text, projectId = projectId, sessionId = "default")
        }
    }

    fun stop() {
        viewModelScope.launch { agentLoop.stop() }
    }

    private fun appendToken(token: String) {
        val current = _messages.value
        val last = current.lastOrNull()
        _messages.value = if (last != null && last.role == "assistant") {
            current.dropLast(1) + last.copy(content = last.content + token)
        } else {
            current + UiMessage(role = "assistant", content = token)
        }
    }
}

data class UiMessage(val role: String, val content: String)
