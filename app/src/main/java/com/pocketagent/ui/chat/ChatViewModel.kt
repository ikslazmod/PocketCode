package com.pocketagent.ui.chat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketagent.agent.JsonToolCallParser
import com.pocketagent.domain.model.Message
import com.pocketagent.domain.repo.AgentEvent
import com.pocketagent.domain.repo.AgentRunner
import com.pocketagent.domain.model.MessageRole
import com.pocketagent.domain.repo.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val agentRunner: AgentRunner,
    private val chatRepository: ChatRepository,
    private val savedStateHandle: SavedStateHandle,
    private val json: Json
) : ViewModel() {

    val projectId: String = checkNotNull(savedStateHandle["projectId"])

    private val toolCallParser = JsonToolCallParser(json)

    /** Prompt startowy z ekranu głównego (pole nowego czatu), do wysłania raz. */
    private var pendingInitialPrompt: String? = savedStateHandle["prompt"]

    /** Ostatni prompt użytkownika — do ponownego wysłania (ponów zapytanie). */
    private var lastUserPrompt: String = ""
    private var sessionId: String = (savedStateHandle["sessionId"] as? String)?.takeIf { it.isNotEmpty() } ?: ""

    private val _messages = MutableStateFlow<List<UiMessage>>(emptyList())
    val messages: StateFlow<List<UiMessage>> = _messages.asStateFlow()

    /** Bieżąca (streamowana) odpowiedź asystenta — znika, gdy Room dostarczy finalną wersję. */
    private val _streaming = MutableStateFlow<UiMessage?>(null)
    val streaming: StateFlow<UiMessage?> = _streaming.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        viewModelScope.launch {
            // Jeśli trasa nie podała sesji, utwórz nową dla tego projektu.
            if (sessionId.isEmpty()) {
                sessionId = chatRepository.createSession(projectId, "Sesja")
                savedStateHandle["sessionId"] = sessionId
            }
            // Historia sesji z Room (F-24: wznawianie po restarcie aplikacji)
            chatRepository.observeMessages(sessionId).collect { list ->
                _messages.value = list.map { it.toUi() }
            }
        }
        viewModelScope.launch {
            agentRunner.events.collect { event ->
                when (event) {
                    is AgentEvent.Started -> {
                        _isRunning.value = true
                        _streaming.value = UiMessage(id = "streaming", role = "assistant", content = "")
                    }
                    is AgentEvent.Token -> {
                        _streaming.value = _streaming.value?.let { it.copy(content = it.content + event.text) }
                            ?: UiMessage(id = "streaming", role = "assistant", content = event.text)
                    }
                    is AgentEvent.ToolCall -> {
                        val cur = _streaming.value ?: UiMessage(id = "streaming", role = "assistant", content = "")
                        _streaming.value = cur.copy(toolCalls = cur.toolCalls + "» ${event.name}(${event.args})")
                    }
                    is AgentEvent.ToolResult -> {
                        val cur = _streaming.value ?: UiMessage(id = "streaming", role = "assistant", content = "")
                        val line = if (event.isError) "✗ ${event.name}: ${event.summary}" else "→ ${event.summary}"
                        _streaming.value = cur.copy(toolCalls = cur.toolCalls + line)
                    }
                    is AgentEvent.Error -> {
                        _error.value = event.message
                        _isRunning.value = false
                        _streaming.value = null
                    }
                    is AgentEvent.Finished -> {
                        _isRunning.value = false
                        _streaming.value = null
                    }
                }
            }
        }
        // Prompt z ekranu głównego wysyłamy dopiero po uruchomieniu kolektorów
        // powyżej (kolejność launchy na Main), żeby nie zgubić pierwszych eventów.
        viewModelScope.launch {
            consumeInitialPrompt()?.let { send(it) }
        }
    }

    fun send(text: String) {
        if (text.isBlank() || _isRunning.value || sessionId.isEmpty()) return
        lastUserPrompt = text
        agentRunner.runAsync(prompt = text, projectId = projectId, sessionId = sessionId)
    }

    /** Ponownie wysyła ostatni prompt użytkownika (ponów zapytanie). */
    fun resendLastUserPrompt() {
        if (lastUserPrompt.isNotBlank() && !_isRunning.value && sessionId.isNotEmpty()) {
            agentRunner.runAsync(prompt = lastUserPrompt, projectId = projectId, sessionId = sessionId)
        }
    }

    /**
     * Pobiera i czyści prompt startowy z pola nowego czatu na ekranie głównym.
     * Czyszczony też w [SavedStateHandle], żeby rotacja i odtworzenie procesu
     * nie wysłały go ponownie.
     */
    fun consumeInitialPrompt(): String? {
        val prompt = pendingInitialPrompt?.trim()?.takeIf { it.isNotEmpty() }
        pendingInitialPrompt = null
        savedStateHandle["prompt"] = null
        return prompt
    }

    fun stop() {
        viewModelScope.launch { agentRunner.stop() }
    }

    fun dismissError() {
        _error.value = null
    }

    private fun Message.toUi(): UiMessage = when (role) {
        MessageRole.USER -> UiMessage(id = id, role = "user", content = content)
        MessageRole.TOOL -> UiMessage(id = id, role = "tool", content = content)
        MessageRole.ASSISTANT -> UiMessage(
            id = id,
            role = "assistant",
            content = content,
            toolCalls = parseToolCallLabels(toolCalls)
        )
    }

    private fun parseToolCallLabels(toolCallsJson: String?): List<String> {
        if (toolCallsJson.isNullOrBlank()) return emptyList()
        return toolCallParser.parse(toolCallsJson).map { block: JsonObject ->
            "» ${toolCallParser.name(block)}"
        }
    }
}


