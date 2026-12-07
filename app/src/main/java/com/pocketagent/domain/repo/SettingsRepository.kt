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
}
