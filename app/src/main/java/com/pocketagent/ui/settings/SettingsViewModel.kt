package com.pocketagent.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketagent.domain.model.LlmProvider
import com.pocketagent.domain.repo.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository
) : ViewModel() {

    private val _provider = MutableStateFlow(LlmProvider.ANTHROPIC)
    val provider: StateFlow<LlmProvider> = _provider.asStateFlow()

    private val _apiKey = MutableStateFlow("")
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    private val _baseUrl = MutableStateFlow("")
    val baseUrl: StateFlow<String> = _baseUrl.asStateFlow()

    private val _model = MutableStateFlow("")
    val model: StateFlow<String> = _model.asStateFlow()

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
            settings.observeSelectedProvider().collect { p ->
                _provider.value = p
                val config = settings.getConfig(p)
                _apiKey.value = config.apiKey
                _baseUrl.value = config.baseUrl
                _model.value = config.model
            }
            settings.observeThemeMode().collect { _themeMode.value = it }
            settings.observeDynamicColor().collect { _dynamicColor.value = it }
            settings.observeBashEnabled().collect { _bashEnabled.value = it }
            settings.observeToolResultsInContext().collect { _toolResultsInContext.value = it }
            settings.observeToolResultsCollapsed().collect { _toolResultsCollapsed.value = it }
            settings.observeAutoCompactThreshold().collect { _autoCompactThreshold.value = it }
            settings.observeContextLimitK().collect { _contextLimitK.value = it }
        }
    }

    fun selectProvider(p: LlmProvider) {
        viewModelScope.launch {
            settings.selectProvider(p)
            val config = settings.getConfig(p)
            _apiKey.value = config.apiKey
            _baseUrl.value = config.baseUrl
            _model.value = config.model
        }
    }

    fun saveApiKey(value: String) {
        _apiKey.value = value
        viewModelScope.launch { settings.saveApiKey(_provider.value, value) }
    }

    fun saveEndpointAndModel(baseUrl: String, model: String) {
        _baseUrl.value = baseUrl
        _model.value = model
        viewModelScope.launch { settings.saveEndpoint(_provider.value, baseUrl, model) }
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
