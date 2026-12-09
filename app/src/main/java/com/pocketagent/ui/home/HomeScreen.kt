package com.pocketagent.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.R
import com.pocketagent.domain.model.Project
import com.pocketagent.ui.components.BorderedCard
import com.pocketagent.ui.components.PillComposer
import com.pocketagent.ui.projects.ProjectsViewModel
import com.pocketagent.ui.settings.SettingsViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// TODO(onboarding): docelowo imię użytkownika pytamy przy pierwszym uruchomieniu
// i zapisujemy w ustawieniach; na razie wpisane na sztywno.
private const val HOME_DISPLAY_NAME = "Michał"

/**
 * Ekran startowy: powitanie z imieniem, dwurzędowe pole nowego czatu pośrodku
 * (pill composer jak w Figma MessageComposer; w dolnym rzędzie mikrofon —
 * na razie nieaktywny — i chip bieżącego modelu z Ustawień), hamburger menu
 * z nawigacją (zagnieżdżona lista ostatnich projektów, Ustawienia, przełącznik
 * trybu ciemnego), szybki przełącznik jasny/ciemny w prawym górnym rogu oraz
 * przeciągany palcem panel ostatnich projektów przyklejony na dole ekranu,
 * domyślnie zwinięty do widocznego fragmentu z uchwytem.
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
    val modelName by settingsViewModel.model.collectAsStateWithLifecycle()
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
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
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
                        text = stringResource(R.string.home_greeting, HOME_DISPLAY_NAME),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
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
                        modifier = Modifier.fillMaxWidth(),
                        leadingBottomActions = {
                            // Mikrofon: miejsce na przyszłe wprowadzanie głosowe (STT);
                            // na razie wyszarzony i nieaktywny.
                            IconButton(onClick = {}, enabled = false) {
                                Icon(
                                    Icons.Filled.Mic,
                                    contentDescription = stringResource(R.string.cd_voice_input)
                                )
                            }
                            ModelChip(modelName = modelName, onClick = onOpenSettings)
                        }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val gamePrompt = stringResource(R.string.home_prompt_game)
                        val scriptPrompt = stringResource(R.string.home_prompt_script)
                        val websitePrompt = stringResource(R.string.home_prompt_website)
                        val fixPrompt = stringResource(R.string.home_prompt_fix)
                        SuggestionChip(stringResource(R.string.home_suggestion_game)) {
                            prompt = gamePrompt
                        }
                        SuggestionChip(stringResource(R.string.home_suggestion_script)) {
                            prompt = scriptPrompt
                        }
                        SuggestionChip(stringResource(R.string.home_suggestion_website)) {
                            prompt = websitePrompt
                        }
                        SuggestionChip(stringResource(R.string.home_suggestion_fix)) {
                            prompt = fixPrompt
                        }
                    }

                }
            }
        }

        RecentProjectsSheet(
            projects = projects,
            onOpenProject = { id -> onOpenProject(id, null) },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
        }
    }
}

/**
 * Przeciągany palcem panel ostatnich projektów (jak arkusz udostępniania
 * w Androidzie): przyklejony na dole ekranu, domyślnie zwinięty tak, że widać
 * tylko fragment z uchwytem do chwycenia — panelu nie da się schować
 * całkowicie. Przesunięcie uchwytu w górę rozwija panel nad ekranem
 * głównym (wtedy widać napis „Ostatnie projekty” i listę), w dół zwija go
 * z powrotem do fragmentu. Bez projektów w rozwiniętym panelu pokazujemy
 * informację, co się tu pojawi po utworzeniu pierwszego projektu.
 */
@Composable
private fun RecentProjectsSheet(
    projects: List<Project>,
    onOpenProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val expandLabel = stringResource(R.string.cd_expand_recent)
    val collapseLabel = stringResource(R.string.cd_collapse_recent)
    // 0 = zwinięty do widocznego fragmentu, 1 = rozwinięty.
    val sheetAnim = remember { Animatable(0f) }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val expandedHeight = maxHeight * 0.62f
        val peekHeight = 76.dp
        val rangePx = with(LocalDensity.current) { (expandedHeight - peekHeight).toPx() }
        val expanded = sheetAnim.value > 0.5f
        val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        val dragState = rememberDraggableState { delta ->
            scope.launch {
                sheetAnim.snapTo((sheetAnim.value - delta / rangePx).coerceIn(0f, 1f))
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(expandedHeight)
                .offset { IntOffset(0, ((1f - sheetAnim.value) * rangePx).roundToInt()) }
                .shadow(12.dp, shape)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(peekHeight)
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Vertical,
                        onDragStopped = {
                            scope.launch {
                                sheetAnim.animateTo(
                                    if (sheetAnim.value > 0.35f) 1f else 0f,
                                    spring()
                                )
                            }
                        }
                    )
                    .clickable {
                        scope.launch {
                            sheetAnim.animateTo(if (expanded) 0f else 1f, spring())
                        }
                    }
                    .semantics {
                        contentDescription = if (expanded) collapseLabel else expandLabel
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                )
            }
            // Treść zawsze złożona w panelu (poniżej uchwytu): wysuwa się
            // z dołu ekranu razem z przesuwaniem panelu, bez pojawiania się
            // dopiero po przekroczeniu progu rozwinięcia.
            Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .semantics { if (!expanded) invisibleToUser() },
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_recent),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    if (projects.isEmpty()) {
                        Text(
                            text = stringResource(R.string.home_recent_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        projects.take(3).forEach { project ->
                            BorderedCard(
                                onClick = { onOpenProject(project.id) },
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
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSurfaceVariant
        )
    }
}

/** Chip bieżącego modelu LLM w dolnym rzędzie pola czatu; klik otwiera Ustawienia. */
@Composable
private fun ModelChip(modelName: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .widthIn(max = 200.dp)
            .clip(CircleShape)
            .border(1.dp, scheme.outline, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = modelName.ifBlank { stringResource(R.string.model) },
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 140.dp)
        )
        Icon(
            imageVector = Icons.Filled.ArrowDropDown,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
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
