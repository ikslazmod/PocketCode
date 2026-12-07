package com.pocketagent.agent

import com.pocketagent.domain.model.LlmProvider
import com.pocketagent.domain.model.MessageRole
import com.pocketagent.domain.repo.ChatRepository
import com.pocketagent.domain.repo.ProjectRepository
import com.pocketagent.domain.repo.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

private fun JsonObjectBuilder.put(key: String, value: String) = put(key, JsonPrimitive(value))
private fun JsonObjectBuilder.put(key: String, value: Boolean) = put(key, JsonPrimitive(value))

/**
 * Pętla agenta (F-05): LLM → tool calls → wyniki narzędzi → LLM, max [MAX_ITERATIONS] iteracji.
 * Streamuje tokeny przez [events], a wszystkie wiadomości zapisuje do Room (F-21/F-24).
 * Na razie obsługiwany provider: Anthropic Messages API (SSE).
 */
@Singleton
class AgentLoop @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val projectRepository: ProjectRepository,
    private val chatRepository: ChatRepository,
    private val anthropicClient: AnthropicClient,
    private val tools: AgentTools,
    private val json: Json
) {
    // Singleton żyje całą aplikację — własny scope zamiast wstrzykiwanego @ApplicationScope
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _events = MutableSharedFlow<AgentEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<AgentEvent> = _events

    private var currentJob: Job? = null

    /** Startuje pętlę w tle; do UI służą [events]. */
    fun runAsync(prompt: String, projectId: String) {
        currentJob?.cancel()
        currentJob = appScope.launch { run(prompt, projectId) }
    }

    /** Anuluje bieżące generowanie (F-08). */
    suspend fun stop() {
        currentJob?.cancel()
        currentJob = null
    }

    suspend fun run(prompt: String, projectId: String) {
        val sessionId = chatRepository.getOrCreateSessionId(projectId)
        _events.emit(AgentEvent.Started(sessionId))
        try {
            val project = projectRepository.getProject(projectId)
            if (project == null) {
                _events.emit(AgentEvent.Error("Projekt nie istnieje: $projectId"))
                return
            }
            val provider = settingsRepository.observeSelectedProvider().first()
            val config = settingsRepository.getConfig(provider)
            if (config.apiKey.isBlank()) {
                _events.emit(AgentEvent.Error("Brak klucza API dla ${provider.displayName}. Dodaj go w Ustawieniach."))
                return
            }
            if (provider != LlmProvider.ANTHROPIC) {
                _events.emit(AgentEvent.Error("F-05: na razie obsługiwany jest tylko Anthropic (Messages API). Wybrany: ${provider.displayName}."))
                return
            }
            projectRepository.touchProject(projectId)

            val root = File(project.localPath)
            chatRepository.saveMessage(sessionId, MessageRole.USER, prompt)

            // Historia sesji z Room → format API
            val history = chatRepository.getMessages(sessionId).map { it.toApiMessage() }.toMutableList()

            var iterations = 0
            while (iterations < MAX_ITERATIONS) {
                iterations++
                val result = callLlm(config, project, history)
                if (result.error != null) {
                    _events.emit(AgentEvent.Error(result.error))
                    return
                }

                // Zapisz wiadomość asystenta (tekst + tool_use) do Room i historii
                val assistantText = result.text
                val toolCallsJson = if (result.toolUses.isEmpty()) null else json.encodeToString(
                    JsonArray(result.toolUses.map { tu ->
                        buildJsonObject {
                            put("type", "tool_use")
                            put("id", tu.id)
                            put("name", tu.name)
                            put("input", json.parseToJsonElement(tu.inputJson))
                        }
                    })
                )
                chatRepository.saveMessage(
                    sessionId,
                    MessageRole.ASSISTANT,
                    assistantText,
                    toolCalls = toolCallsJson,
                    tokensUsed = result.outputTokens
                )
                history.add(ApiMessage("assistant", assistantContent(assistantText, result.toolUses)))

                if (result.toolUses.isEmpty()) {
                    _events.emit(AgentEvent.Finished(sessionId))
                    return
                }

                // Wykonaj narzędzia i wyślij wyniki jako kolejną wiadomość "user"
                val toolResultBlocks = mutableListOf<JsonObject>()
                for (tu in result.toolUses) {
                    _events.emit(AgentEvent.ToolCall(tu.name, tu.inputJson.take(200)))
                    val toolResult = tools.execute(tu.name, tu.inputJson, root)
                    _events.emit(AgentEvent.ToolResult(tu.name, toolResult.text.take(200), toolResult.isError))
                    val block = buildJsonObject {
                        put("type", "tool_result")
                        put("tool_use_id", tu.id)
                        put("content", toolResult.text.take(TOOL_RESULT_MAX_CHARS))
                        put("is_error", toolResult.isError)
                    }
                    toolResultBlocks.add(block)
                    chatRepository.saveMessage(
                        sessionId,
                        MessageRole.TOOL,
                        toolResult.text.take(TOOL_RESULT_MAX_CHARS),
                        toolResults = json.encodeToString(JsonArray(listOf(block)))
                    )
                }
                history.add(ApiMessage("user", JsonArray(toolResultBlocks)))
            }
            _events.emit(AgentEvent.Error("Osiągnięto limit iteracji ($MAX_ITERATIONS). Przerwano."))
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) {
                _events.emit(AgentEvent.Finished(sessionId, cancelled = true))
                throw e
            }
            _events.emit(AgentEvent.Error("Błąd agenta: ${e.message ?: e.javaClass.simpleName}"))
        } finally {
            currentJob = null
        }
    }

    private data class ToolUse(val id: String, val name: String, val inputJson: String)

    private data class LlmResult(
        val text: String,
        val toolUses: List<ToolUse>,
        val outputTokens: Int,
        val error: String?
    )

    private suspend fun callLlm(
        config: com.pocketagent.domain.model.LlmConfig,
        project: com.pocketagent.domain.model.Project,
        history: List<ApiMessage>
    ): LlmResult {
        val request = MessagesRequest(
            model = config.model.ifBlank { config.provider.defaultModel },
            maxTokens = MAX_TOKENS,
            system = systemPrompt(project),
            messages = history,
            tools = tools.definitions()
        )
        val text = StringBuilder()
        val toolUses = mutableListOf<ToolUse>()
        var currentToolId: String? = null
        var currentToolName: String? = null
        val currentToolInput = StringBuilder()
        var outputTokens = 0
        var error: String? = null

        anthropicClient.stream(config, request).collect { event ->
            when (event) {
                is StreamEvent.TextDelta -> {
                    text.append(event.text)
                    _events.emit(AgentEvent.Token(event.text))
                }
                is StreamEvent.ToolUseStart -> {
                    currentToolId = event.id
                    currentToolName = event.name
                    currentToolInput.setLength(0)
                }
                is StreamEvent.ToolInputDelta -> currentToolInput.append(event.partialJson)
                is StreamEvent.BlockStop -> {
                    val id = currentToolId
                    val name = currentToolName
                    if (id != null && name != null) {
                        toolUses.add(ToolUse(id, name, currentToolInput.toString().ifEmpty { "{}" }))
                    }
                    currentToolId = null
                    currentToolName = null
                }
                is StreamEvent.Usage -> outputTokens = event.outputTokens
                is StreamEvent.Error -> error = event.message
                else -> Unit
            }
        }
        return LlmResult(text.toString(), toolUses, outputTokens, error)
    }

    private fun assistantContent(text: String, toolUses: List<ToolUse>): kotlinx.serialization.json.JsonElement {
        if (toolUses.isEmpty()) return JsonPrimitive(text)
        return buildJsonArray {
            if (text.isNotEmpty()) add(buildJsonObject {
                put("type", "text")
                put("text", text)
            })
            for (tu in toolUses) add(buildJsonObject {
                put("type", "tool_use")
                put("id", tu.id)
                put("name", tu.name)
                put("input", json.parseToJsonElement(tu.inputJson))
            })
        }
    }

    private fun systemPrompt(project: com.pocketagent.domain.model.Project): String {
        val sb = StringBuilder()
        sb.append("You are PocketCode, an on-device coding agent running inside an Android app. ")
        sb.append("The project working directory is: ${project.localPath}. ")
        sb.append("All file tools (read_file, write_file, list_dir, grep) resolve relative paths against this root; paths outside it are rejected. ")
        sb.append("Be concise, prefer editing files with the tools over dumping code, and answer in the user's language.\n")
        if (!project.agentMd.isNullOrBlank()) {
            sb.append("\n# AGENT.md (project instructions)\n${project.agentMd}\n")
        }
        return sb.toString()
    }

    /** Odbudowuje wiadomość API z zapisanego rekordu Room (F-24: historia sesji). */
    private fun com.pocketagent.domain.model.Message.toApiMessage(): ApiMessage = when (role) {
        MessageRole.USER -> ApiMessage("user", JsonPrimitive(content))
        MessageRole.TOOL -> {
            val blocks = toolResults?.let { tools.toolUseBlocks(it) } ?: listOf(
                buildJsonObject {
                    put("type", "tool_result")
                    put("tool_use_id", "unknown")
                    put("content", content)
                }
            )
            ApiMessage("user", JsonArray(blocks))
        }
        MessageRole.ASSISTANT -> {
            val uses = toolCalls?.let { tools.toolUseBlocks(it) }.orEmpty()
            if (uses.isEmpty()) ApiMessage("assistant", JsonPrimitive(content))
            else ApiMessage("assistant", JsonArray(buildList {
                if (content.isNotEmpty()) add(buildJsonObject {
                    put("type", "text")
                    put("text", content)
                })
                addAll(uses)
            }))
        }
    }

    companion object {
        const val MAX_ITERATIONS = 10
        const val MAX_TOKENS = 4096
        const val TOOL_RESULT_MAX_CHARS = 20_000
    }
}

sealed interface AgentEvent {
    data class Started(val sessionId: String) : AgentEvent
    data class Token(val text: String) : AgentEvent
    data class ToolCall(val name: String, val args: String) : AgentEvent
    data class ToolResult(val name: String, val summary: String, val isError: Boolean) : AgentEvent
    data class Error(val message: String) : AgentEvent
    data class Finished(val sessionId: String, val cancelled: Boolean = false) : AgentEvent
}
