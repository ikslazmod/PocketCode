package com.pocketagent.agent

import com.pocketagent.domain.model.MessageRole
import com.pocketagent.domain.repo.ChatRepository
import com.pocketagent.domain.repo.ProjectRepository
import com.pocketagent.domain.repo.SettingsRepository
import io.github.sadami3066.sora.sdk.agent.Agent
import io.github.sadami3066.sora.sdk.agent.AgentEvent as SdkAgentEvent
import io.github.sadami3066.sora.sdk.agent.AgentInitialState
import io.github.sadami3066.sora.sdk.agent.AgentMessage
import io.github.sadami3066.sora.sdk.agent.AgentOptions
import io.github.sadami3066.sora.sdk.agent.AgentTurnDecision
import io.github.sadami3066.sora.sdk.agent.StandardAgentMessage
import io.github.sadami3066.sora.sdk.agent.ToolExecutionMode
import io.github.sadami3066.sora.sdk.ai.AssistantMessage
import io.github.sadami3066.sora.sdk.ai.Content
import io.github.sadami3066.sora.sdk.ai.Message as SdkMessage
import io.github.sadami3066.sora.sdk.ai.Model
import io.github.sadami3066.sora.sdk.ai.PlainTextContent
import io.github.sadami3066.sora.sdk.ai.StopReason
import io.github.sadami3066.sora.sdk.ai.TextContent
import io.github.sadami3066.sora.sdk.ai.TextDeltaEvent
import io.github.sadami3066.sora.sdk.ai.ToolCall as SdkToolCall
import io.github.sadami3066.sora.sdk.ai.ToolResultMessage
import io.github.sadami3066.sora.sdk.ai.Usage
import io.github.sadami3066.sora.sdk.ai.UserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

private fun JsonObjectBuilder.put(key: String, value: String) = put(key, JsonPrimitive(value))
private fun JsonObjectBuilder.put(key: String, value: Boolean) = put(key, JsonPrimitive(value))

/**
 * Pętla agenta (F-05): LLM → tool calls → wyniki narzędzi → LLM, max [MAX_ITERATIONS] tur.
 * Orkiestracja idzie przez SDK SuperPI (`pi-agent`, Etap 3) na transporcie `pi-ai`;
 * własna pozostaje warstwa aplikacji: konfiguracja dostawcy, zapis historii do Room
 * (format `toolCalls`/`toolResults` bez zmian) oraz kontrakt [AgentEvent] dla UI.
 */
@Singleton
class AgentLoop @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val projectRepository: ProjectRepository,
    private val chatRepository: ChatRepository,
    private val llmClient: PiAiLlmClient,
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
            val rawConfig = settingsRepository.getConfig(provider)
            if (rawConfig.apiKey.isBlank()) {
                _events.emit(AgentEvent.Error("Brak klucza API dla ${provider.displayName}. Dodaj go w Ustawieniach."))
                return
            }
            val config = rawConfig.copy(
                model = rawConfig.model.ifBlank { provider.defaultModel }.trim(),
                baseUrl = rawConfig.baseUrl.trim().trimEnd('/').ifBlank { provider.defaultBaseUrl },
            )
            if (config.model.isBlank()) {
                _events.emit(AgentEvent.Error("Brak modelu dla ${provider.displayName}. Ustaw model w Ustawieniach."))
                return
            }
            if (config.baseUrl.isBlank()) {
                _events.emit(AgentEvent.Error("Brak adresu API dla ${provider.displayName}. Ustaw base URL w Ustawieniach."))
                return
            }
            val (models, model) = try {
                llmClient.resolve(config)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.emit(AgentEvent.Error("Nie udało się skonfigurować dostawcy ${provider.displayName}: ${e.message ?: e.javaClass.simpleName}"))
                return
            }
            projectRepository.touchProject(projectId)

            val root = File(project.localPath)
            val bashEnabled = settingsRepository.observeBashEnabled().first()

            // Historia PRZED zapisem nowego promptu: pętla SDK dopisze go sama przez prompt().
            val history = chatRepository.getMessages(sessionId).toSdkMessages(model)
            chatRepository.saveMessage(sessionId, MessageRole.USER, prompt)

            var runError: String? = null
            var limitExceeded = false
            var turnCount = 0

            val agent = Agent(
                AgentOptions(
                    initialState = AgentInitialState(
                        systemPrompt = systemPrompt(project, bashEnabled),
                        model = model,
                        tools = tools.agentTools(root, bashEnabled),
                        messages = history.map { StandardAgentMessage(it) },
                    ),
                    streamFn = llmClient.streamFn(models, config, sessionId),
                    getApiKey = { config.apiKey },
                    sessionId = sessionId,
                    toolExecution = ToolExecutionMode.Sequential,
                    finishTurn = { turn, _ ->
                        turnCount++
                        val hasToolCalls = turn.message.content.any { it is SdkToolCall }
                        if (turnCount >= MAX_ITERATIONS && hasToolCalls) {
                            limitExceeded = true
                            AgentTurnDecision.End
                        } else {
                            null
                        }
                    },
                )
            )

            val unsubscribe = agent.subscribe { event, _ ->
                val error = handleSdkEvent(event, sessionId)
                if (error != null) runError = error
            }
            // Stop (F-08) anuluje job korutyny; wiążemy to z sygnałem SDK,
            // żeby dostawca i bieżący proces shella zakończyły się od razu.
            val handler = currentCoroutineContext().job.invokeOnCompletion { cause ->
                if (cause is CancellationException) agent.abort()
            }
            try {
                agent.prompt(prompt)
            } finally {
                handler.dispose()
                unsubscribe()
            }

            val finalError = runError
            when {
                finalError != null -> _events.emit(AgentEvent.Error(finalError))
                limitExceeded -> _events.emit(AgentEvent.Error("Osiągnięto limit iteracji ($MAX_ITERATIONS). Przerwano."))
                else -> _events.emit(AgentEvent.Finished(sessionId))
            }
        } catch (e: Exception) {
            if (e is CancellationException) {
                _events.emit(AgentEvent.Finished(sessionId, cancelled = true))
                throw e
            }
            _events.emit(AgentEvent.Error("Błąd agenta: ${e.message ?: e.javaClass.simpleName}"))
        } finally {
            currentJob = null
        }
    }

    /**
     * Mapuje eventy pętli SDK na nasz [AgentEvent] dla UI oraz zapisuje zakończone
     * wiadomości do Room. Zwraca komunikat błędu, gdy asystent zakończył się błędem dostawcy.
     */
    private suspend fun handleSdkEvent(event: SdkAgentEvent, sessionId: String): String? {
        when (event) {
            is SdkAgentEvent.MessageUpdate -> {
                val delta = event.assistantMessageEvent as? TextDeltaEvent
                if (delta != null) _events.emit(AgentEvent.Token(delta.delta))
            }
            is SdkAgentEvent.ToolExecutionStart -> {
                _events.emit(AgentEvent.ToolCall(event.toolName, event.args.toString().take(200)))
            }
            is SdkAgentEvent.ToolExecutionEnd -> {
                val text = event.result.content.filterIsInstance<TextContent>().joinToString("") { it.text }
                _events.emit(AgentEvent.ToolResult(event.toolName, text.take(200), event.isError))
            }
            is SdkAgentEvent.MessageEnd -> return persistSdkMessage(event.message, sessionId)
            else -> Unit
        }
        return null
    }

    /** Zapisuje jedną zakończoną wiadomość SDK do Room; user/system pomija (user zapisujemy sami przed pętlą). */
    private suspend fun persistSdkMessage(agentMessage: AgentMessage, sessionId: String): String? {
        val message = (agentMessage as? StandardAgentMessage)?.message ?: return null
        return when (message) {
            is AssistantMessage -> {
                if (message.stopReason == StopReason.Error) {
                    return message.errorMessage?.takeIf { it.isNotBlank() }
                        ?: "Dostawca zwrócił błąd (${message.rawStopReason ?: "error"})"
                }
                if (message.stopReason == StopReason.Aborted) return null
                val toolUses = message.content.filterIsInstance<SdkToolCall>()
                val toolCallsJson = if (toolUses.isEmpty()) null else json.encodeToString(
                    JsonArray(toolUses.map { tu ->
                        buildJsonObject {
                            put("type", "tool_use")
                            put("id", tu.id)
                            put("name", tu.name)
                            put("input", tu.arguments)
                        }
                    })
                )
                chatRepository.saveMessage(
                    sessionId,
                    MessageRole.ASSISTANT,
                    message.content.filterIsInstance<TextContent>().joinToString("") { it.text },
                    toolCalls = toolCallsJson,
                    tokensUsed = message.usage.output.toInt(),
                )
                null
            }
            is ToolResultMessage -> {
                val text = message.content.filterIsInstance<TextContent>()
                    .joinToString("") { it.text }
                    .take(TOOL_RESULT_MAX_CHARS)
                val block = buildJsonObject {
                    put("type", "tool_result")
                    put("tool_use_id", message.toolCallId)
                    put("content", text)
                    put("is_error", message.isError)
                }
                chatRepository.saveMessage(
                    sessionId,
                    MessageRole.TOOL,
                    text,
                    toolResults = json.encodeToString(JsonArray(listOf(block))),
                )
                null
            }
            else -> null
        }
    }

    private fun systemPrompt(project: com.pocketagent.domain.model.Project, bashEnabled: Boolean): String {
        val sb = StringBuilder()
        sb.append("You are PocketCode, an on-device coding agent running inside an Android app. ")
        sb.append("The project working directory is: ${project.localPath}. ")
        sb.append("All file tools (read_file, write_file, edit_file, list_dir, grep, glob) resolve relative paths against this root; paths outside it are rejected. ")
        if (bashEnabled) {
            sb.append("The bash tool is enabled and runs `sh -c` commands in the project directory, each with a timeout; use it only when shell execution is needed and prefer file tools for edits. ")
        }
        sb.append("Be concise, prefer editing files with the tools over dumping code, and answer in the user's language.\n")
        if (!project.agentMd.isNullOrBlank()) {
            sb.append("\n# AGENT.md (project instructions)\n${project.agentMd}\n")
        }
        return sb.toString()
    }

    /**
     * Odbudowuje transkrypt SDK z rekordów Room (F-24: historia sesji).
     * Format zapisanych toolCalls/toolResults pozostaje dotychczasowy
     * (bloki `tool_use`/`tool_result` zapisane przez wcześniejsze wersje też się mapują).
     */
    private fun List<com.pocketagent.domain.model.Message>.toSdkMessages(model: Model): List<SdkMessage> {
        val out = mutableListOf<SdkMessage>()
        val toolNamesById = mutableMapOf<String, String>()
        for (msg in this) {
            when (msg.role) {
                MessageRole.USER -> out.add(UserMessage(PlainTextContent(msg.content), msg.createdAt))
                MessageRole.ASSISTANT -> {
                    val uses = msg.toolCalls?.let { tools.toolUseBlocks(it) }.orEmpty()
                    val contents = mutableListOf<Content>()
                    if (msg.content.isNotEmpty()) contents.add(TextContent(msg.content))
                    for (block in uses) {
                        val id = block["id"]?.jsonPrimitive?.content.orEmpty()
                        val name = block["name"]?.jsonPrimitive?.content.orEmpty()
                        if (id.isNotEmpty()) toolNamesById[id] = name
                        val args = block["input"] as? JsonObject ?: JsonObject(emptyMap())
                        contents.add(SdkToolCall(id = id, name = name, arguments = args))
                    }
                    out.add(
                        AssistantMessage(
                            content = contents,
                            api = model.api,
                            provider = model.provider,
                            model = model.id,
                            usage = Usage.empty().apply {
                                output = (msg.tokensUsed ?: 0).toLong()
                                totalTokens = output
                            },
                            stopReason = if (uses.isEmpty()) StopReason.Stop else StopReason.ToolUse,
                            timestamp = msg.createdAt,
                        )
                    )
                }
                MessageRole.TOOL -> {
                    val blocks = msg.toolResults?.let { tools.toolUseBlocks(it) }.orEmpty()
                    if (blocks.isEmpty()) {
                        out.add(
                            ToolResultMessage(
                                toolCallId = "unknown",
                                toolName = "tool",
                                content = listOf(TextContent(msg.content)),
                                isError = false,
                                timestamp = msg.createdAt,
                            )
                        )
                    } else {
                        for (block in blocks) {
                            val id = block["tool_use_id"]?.jsonPrimitive?.content.orEmpty()
                            val text = (block["content"] as? JsonPrimitive)?.content
                                ?: block["content"]?.toString().orEmpty()
                            out.add(
                                ToolResultMessage(
                                    toolCallId = id,
                                    toolName = toolNamesById[id] ?: "tool",
                                    content = listOf(TextContent(text)),
                                    isError = (block["is_error"] as? JsonPrimitive)?.booleanOrNull ?: false,
                                    timestamp = msg.createdAt,
                                )
                            )
                        }
                    }
                }
            }
        }
        return out
    }

    companion object {
        const val MAX_ITERATIONS = 10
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
