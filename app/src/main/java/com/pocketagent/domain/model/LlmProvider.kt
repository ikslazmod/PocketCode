package com.pocketagent.domain.model

enum class LlmProvider(
    val id: String,
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String
) {
    ANTHROPIC(
        id = "anthropic",
        displayName = "Anthropic",
        defaultBaseUrl = "https://api.anthropic.com",
        defaultModel = "claude-sonnet-4-5"
    ),
    OPENAI(
        id = "openai",
        displayName = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-5"
    ),
    OPENROUTER(
        id = "openrouter",
        displayName = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "anthropic/claude-sonnet-4.5"
    ),
    GOOGLE(
        id = "google",
        displayName = "Google AI",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-pro"
    ),
    CUSTOM(
        id = "custom",
        displayName = "Custom (OpenAI-compatible)",
        defaultBaseUrl = "",
        defaultModel = ""
    )
}

data class LlmConfig(
    val provider: LlmProvider,
    val apiKey: String,
    val baseUrl: String,
    val model: String
)
