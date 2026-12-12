package com.pocketagent.domain.repo

import com.pocketagent.domain.model.LlmConfig
import com.pocketagent.domain.model.LlmProvider
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeSelectedProvider(): Flow<LlmProvider>
    suspend fun selectProvider(provider: LlmProvider)
    suspend fun getConfig(provider: LlmProvider): LlmConfig
    suspend fun saveApiKey(provider: LlmProvider, apiKey: String)
    suspend fun saveEndpoint(provider: LlmProvider, baseUrl: String, model: String)

    /** Token GitHub (PAT) w SecurePrefs; pusta wartość = brak tokena. */
    suspend fun getGithubToken(): String
    suspend fun saveGithubToken(token: String)

    /** Motyw: "system" | "light" | "dark" (R1.9). */
    fun observeThemeMode(): Flow<String>
    suspend fun setThemeMode(mode: String)

    /** Dynamic color (Material You, Android 12+). */
    fun observeDynamicColor(): Flow<Boolean>
    suspend fun setDynamicColor(enabled: Boolean)

    /** Narzędzie bash dla agenta: wyłączone domyślnie, włączane jawnie w Ustawieniach (opt-in). */
    fun observeBashEnabled(): Flow<Boolean>
    suspend fun setBashEnabled(enabled: Boolean)

    /** Czy uwzględniać wyniki narzędzi w kontekście LLM przy kolejnych turach.
     * Wyłączone = wyniki narzędzi nie są ponownie wysyłane do LLM (oszczędność tokenów). */
    fun observeToolResultsInContext(): Flow<Boolean>
    suspend fun setToolResultsInContext(enabled: Boolean)

    /** Czy wyniki narzędzi w czacie są domyślnie zwinięte (expandable). */
    fun observeToolResultsCollapsed(): Flow<Boolean>
    suspend fun setToolResultsCollapsed(collapsed: Boolean)

    /** Procent zapełnienia kontekstu przy którym następuje automatyczne kompaktowanie (0-100).
     * 0 = wyłączone auto-kompaktowanie. */
    fun observeAutoCompactThreshold(): Flow<Int>
    suspend fun setAutoCompactThreshold(percent: Int)

    /** Limit kontekstu w tysiącach znaków (przybliżenie tokenów).
     * 0 = brak limitu (użyj całego dostępnego kontekstu modelu). */
    fun observeContextLimitK(): Flow<Int>
    suspend fun setContextLimitK(limitK: Int)

    /** Imię wyświetlane na ekranie startowym (R1.9). Domyślnie "Michał". */
    fun observeHomeDisplayName(): Flow<String>
    suspend fun setHomeDisplayName(name: String)
}
