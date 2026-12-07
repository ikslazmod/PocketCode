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

    init {
        viewModelScope.launch {
            settings.observeSelectedProvider().collect { p ->
                _provider.value = p
                val config = settings.getConfig(p)
                _apiKey.value = config.apiKey
                _baseUrl.value = config.baseUrl
                _model.value = config.model
            }
        }
        viewModelScope.launch {
            settings.observeThemeMode().collect { _themeMode.value = it }
        }
        viewModelScope.launch {
            settings.observeDynamicColor().collect { _dynamicColor.value = it }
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

    fun saveEndpoint(baseUrl: String, model: String) {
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
}
