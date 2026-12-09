package com.pocketagent.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.R
import com.pocketagent.domain.model.Project
import com.pocketagent.ui.components.BorderedCard
import com.pocketagent.ui.components.PillComposer
import com.pocketagent.ui.projects.ProjectsViewModel
import com.pocketagent.ui.settings.SettingsViewModel
import kotlinx.coroutines.launch

/**
 * Ekran startowy: powitanie, pole nowego czatu pośrodku (pill composer jak
 * w Figma MessageComposer), hamburger menu z nawigacją (zagnieżdżona lista
 * ostatnich projektów, Ustawienia, przełącznik trybu ciemnego) oraz szybki
 * przełącznik jasny/ciemny w prawym górnym rogu.
 *
 * Wysłanie promptu tworzy nowy projekt nazwany od pierwszej linii promptu
 * i otwiera jego czat z tym promptem wysłanym automatycznie.
 */
@Composable
fun HomeScreen(
    viewModel: ProjectsViewModel,
    settingsViewModel: SettingsViewModel,
    onOpenProjects: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProject: (projectId: String, prompt: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val themeMode by settingsViewModel.themeMode.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }

    var prompt by remember { mutableStateOf("") }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    fun closeDrawerThen(action: () -> Unit) {
        scope.launch { drawerState.close() }
        action()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            HomeDrawer(
                recentProjects = projects.take(5),
                dark = dark,
                onThemeChange = { settingsViewModel.setThemeMode(if (it) "dark" else "light") },
                onHome = { closeDrawerThen {} },
                onProjects = { closeDrawerThen(onOpenProjects) },
                onSettings = { closeDrawerThen(onOpenSettings) },
                onProject = { id -> closeDrawerThen { onOpenProject(id, null) } }
            )
        }
    ) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                    Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.cd_menu))
                }
                Box(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = {
                        settingsViewModel.setThemeMode(if (dark) "light" else "dark")
                    }
                ) {
                    Icon(
                        imageVector = if (dark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                        contentDescription = stringResource(R.string.cd_toggle_theme)
                    )
                }
            }

            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_greeting),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.home_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    PillComposer(
                        value = prompt,
                        onValueChange = { prompt = it },
                        placeholder = stringResource(R.string.home_prompt_hint),
                        onSend = {
                            val text = prompt.trim()
                            if (text.isNotEmpty()) {
                                prompt = ""
                                val name = text.lineSequence().firstOrNull { it.isNotBlank() }
                                    ?.trim()?.take(48)
                                    ?.takeIf { it.isNotEmpty() } ?: "Nowy projekt"
                                viewModel.createProject(name) { id -> onOpenProject(id, text) }
                            }
                        },
                        sendContentDescription = stringResource(R.string.send),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = stringResource(R.string.home_hint_new_chat),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val gamePrompt = stringResource(R.string.home_prompt_game)
                        val scriptPrompt = stringResource(R.string.home_prompt_script)
                        val fixPrompt = stringResource(R.string.home_prompt_fix)
                        SuggestionChip(stringResource(R.string.home_suggestion_game)) {
                            prompt = gamePrompt
                        }
                        SuggestionChip(stringResource(R.string.home_suggestion_script)) {
                            prompt = scriptPrompt
                        }
                        SuggestionChip(stringResource(R.string.home_suggestion_fix)) {
                            prompt = fixPrompt
                        }
                    }

                    if (projects.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.home_recent),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        )
                        projects.take(3).forEach { project ->
                            BorderedCard(
                                onClick = { onOpenProject(project.id, null) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = project.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = project.githubRepo ?: project.localPath,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionChip(text: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(scheme.surface)
            .border(1.dp, scheme.outline, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun HomeDrawer(
    recentProjects: List<Project>,
    dark: Boolean,
    onThemeChange: (Boolean) -> Unit,
    onHome: () -> Unit,
    onProjects: () -> Unit,
    onSettings: () -> Unit,
    onProject: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .width(300.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge
        )
        Box(modifier = Modifier.padding(vertical = 8.dp))

        NavigationDrawerItem(
            label = { Text(stringResource(R.string.nav_home)) },
            icon = { Icon(Icons.Filled.Home, contentDescription = null) },
            selected = true,
            onClick = onHome
        )
        NavigationDrawerItem(
            label = { Text(stringResource(R.string.nav_projects)) },
            icon = { Icon(Icons.Filled.Folder, contentDescription = null) },
            selected = false,
            onClick = onProjects
        )

        if (recentProjects.isNotEmpty()) {
            Text(
                text = stringResource(R.string.home_recent),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp, start = 16.dp)
            )
            recentProjects.forEach { project ->
                NavigationDrawerItem(
                    label = {
                        Text(
                            text = project.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    icon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                    selected = false,
                    onClick = { onProject(project.id) }
                )
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

        NavigationDrawerItem(
            label = { Text(stringResource(R.string.settings_title)) },
            icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
            selected = false,
            onClick = onSettings
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.DarkMode, contentDescription = null)
            Text(
                text = stringResource(R.string.theme_dark_mode),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f).padding(start = 12.dp)
            )
            Switch(checked = dark, onCheckedChange = onThemeChange)
        }
        Text(
            text = stringResource(R.string.theme),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 48.dp)
        )
    }
}
