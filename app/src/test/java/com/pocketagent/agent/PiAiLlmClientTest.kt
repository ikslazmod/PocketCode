package com.pocketagent.agent

import com.pocketagent.domain.model.LlmConfig
import com.pocketagent.domain.model.LlmProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PiAiLlmClientTest {
    private val client = PiAiLlmClient()

    @Test
    fun resolveOpenRouterFreeModelNotInCatalog() = runBlocking {
        val config = LlmConfig(
            provider = LlmProvider.OPENROUTER,
            apiKey = "test-key",
            baseUrl = LlmProvider.OPENROUTER.defaultBaseUrl,
            model = "openrouter/auto:free",
        )
        val (_, model) = client.resolve(config)
        assertEquals("openrouter", model.provider)
        assertEquals("openrouter/auto:free", model.id)
        assertEquals(LlmProvider.OPENROUTER.defaultBaseUrl, model.baseUrl)
        assertTrue(model.api.isNotBlank())
    }

    @Test
    fun resolveAnthropicUsesAnthropicApi() = runBlocking {
        val config = LlmConfig(
            provider = LlmProvider.ANTHROPIC,
            apiKey = "test-key",
            baseUrl = LlmProvider.ANTHROPIC.defaultBaseUrl,
            model = LlmProvider.ANTHROPIC.defaultModel,
        )
        val (_, model) = client.resolve(config)
        assertEquals("anthropic", model.provider)
        assertTrue("api=${model.api}", model.api.contains("anthropic"))
    }

    @Test
    fun resolveCustomUsesOpenAiCompletions() = runBlocking {
        val config = LlmConfig(
            provider = LlmProvider.CUSTOM,
            apiKey = "test-key",
            baseUrl = "https://example.com/v1",
            model = "my-model",
        )
        val (_, model) = client.resolve(config)
        assertEquals("custom", model.provider)
        assertEquals("openai-completions", model.api)
        assertEquals("https://example.com/v1", model.baseUrl)
    }

    @Test
    fun resolveCustomWithoutModelFails() {
        val config = LlmConfig(
            provider = LlmProvider.CUSTOM,
            apiKey = "test-key",
            baseUrl = "https://example.com/v1",
            model = "",
        )
        try {
            runBlocking { client.resolve(config) }
            fail("Oczekiwano IllegalArgumentException dla pustego modelu")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("Brak modelu"))
        }
    }
}
