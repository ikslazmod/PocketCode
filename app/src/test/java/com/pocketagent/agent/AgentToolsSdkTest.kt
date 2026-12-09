package com.pocketagent.agent

import io.github.sadami3066.sora.sdk.ai.TextContent
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AgentToolsSdkTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val tools = AgentTools(Json { ignoreUnknownKeys = true })

    @Test
    fun bashAbsentWhenDisabled() {
        val names = tools.agentTools(tmp.root, bashEnabled = false).map { it.name }
        assertEquals(listOf("read_file", "write_file", "list_dir", "grep"), names)
        assertFalse(names.contains("bash"))
    }

    @Test
    fun bashPresentWhenEnabled() {
        val names = tools.agentTools(tmp.root, bashEnabled = true).map { it.name }
        assertTrue(names.toString(), names.contains("bash"))
        assertEquals(5, names.size)
    }

    @Test
    fun bashToolExecutesEcho() = runBlocking {
        val bash = tools.agentTools(tmp.root, bashEnabled = true).first { it.name == "bash" }
        val result = bash.execute(
            "call-1",
            mutableMapOf("command" to JsonPrimitive("echo hello-from-bash")),
            null,
            null,
        )
        val text = result.content.filterIsInstance<TextContent>().joinToString("") { it.text }
        assertTrue(text, text.contains("hello-from-bash"))
        assertTrue(text, result.isError != true)
    }

    @Test
    fun fileToolsStillSandboxed() = runBlocking {
        val read = tools.agentTools(tmp.root, bashEnabled = true).first { it.name == "read_file" }
        val result = read.execute(
            "call-2",
            mutableMapOf("path" to JsonPrimitive("../outside.txt")),
            null,
            null,
        )
        val text = result.content.filterIsInstance<TextContent>().joinToString("") { it.text }
        assertTrue(text, text.contains("sandboxem"))
        assertEquals(true, result.isError)
    }
}
