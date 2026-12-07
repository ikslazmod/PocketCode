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
}
