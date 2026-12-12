package com.pocketagent.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pocketagent.R
import com.pocketagent.ui.chat.ChatScreen
import com.pocketagent.ui.connectivity.ConnectivityViewModel
import com.pocketagent.ui.files.FilesScreen
import com.pocketagent.ui.home.HomeScreen
import com.pocketagent.ui.projects.ProjectsEvent
import com.pocketagent.ui.projects.ProjectsScreen
import com.pocketagent.ui.projects.ProjectsViewModel
import com.pocketagent.ui.settings.SettingsScreen
import com.pocketagent.ui.settings.SettingsViewModel
import com.pocketagent.ui.terminal.TerminalScreen
import com.pocketagent.domain.repo.ChatRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Composable
fun PocketAgentNavHost() {
    val navController = rememberNavController()
    val connectivity = hiltViewModel<ConnectivityViewModel>()
    val isConnected by connectivity.isConnected.collectAsStateWithLifecycle()
    val showOfflineBanner = !isConnected

    fun openProjectChat(projectId: String, sessionId: String, prompt: String?) {
        val route = "project/$projectId/chat?sessionId=$sessionId" +
            (if (prompt.isNullOrBlank()) "" else "&prompt=${Uri.encode(prompt)}")
        navController.navigate(route) { launchSingleTop = true }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (showOfflineBanner) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.error)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.offline_banner),
                    color = MaterialTheme.colorScheme.onError,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        NavHost(navController = navController, startDestination = "home") {
            composable("home") {
                val viewModel: ProjectsViewModel = hiltViewModel()
                val scope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
                HomeScreen(
                    viewModel = viewModel,
                    settingsViewModel = hiltViewModel(),
                    onOpenProjects = { navController.navigate("projects") },
                    onOpenSettings = { navController.navigate("settings") },
                    onOpenProject = { projectId, prompt ->
                        scope.launch {
                            val sid = viewModel.getOrCreateSessionForProject(projectId)
                            openProjectChat(projectId, sid, prompt)
                        }
                    }
                )
            }

            composable("projects") {
                val viewModel: ProjectsViewModel = hiltViewModel()
                val scope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
                LaunchedEffect(Unit) {
                    viewModel.events.collect { event ->
                        when (event) {
                            is ProjectsEvent.OpenProject ->
                                scope.launch {
                                    val sid = viewModel.getOrCreateSessionForProject(event.projectId)
                                    navController.navigate(
                                        "project/${event.projectId}/chat?sessionId=$sid"
                                    )
                                }
                        }
                    }
                }
                ProjectsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onProjectClick = { projectId ->
                        scope.launch {
                            val sid = viewModel.getOrCreateSessionForProject(projectId)
                            navController.navigate("project/$projectId/chat?sessionId=$sid")
                        }
                    },
                    onProjectCreated = { projectId ->
                        scope.launch {
                            val sid = viewModel.getOrCreateSessionForProject(projectId)
                            navController.navigate("project/$projectId/chat?sessionId=$sid") {
                                popUpTo("projects")
                            }
                        }
                    }
                )
            }

            composable(
                route = "project/{projectId}/chat?sessionId={sessionId}&prompt={prompt}",
                arguments = listOf(
                    navArgument("sessionId") {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument("prompt") {
                        type = NavType.StringType
                        defaultValue = ""
                    }
                )
            ) { backStackEntry ->
                ProjectTabs(navController, backStackEntry) {
                    ChatScreen(
                        viewModel = hiltViewModel(),
                        onModelClick = { navController.navigate("settings") },
                        modifier = Modifier
                    )
                }
            }
            composable("project/{projectId}/files") { backStackEntry ->
                val projectId = backStackEntry.arguments?.getString("projectId").orEmpty()
                ProjectTabs(navController, backStackEntry) {
                    FilesScreen(projectId = projectId, modifier = Modifier)
                }
            }
            composable("project/{projectId}/terminal") { backStackEntry ->
                ProjectTabs(navController, backStackEntry) {
                    TerminalScreen(modifier = Modifier)
                }
            }

            composable("settings") {
                SettingsScreen(
                    viewModel = hiltViewModel(),
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

private data class Tab(
    val route: String,
    val labelKey: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

/**
 * Ekran projektu bez dolnego paska: nagłówek na górze (przycisk wstecz do
 * ekranu głównego + segmenty Czat / Pliki / Terminal w stylu pigułek z
 * Figmy), treść pod spodem. `imePadding` na całej kolumnie, więc input
 * czatu siada tuż nad klawiaturą; inset status bara konsumuje nagłówek,
 * dlatego ekrany dzieci nie dodają własnego `statusBarsPadding`.
 */
@Composable
private fun ProjectTabs(
    navController: NavController,
    backStackEntry: androidx.navigation.NavBackStackEntry,
    content: @Composable () -> Unit
) {
    val projectId = backStackEntry.arguments?.getString("projectId").orEmpty()
    val tabs = listOf(
        Tab("project/$projectId/chat", "chat", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat),
        Tab("project/$projectId/files", "files", Icons.Filled.Code, Icons.Outlined.Code),
        Tab("project/$projectId/terminal", "terminal", Icons.Filled.Terminal, Icons.Outlined.Terminal)
    )
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    navController.navigate("home") {
                        popUpTo("home") { inclusive = false }
                        launchSingleTop = true
                    }
                }
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back)
                )
            }
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = currentRoute == "project/$projectId/${tab.route.substringAfterLast("/")}"
                    ProjectTabPill(
                        label = tabLabel(tab.labelKey),
                        icon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        selected = selected,
                        onClick = { selectTab(navController, projectId, tab.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        Box(modifier = Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun ProjectTabPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(if (selected) scheme.primaryContainer else scheme.surface)
            .border(
                1.dp,
                if (selected) scheme.primary else scheme.outline,
                CircleShape
            )
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}

private fun selectTab(navController: NavController, projectId: String, route: String) {
    navController.navigate(route) { launchSingleTop = true }
}

@Composable
private fun tabLabel(key: String): String = when (key) {
    "files" -> stringResource(R.string.tab_files)
    "terminal" -> stringResource(R.string.tab_terminal)
    else -> stringResource(R.string.tab_chat)
}
