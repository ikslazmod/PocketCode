package com.pocketagent.agent

import com.pocketagent.domain.model.LlmConfig
import com.pocketagent.domain.model.MessageRole
import com.pocketagent.domain.repo.ChatRepository
import com.pocketagent.domain.repo.ProjectRepository
import com.pocketagent.domain.repo.SettingsRepository
import io.github.sadami3066.sora.sdk.ai.AssistantMessage
import io.github.sadami3066.sora.sdk.ai.Content
import io.github.sadami3066.sora.sdk.ai.Context
import io.github.sadami3066.sora.sdk.ai.DoneEvent
import io.github.sadami3066.sora.sdk.ai.ErrorEvent
import io.github.sadami3066.sora.sdk.ai.Message as SdkMessage
import io.github.sadami3066.sora.sdk.ai.Model
import io.github.sadami3066.sora.sdk.ai.Models
import io.github.sadami3066.sora.sdk.ai.PlainTextContent
import io.github.sadami3066.sora.sdk.ai.RunSignal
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
 * Pętla agenta (F-05): LLM → tool calls → wyniki narzędzi → LLM, max [MAX_ITERATIONS] iteracji.
 * Transport i dostawcy idą przez SDK SuperPI (`pi-ai`, Etap 2); własna jest tylko
 * orkiestracja, zapis historii do Room oraz kontrakt [AgentEvent] dla UI.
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
            chatRepository.saveMessage(sessionId, MessageRole.USER, prompt)

            // Historia sesji z Room → wiadomości SDK (format Room bez zmian, F-21/F-24)
            val transcript = chatRepository.getMessages(sessionId).toSdkMessages(model).toMutableList()

            var iterations = 0
            while (iterations < MAX_ITERATIONS) {
                iterations++
                val result = callLlm(models, model, config, sessionId, systemPrompt(project), transcript)
                if (result.error != null) {
                    _events.emit(AgentEvent.Error(result.error))
                    return
                }

                // Zapisz wiadomość asystenta (tekst + toolUse) do Room i transkryptu SDK
                val assistantText = result.text
                val toolCallsJson = if (result.toolUses.isEmpty()) null else json.encodeToString(
                    JsonArray(result.toolUses.map { tu ->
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
                    assistantText,
                    toolCalls = toolCallsJson,
                    tokensUsed = result.outputTokens
                )
                transcript.add(result.assistantMessage)

                if (result.toolUses.isEmpty()) {
                    _events.emit(AgentEvent.Finished(sessionId))
                    return
                }

                // Wykonaj narzędzia; wynik trafia do Room (dotychczasowy format)
                // i jako osobna wiadomość toolResult do transkryptu SDK.
                for (tu in result.toolUses) {
                    val inputJson = tu.arguments.toString()
                    _events.emit(AgentEvent.ToolCall(tu.name, inputJson.take(200)))
                    val toolResult = tools.execute(tu.name, inputJson, root)
                    _events.emit(AgentEvent.ToolResult(tu.name, toolResult.text.take(200), toolResult.isError))
                    val block = buildJsonObject {
                        put("type", "tool_result")
                        put("tool_use_id", tu.id)
                        put("content", toolResult.text.take(TOOL_RESULT_MAX_CHARS))
                        put("is_error", toolResult.isError)
                    }
                    chatRepository.saveMessage(
                        sessionId,
                        MessageRole.TOOL,
                        toolResult.text.take(TOOL_RESULT_MAX_CHARS),
                        toolResults = json.encodeToString(JsonArray(listOf(block)))
                    )
                    transcript.add(
                        ToolResultMessage(
                            toolCallId = tu.id,
                            toolName = tu.name,
                            content = listOf(TextContent(toolResult.text.take(TOOL_RESULT_MAX_CHARS))),
                            isError = toolResult.isError,
                            timestamp = System.currentTimeMillis(),
                        )
                    )
                }
            }
            _events.emit(AgentEvent.Error("Osiągnięto limit iteracji ($MAX_ITERATIONS). Przerwano."))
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

    private data class LlmResult(
        val assistantMessage: AssistantMessage,
        val text: String,
        val toolUses: List<SdkToolCall>,
        val outputTokens: Int,
        val error: String?
    )

    private suspend fun callLlm(
        models: Models,
        model: Model,
        config: LlmConfig,
        sessionId: String,
        system: String,
        transcript: List<SdkMessage>
    ): LlmResult {
        val signal = RunSignal()
        val context = Context(
            systemPrompt = system,
            messages = transcript,
            tools = tools.definitions(),
        )
        val stream = llmClient.stream(models, model, config, sessionId, context, signal)

        val streamedText = StringBuilder()
        var finalMessage: AssistantMessage? = null
        var error: String? = null

        // Stop (F-08) anuluje job korutyny; wiążemy to z sygnałem SDK,
        // żeby dostawca przerwał też bieżące żądanie HTTP.
        val handler = currentCoroutineContext().job.invokeOnCompletion { cause ->
            if (cause is CancellationException) signal.abort("Anulowano przez użytkownika")
        }
        try {
            stream.events.collect { event ->
                when (event) {
                    is TextDeltaEvent -> {
                        streamedText.append(event.delta)
                        _events.emit(AgentEvent.Token(event.delta))
                    }
                    is DoneEvent -> finalMessage = event.message
                    is ErrorEvent -> {
                        finalMessage = event.error
                        error = event.error.errorMessage?.takeIf { it.isNotBlank() }
                            ?: "Dostawca zwrócił błąd (${event.reason})"
                    }
                    else -> Unit
                }
            }
        } finally {
            handler.dispose()
        }

        val message = finalMessage ?: AssistantMessage(
            content = mutableListOf<Content>().apply {
                if (streamedText.isNotEmpty()) add(TextContent(streamedText.toString()))
            },
            api = model.api,
            provider = model.provider,
            model = model.id,
            usage = Usage.empty(),
            stopReason = StopReason.Stop,
            timestamp = System.currentTimeMillis(),
        )
        val text = message.content.filterIsInstance<TextContent>().joinToString("") { it.text }
            .ifEmpty { streamedText.toString() }
        val toolUses = message.content.filterIsInstance<SdkToolCall>()
        if (error == null && message.stopReason == StopReason.Error) {
            error = message.errorMessage?.takeIf { it.isNotBlank() }
                ?: "Dostawca zwrócił błąd (${message.rawStopReason ?: "error"})"
        }
        return LlmResult(
            assistantMessage = message,
            text = text,
            toolUses = toolUses,
            outputTokens = message.usage.output.toInt(),
            error = error,
        )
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
