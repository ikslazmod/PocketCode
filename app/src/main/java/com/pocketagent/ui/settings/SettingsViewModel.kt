package com.pocketagent.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketagent.agent.PiAiLlmClient
import com.pocketagent.domain.model.LlmProvider
import com.pocketagent.domain.repo.LlmClient
import com.pocketagent.domain.repo.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val llmClient: LlmClient
) : ViewModel() {

    private val _provider = MutableStateFlow<LlmProvider?>(null)
    val provider: StateFlow<LlmProvider?> = _provider.asStateFlow()

    private val _apiKey = MutableStateFlow("")
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    private val _baseUrl = MutableStateFlow("")
    val baseUrl: StateFlow<String> = _baseUrl.asStateFlow()

    private val _model = MutableStateFlow("")
    val model: StateFlow<String> = _model.asStateFlow()

    private val _availableModels = MutableStateFlow(emptyList<String>())
    val availableModels: StateFlow<List<String>> = _availableModels.asStateFlow()

    private val _modelsLoading = MutableStateFlow(false)
    val modelsLoading: StateFlow<Boolean> = _modelsLoading.asStateFlow()

    private val _themeMode = MutableStateFlow("system")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _dynamicColor = MutableStateFlow(false)
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    private val _githubToken = MutableStateFlow("")
    val githubToken: StateFlow<String> = _githubToken.asStateFlow()

    private val _bashEnabled = MutableStateFlow(false)
    val bashEnabled: StateFlow<Boolean> = _bashEnabled.asStateFlow()

    private val _toolResultsInContext = MutableStateFlow(false)
    val toolResultsInContext: StateFlow<Boolean> = _toolResultsInContext.asStateFlow()

    private val _toolResultsCollapsed = MutableStateFlow(true)
    val toolResultsCollapsed: StateFlow<Boolean> = _toolResultsCollapsed.asStateFlow()

    private val _autoCompactThreshold = MutableStateFlow(0)
    val autoCompactThreshold: StateFlow<Int> = _autoCompactThreshold.asStateFlow()

    private val _contextLimitK = MutableStateFlow(0)
    val contextLimitK: StateFlow<Int> = _contextLimitK.asStateFlow()

    private val _homeDisplayName = MutableStateFlow("Michał")
    val homeDisplayName: StateFlow<String> = _homeDisplayName.asStateFlow()

    init {
        viewModelScope.launch {
            _githubToken.value = settings.getGithubToken()
            settings.observeHomeDisplayName().collect { _homeDisplayName.value = it }
            settings.observeThemeMode().collect { _themeMode.value = it }
            settings.observeDynamicColor().collect { _dynamicColor.value = it }
            settings.observeBashEnabled().collect { _bashEnabled.value = it }
            settings.observeToolResultsInContext().collect { _toolResultsInContext.value = it }
            settings.observeToolResultsCollapsed().collect { _toolResultsCollapsed.value = it }
            settings.observeAutoCompactThreshold().collect { _autoCompactThreshold.value = it }
            settings.observeContextLimitK().collect { _contextLimitK.value = it }

            // Najpierw wczytaj zapisany dostawca z DataStore, a potem słuchaj zmian.
            settings.observeSelectedProvider().first().also { savedProvider ->
                _provider.value = savedProvider
                loadConfigForProvider(savedProvider ?: LlmProvider.ANTHROPIC)
                loadAvailableModels(savedProvider ?: LlmProvider.ANTHROPIC)
            }
            settings.observeSelectedProvider().collect { p ->
                _provider.value = p
                loadConfigForProvider(p ?: LlmProvider.ANTHROPIC)
                loadAvailableModels(p ?: LlmProvider.ANTHROPIC)
            }
        }
    }

    private fun loadConfigForProvider(provider: LlmProvider) {
        viewModelScope.launch {
            val config = settings.getConfig(provider)
            _apiKey.value = config.apiKey
            _baseUrl.value = config.baseUrl
            _model.value = config.model
        }
    }

    fun loadAvailableModels(provider: LlmProvider) {
        viewModelScope.launch {
            _modelsLoading.value = true
            try {
                val config = settings.getConfig(provider)
                val models = llmClient.listAvailableModels(config)
                _availableModels.value = models
                // Jeśli bieżący model nie jest na liście, zachowaj go (może być niestandardowy)
            } catch (e: Exception) {
                _availableModels.value = emptyList()
            } finally {
                _modelsLoading.value = false
            }
        }
    }

    fun selectProvider(p: LlmProvider) {
        viewModelScope.launch {
            settings.selectProvider(p)
            loadConfigForProvider(p)
            loadAvailableModels(p)
        }
    }

    fun saveApiKey(value: String) {
        _apiKey.value = value
        viewModelScope.launch { settings.saveApiKey(_provider.value ?: LlmProvider.ANTHROPIC, value) }
    }

    fun saveEndpointAndModel(baseUrl: String, model: String) {
        _baseUrl.value = baseUrl
        _model.value = model
        viewModelScope.launch { settings.saveEndpoint(_provider.value ?: LlmProvider.ANTHROPIC, baseUrl, model) }
    }

    fun setThemeMode(mode: String) {
        _themeMode.value = mode
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        _dynamicColor.value = enabled
        viewModelScope.launch { settings.setDynamicColor(enabled) }
    }

    fun saveGithubToken(value: String) {
        _githubToken.value = value
        viewModelScope.launch { settings.saveGithubToken(value) }
    }

    fun removeGithubToken() {
        _githubToken.value = ""
        viewModelScope.launch { settings.saveGithubToken("") }
    }

    fun setBashEnabled(enabled: Boolean) {
        _bashEnabled.value = enabled
        viewModelScope.launch { settings.setBashEnabled(enabled) }
    }

    fun setToolResultsInContext(enabled: Boolean) {
        _toolResultsInContext.value = enabled
        viewModelScope.launch { settings.setToolResultsInContext(enabled) }
    }

    fun setToolResultsCollapsed(collapsed: Boolean) {
        _toolResultsCollapsed.value = collapsed
        viewModelScope.launch { settings.setToolResultsCollapsed(collapsed) }
    }

    fun setAutoCompactThreshold(percent: Int) {
        _autoCompactThreshold.value = percent
        viewModelScope.launch { settings.setAutoCompactThreshold(percent) }
    }

    fun setContextLimitK(limitK: Int) {
        _contextLimitK.value = limitK
        viewModelScope.launch { settings.setContextLimitK(limitK) }
    }

    fun setHomeDisplayName(name: String) {
        _homeDisplayName.value = name
        viewModelScope.launch { settings.setHomeDisplayName(name) }
    }
}
