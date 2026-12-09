package com.pocketagent.agent

import io.github.sadami3066.sora.sdk.ai.TextContent
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AgentToolsSdkTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val tools = AgentTools(Json { ignoreUnknownKeys = true })

    @Test
    fun bashAbsentWhenDisabled() {
        val names = tools.agentTools(tmp.root, bashEnabled = false).map { it.name }
        assertEquals(listOf("read_file", "write_file", "list_dir", "grep", "edit_file", "glob"), names)
        assertFalse(names.contains("bash"))
    }

    @Test
    fun bashPresentWhenEnabled() {
        val names = tools.agentTools(tmp.root, bashEnabled = true).map { it.name }
        assertTrue(names.toString(), names.contains("bash"))
        assertEquals(7, names.size)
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

    @Test
    fun editFileReplacesUniqueFragment() = runBlocking {
        val file = File(tmp.root, "Main.kt").apply { writeText("val x = 1\nval y = 2\n") }
        val edit = tools.agentTools(tmp.root, bashEnabled = false).first { it.name == "edit_file" }
        val result = edit.execute(
            "call-3",
            mutableMapOf(
                "path" to JsonPrimitive("Main.kt"),
                "old_text" to JsonPrimitive("val x = 1"),
                "new_text" to JsonPrimitive("val x = 42"),
            ),
            null,
            null,
        )
        assertEquals(true, result.isError != true)
        assertEquals("val x = 42\nval y = 2\n", file.readText())
    }

    @Test
    fun editFileRequiresReplaceAllForMultipleOccurrences() = runBlocking {
        val file = File(tmp.root, "log.txt").apply { writeText("kot kot\n") }
        val edit = tools.agentTools(tmp.root, bashEnabled = false).first { it.name == "edit_file" }
        val args = mutableMapOf<String, JsonElement>(
            "path" to JsonPrimitive("log.txt"),
            "old_text" to JsonPrimitive("kot"),
            "new_text" to JsonPrimitive("pies"),
        )
        val refused = edit.execute("call-4", args, null, null)
        val refusedText = refused.content.filterIsInstance<TextContent>().joinToString("") { it.text }
        assertTrue(refusedText, refusedText.contains("replace_all"))
        assertEquals(true, refused.isError)
        assertEquals("kot kot\n", file.readText())

        val replaced = edit.execute(
            "call-5",
            args.toMutableMap().apply { put("replace_all", JsonPrimitive(true)) },
            null,
            null,
        )
        assertEquals(true, replaced.isError != true)
        assertEquals("pies pies\n", file.readText())
    }

    @Test
    fun globFindsFilesByPattern() = runBlocking {
        File(tmp.root, "src/main").mkdirs()
        File(tmp.root, "src/main/Main.kt").writeText("fun main() {}")
        File(tmp.root, "src/main/Notes.md").writeText("# notes")
        File(tmp.root, "Root.kt").writeText("val root = 1")
        File(tmp.root, ".git").mkdirs()
        File(tmp.root, ".git/Hidden.kt").writeText("val hidden = 1")

        val glob = tools.agentTools(tmp.root, bashEnabled = false).first { it.name == "glob" }
        val kotlin = glob.execute(
            "call-6",
            mutableMapOf("pattern" to JsonPrimitive("**/*.kt")),
            null,
            null,
        )
        val kotlinText = kotlin.content.filterIsInstance<TextContent>().joinToString("") { it.text }
        assertTrue(kotlinText, kotlinText.contains("Root.kt"))
        assertTrue(kotlinText, kotlinText.contains("src/main/Main.kt"))
        assertFalse(kotlinText, kotlinText.contains("Hidden.kt"))

        val markdown = glob.execute(
            "call-7",
            mutableMapOf("pattern" to JsonPrimitive("*.md")),
            null,
            null,
        )
        val markdownText = markdown.content.filterIsInstance<TextContent>().joinToString("") { it.text }
        assertTrue(markdownText, markdownText.contains("src/main/Notes.md"))
    }

    @Test
    fun editFileStillSandboxed() = runBlocking {
        val edit = tools.agentTools(tmp.root, bashEnabled = false).first { it.name == "edit_file" }
        val result = edit.execute(
            "call-8",
            mutableMapOf(
                "path" to JsonPrimitive("../outside.txt"),
                "old_text" to JsonPrimitive("a"),
                "new_text" to JsonPrimitive("b"),
            ),
            null,
            null,
        )
        val text = result.content.filterIsInstance<TextContent>().joinToString("") { it.text }
        assertTrue(text, text.contains("sandboxem"))
        assertEquals(true, result.isError)
    }
}
