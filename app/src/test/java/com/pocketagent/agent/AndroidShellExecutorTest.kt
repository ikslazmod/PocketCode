package com.pocketagent.agent

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AndroidShellExecutorTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun executor() = AndroidShellExecutor(tmp.root)

    @Test
    fun runsInProjectCwd() = runBlocking {
        val result = executor().run("pwd", null, null)
        assertEquals(0, result.exitCode)
        assertTrue(result.output, result.output.contains(tmp.root.canonicalPath))
    }

    @Test
    fun mergesStdoutAndStderr() = runBlocking {
        val result = executor().run("echo out; echo err 1>&2", null, null)
        assertEquals(0, result.exitCode)
        assertTrue(result.output, result.output.contains("out"))
        assertTrue(result.output, result.output.contains("err"))
    }

    @Test
    fun propagatesExitCode() = runBlocking {
        val result = executor().run("exit 3", null, null)
        assertEquals(3, result.exitCode)
    }

    @Test
    fun timesOutAndReturnsNullExitCode() = runBlocking {
        val started = System.currentTimeMillis()
        val result = executor().run("sleep 10", 1, null)
        val elapsed = System.currentTimeMillis() - started
        assertNull(result.exitCode)
        assertTrue(result.output, result.output.contains("timed out"))
        assertTrue("elapsed=$elapsed", elapsed < 8000)
    }

    @Test
    fun passesExplicitEnvironment() = runBlocking {
        val exec = AndroidShellExecutor(tmp.root, environment = mapOf("POCKETCODE_MARKER" to "marker-42"))
        val result = exec.run("echo \$POCKETCODE_MARKER", null, null)
        assertEquals(0, result.exitCode)
        assertTrue(result.output, result.output.contains("marker-42"))
    }

    @Test
    fun outputCapturedForSimpleCommand() = runBlocking {
        val result = executor().run("printf 'ok'", null, null)
        assertNotNull(result)
        assertEquals("ok", result.output)
    }
}
