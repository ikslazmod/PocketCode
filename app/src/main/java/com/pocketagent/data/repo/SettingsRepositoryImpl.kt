package com.pocketagent.data.repo

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import android.content.Context
import com.pocketagent.data.local.SecurePrefs
import com.pocketagent.domain.model.LlmConfig
import com.pocketagent.domain.model.LlmProvider
import com.pocketagent.domain.repo.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
    private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    private val KEY_BASH_ENABLED = booleanPreferencesKey("bash_enabled")
    private val KEY_HOME_DISPLAY_NAME = stringPreferencesKey("home_display_name")
    private val KEY_TOOL_RESULTS_IN_CONTEXT = booleanPreferencesKey("tool_results_in_context")
    private val KEY_TOOL_RESULTS_COLLAPSED = booleanPreferencesKey("tool_results_collapsed")
    private val KEY_AUTO_COMPACT_THRESHOLD = longPreferencesKey("auto_compact_threshold")
    private val KEY_CONTEXT_LIMIT_K = longPreferencesKey("context_limit_k")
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

    override suspend fun getConfig(provider: LlmProvider): LlmConfig {
        // Czyta z DataStore przy każdym wywołaniu — zachowuje wartości także po restarcie procesu.
        val prefs = dataStore.data.first()
        val apiKey = securePrefs.getSecret(SecurePrefs.apiKeyKey(provider.id)).orEmpty()
        return LlmConfig(
            provider = provider,
            apiKey = apiKey,
            baseUrl = prefs[keyBaseUrl(provider.id)] ?: provider.defaultBaseUrl,
            model = prefs[keyModel(provider.id)] ?: provider.defaultModel
        )
    }

    override suspend fun saveApiKey(provider: LlmProvider, apiKey: String) {
        securePrefs.putSecret(SecurePrefs.apiKeyKey(provider.id), apiKey)
    }

    override suspend fun saveEndpoint(provider: LlmProvider, baseUrl: String, model: String) {
        dataStore.edit {
            it[keyBaseUrl(provider.id)] = baseUrl
            it[keyModel(provider.id)] = model
        }
    }

    override suspend fun getGithubToken(): String =
        securePrefs.getSecret(SecurePrefs.KEY_GITHUB_TOKEN).orEmpty()

    override suspend fun saveGithubToken(token: String) {
        if (token.isBlank()) {
            securePrefs.removeSecret(SecurePrefs.KEY_GITHUB_TOKEN)
        } else {
            securePrefs.putSecret(SecurePrefs.KEY_GITHUB_TOKEN, token.trim())
        }
    }

    override fun observeThemeMode(): Flow<String> =
        dataStore.data.map { it[KEY_THEME_MODE] ?: "system" }

    override suspend fun setThemeMode(mode: String) {
        dataStore.edit { it[KEY_THEME_MODE] = mode }
    }

    override fun observeDynamicColor(): Flow<Boolean> =
        dataStore.data.map { it[KEY_DYNAMIC_COLOR] ?: false }

    override suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[KEY_DYNAMIC_COLOR] = enabled }
    }

    override fun observeBashEnabled(): Flow<Boolean> =
        dataStore.data.map { it[KEY_BASH_ENABLED] ?: false }

    override suspend fun setBashEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_BASH_ENABLED] = enabled }
    }

    override fun observeHomeDisplayName(): Flow<String> =
        dataStore.data.map { it[KEY_HOME_DISPLAY_NAME] ?: "Michał" }

    override suspend fun setHomeDisplayName(name: String) {
        dataStore.edit { it[KEY_HOME_DISPLAY_NAME] = name.trim() }
    }

    override fun observeToolResultsInContext(): Flow<Boolean> =
        dataStore.data.map { it[KEY_TOOL_RESULTS_IN_CONTEXT] ?: false }

    override suspend fun setToolResultsInContext(enabled: Boolean) {
        dataStore.edit { it[KEY_TOOL_RESULTS_IN_CONTEXT] = enabled }
    }

    override fun observeToolResultsCollapsed(): Flow<Boolean> =
        dataStore.data.map { it[KEY_TOOL_RESULTS_COLLAPSED] ?: true }

    override suspend fun setToolResultsCollapsed(collapsed: Boolean) {
        dataStore.edit { it[KEY_TOOL_RESULTS_COLLAPSED] = collapsed }
    }

    override fun observeAutoCompactThreshold(): Flow<Int> =
        dataStore.data.map { it[KEY_AUTO_COMPACT_THRESHOLD]?.toInt() ?: 0 }

    override suspend fun setAutoCompactThreshold(percent: Int) {
        dataStore.edit { it[KEY_AUTO_COMPACT_THRESHOLD] = percent.coerceIn(0, 100).toLong() }
    }

    override fun observeContextLimitK(): Flow<Int> =
        dataStore.data.map { it[KEY_CONTEXT_LIMIT_K]?.toInt() ?: 0 }

    override suspend fun setContextLimitK(limitK: Int) {
        dataStore.edit { it[KEY_CONTEXT_LIMIT_K] = limitK.coerceAtLeast(0).toLong() }
    }
}
