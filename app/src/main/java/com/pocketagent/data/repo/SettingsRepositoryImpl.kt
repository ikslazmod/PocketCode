package com.pocketagent.data.repo

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import android.content.Context
import com.pocketagent.data.local.SecurePrefs
import com.pocketagent.domain.model.LlmConfig
import com.pocketagent.domain.model.LlmProvider
import com.pocketagent.domain.repo.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore by preferencesDataStore(name = "pocketcode_settings")

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val securePrefs: SecurePrefs
) : SettingsRepository {

    private val dataStore: DataStore<Preferences> get() = context.settingsDataStore

    private val KEY_PROVIDER = stringPreferencesKey("llm_provider")
    private fun keyBaseUrl(p: String) = stringPreferencesKey("base_url_$p")
    private fun keyModel(p: String) = stringPreferencesKey("model_$p")

    override fun observeSelectedProvider(): Flow<LlmProvider> =
        dataStore.data.map { prefs ->
            val id = prefs[KEY_PROVIDER] ?: LlmProvider.ANTHROPIC.id
            LlmProvider.entries.find { it.id == id } ?: LlmProvider.ANTHROPIC
        }

    override suspend fun selectProvider(provider: LlmProvider) {
        dataStore.edit { it[KEY_PROVIDER] = provider.id }
    }

    override fun getConfig(provider: LlmProvider): LlmConfig {
        // one-shot read via blocking flow collection is not ideal; values cached in memory after first save
        val apiKey = securePrefs.getSecret(SecurePrefs.apiKeyKey(provider.id)).orEmpty()
        return LlmConfig(
            provider = provider,
            apiKey = apiKey,
            baseUrl = inMemoryBaseUrl[provider.id] ?: provider.defaultBaseUrl,
            model = inMemoryModel[provider.id] ?: provider.defaultModel
        )
    }

    override suspend fun saveApiKey(provider: LlmProvider, apiKey: String) {
        securePrefs.putSecret(SecurePrefs.apiKeyKey(provider.id), apiKey)
    }

    override suspend fun saveEndpoint(provider: LlmProvider, baseUrl: String, model: String) {
        inMemoryBaseUrl[provider.id] = baseUrl
        inMemoryModel[provider.id] = model
        dataStore.edit {
            it[keyBaseUrl(provider.id)] = baseUrl
            it[keyModel(provider.id)] = model
        }
    }

    private companion object {
        val inMemoryBaseUrl = mutableMapOf<String, String>()
        val inMemoryModel = mutableMapOf<String, String>()
    }
}
