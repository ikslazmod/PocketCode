package com.pocketagent.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.R
import com.pocketagent.domain.model.LlmProvider
import com.pocketagent.ui.components.BorderedCard

private val themeOptions = listOf("system", "light", "dark")

@Composable
private fun themeModeLabel(mode: String): String = when (mode) {
    "light" -> stringResource(R.string.theme_light)
    "dark" -> stringResource(R.string.theme_dark)
    else -> stringResource(R.string.theme_system)
}

/**
 * Ustawienia jako karty z obramowaniem ([BorderedCard]): Dostawca,
 * Połączenie, GitHub, Wygląd. Dostęp z hamburger menu na ekranie głównym.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit = {}) {
    val provider by viewModel.provider.collectAsStateWithLifecycle()
    val apiKey by viewModel.apiKey.collectAsStateWithLifecycle()
    val baseUrl by viewModel.baseUrl.collectAsStateWithLifecycle()
    val model by viewModel.model.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val dynamicColor by viewModel.dynamicColor.collectAsStateWithLifecycle()
    val githubToken by viewModel.githubToken.collectAsStateWithLifecycle()
    val bashEnabled by viewModel.bashEnabled.collectAsStateWithLifecycle()
    val toolResultsInContext by viewModel.toolResultsInContext.collectAsStateWithLifecycle()
    val toolResultsCollapsed by viewModel.toolResultsCollapsed.collectAsStateWithLifecycle()
    val autoCompactThreshold by viewModel.autoCompactThreshold.collectAsStateWithLifecycle()
    val contextLimitK by viewModel.contextLimitK.collectAsStateWithLifecycle()
    val availableModels by viewModel.availableModels.collectAsStateWithLifecycle()
    val modelsLoading by viewModel.modelsLoading.collectAsStateWithLifecycle()

    var providerExpanded by remember { mutableStateOf(false) }
    var themeExpanded by remember { mutableStateOf(false) }
    var modelExpanded by remember { mutableStateOf(false) }
    var customModelInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp)) {
            BorderedCard(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.llm_provider), style = MaterialTheme.typography.titleMedium)

                ExposedDropdownMenuBox(expanded = providerExpanded, onExpandedChange = { providerExpanded = it }) {
                    OutlinedTextField(
                        value = provider?.displayName ?: "",
                        onValueChange = {},
                        readOnly = true,
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(providerExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                    )
                    ExposedDropdownMenu(expanded = providerExpanded, onDismissRequest = { providerExpanded = false }) {
                        LlmProvider.entries.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p.displayName) },
                                onClick = {
                                    viewModel.selectProvider(p)
                                    providerExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            BorderedCard(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.api_key_label), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { viewModel.saveApiKey(it) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    placeholder = { Text(stringResource(R.string.api_key_placeholder)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true
                )

                Text(
                    stringResource(R.string.endpoint),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 16.dp)
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { viewModel.saveEndpointAndModel(it, model) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    placeholder = { Text(provider?.defaultBaseUrl ?: "") },
                    singleLine = true
                )
                ExposedDropdownMenuBox(
                    expanded = modelExpanded,
                    onExpandedChange = { modelExpanded = it }
                ) {
                    OutlinedTextField(
                        value = model,
                        onValueChange = { viewModel.saveEndpointAndModel(baseUrl, it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        placeholder = { Text(provider?.defaultModel ?: "") },
                        label = { Text(stringResource(R.string.model)) },
                        singleLine = true,
                        trailingIcon = {
                            if (modelsLoading) {
                                LinearProgressIndicator(modifier = Modifier.size(20.dp))
                            } else {
                                ExposedDropdownMenuDefaults.TrailingIcon(modelExpanded)
                            }
                        },
                    )
                    ExposedDropdownMenu(
                        expanded = modelExpanded,
                        onDismissRequest = { modelExpanded = false }
                    ) {
                        availableModels.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m) },
                                onClick = {
                                    viewModel.saveEndpointAndModel(baseUrl, m)
                                    modelExpanded = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.model_custom)) },
                            onClick = {
                                modelExpanded = false
                                customModelInput = model
                            }
                        )
                    }
                }
                if (customModelInput.isNotEmpty()) {
                    OutlinedTextField(
                        value = customModelInput,
                        onValueChange = { customModelInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        shape = RoundedCornerShape(12.dp),
                        placeholder = { Text(stringResource(R.string.model_custom_placeholder)) },
                        label = { Text(stringResource(R.string.model_custom_label)) },
                        singleLine = true
                    )
                    TextButton(
                        onClick = {
                            viewModel.saveEndpointAndModel(baseUrl, customModelInput)
                            customModelInput = ""
                        }
                    ) {
                        Text(stringResource(R.string.save))
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            BorderedCard(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.github_section), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = githubToken,
                    onValueChange = { viewModel.saveGithubToken(it) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    placeholder = { Text(stringResource(R.string.github_token_placeholder)) },
                    label = { Text(stringResource(R.string.github_token_label)) },
                    supportingText = { Text(stringResource(R.string.github_token_desc)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true
                )
                if (githubToken.isNotBlank()) {
                    TextButton(onClick = { viewModel.removeGithubToken() }) {
                        Text(stringResource(R.string.github_token_remove))
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            BorderedCard(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.agent_section), style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.bash_title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.bash_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = bashEnabled, onCheckedChange = { viewModel.setBashEnabled(it) })
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.tool_results_context_title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.tool_results_context_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = toolResultsInContext,
                        onCheckedChange = { viewModel.setToolResultsInContext(it) }
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.tool_results_collapsed_title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.tool_results_collapsed_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = toolResultsCollapsed,
                        onCheckedChange = { viewModel.setToolResultsCollapsed(it) }
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.auto_compact_threshold_title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.auto_compact_threshold_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = autoCompactThreshold.toString(),
                        onValueChange = { s ->
                            val i = s.toIntOrNull() ?: 0
                            viewModel.setAutoCompactThreshold(i)
                        },
                        modifier = Modifier
                            .widthIn(max = 120.dp)
                            .padding(top = 4.dp),
                        shape = RoundedCornerShape(8.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        label = { Text(stringResource(R.string.auto_compact_threshold_label)) }
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.context_limit_title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.context_limit_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = contextLimitK.toString(),
                        onValueChange = { s ->
                            val i = s.toIntOrNull() ?: 0
                            viewModel.setContextLimitK(i)
                        },
                        modifier = Modifier
                            .widthIn(max = 120.dp)
                            .padding(top = 4.dp),
                        shape = RoundedCornerShape(8.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        label = { Text(stringResource(R.string.context_limit_label)) }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            BorderedCard(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.appearance), style = MaterialTheme.typography.titleMedium)
                ExposedDropdownMenuBox(expanded = themeExpanded, onExpandedChange = { themeExpanded = it }) {
                    OutlinedTextField(
                        value = themeModeLabel(themeMode),
                        onValueChange = {},
                        readOnly = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(stringResource(R.string.theme)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(themeExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                    )
                    ExposedDropdownMenu(expanded = themeExpanded, onDismissRequest = { themeExpanded = false }) {
                        themeOptions.forEach { value ->
                            DropdownMenuItem(
                                text = { Text(themeModeLabel(value)) },
                                onClick = {
                                    viewModel.setThemeMode(value)
                                    themeExpanded = false
                                }
                            )
                        }
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.dynamic_color_title), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(R.string.dynamic_color_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = dynamicColor, onCheckedChange = { viewModel.setDynamicColor(it) })
                    }
                }
            }
            }
        }
    }
}
