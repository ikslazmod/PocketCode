package com.pocketagent.domain.repo

import io.github.sadami3066.sora.sdk.ai.Tool
import io.github.sadami3066.sora.sdk.agent.AgentTool
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import java.io.File

/**
 * Wynik wykonania narzędzia agenta. Wspólny typ dla warstwy domenowej i implementacji.
 */
data class ToolResult(val text: String, val isError: Boolean = false)

/**
 * Interfejs domenowy dla narzędzi agenta (F-06: read_file, write_file, edit_file, list_dir, grep, glob).
 * [AgentTools] jest jego implementacją.
 */
interface AgentToolsPort {
    /** Definicje narzędzi udostępniane modelowi LLM. */
    fun definitions(): List<Tool>

    /** Narzędzia jako [AgentTool] dla pętli SDK `pi-agent`, z opcjonalnym bash. */
    fun agentTools(projectRoot: File, bashEnabled: Boolean): List<AgentTool>

    /** Wykonuje narzędzie po nazwie z argumentami JSON, w sandboxie projektu. */
    suspend fun execute(name: String, argsJson: String, projectRoot: File): ToolResult

    /** Parsuje zapisane toolCalls/toolResults do formatu bloków API (do odbudowy historii). */
    fun toolUseBlocks(toolCallsJson: String): List<JsonObject>
}
