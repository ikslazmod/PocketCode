package com.pocketagent.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pocketagent.R
import com.pocketagent.ui.chat.ChatScreen
import com.pocketagent.ui.files.FilesScreen
import com.pocketagent.ui.projects.ProjectsEvent
import com.pocketagent.ui.projects.ProjectsScreen
import com.pocketagent.ui.projects.ProjectsViewModel
import com.pocketagent.ui.settings.SettingsScreen
import com.pocketagent.ui.terminal.TerminalScreen

@Composable
fun PocketAgentNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "projects") {
        composable("projects") {
            val viewModel: ProjectsViewModel = hiltViewModel()
            LaunchedEffect(Unit) {
                viewModel.events.collect { event ->
                    when (event) {
                        is ProjectsEvent.OpenProject ->
                            navController.navigate("project/${event.projectId}/chat")
                    }
                }
            }
            ProjectsScreen(
                viewModel = viewModel,
                onProjectClick = { navController.navigate("project/$it/chat") },
                onProjectCreated = { projectId ->
                    navController.navigate("project/$projectId/chat") {
                        popUpTo("projects")
                    }
                },
                onSettingsClick = { navController.navigate("settings") }
            )
        }

        composable("project/{projectId}/chat") { backStackEntry ->
            ProjectTabs(navController, backStackEntry) {
                ChatScreen(viewModel = hiltViewModel(), modifier = Modifier)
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

private data class Tab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
private fun ProjectTabs(
    navController: NavController,
    backStackEntry: androidx.navigation.NavBackStackEntry,
    content: @Composable () -> Unit
) {
    val projectId = backStackEntry.arguments?.getString("projectId").orEmpty()
    val tabs = listOf(
        Tab("project/$projectId/chat", "chat", Icons.Filled.Chat, Icons.Outlined.Chat),
        Tab("project/$projectId/files", "files", Icons.Filled.Code, Icons.Outlined.Code),
        Tab("project/$projectId/terminal", "terminal", Icons.Filled.Terminal, Icons.Outlined.Terminal)
    )
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route

    // R3.1/R2.5: bottom bar na compact, rail na medium/expanded.
    val widthClass = LocalWindowWidthSizeClass.current
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    if (widthClass == WindowWidthSizeClass.Compact) {
        // Column zamiast Scaffold: content rezerwuje miejsce na bottomBar przez weight(1f).
        // imePadding na całej kolumnie — przy otwartej klawiaturze input siada tuż nad nią.
        // Bottom bar chowa się, gdy klawiatura jest widoczna (zabiera tylko miejsce).
        Column(modifier = Modifier.fillMaxSize().imePadding()) {
            Box(modifier = Modifier.weight(1f)) { content() }
            if (!keyboardVisible) NavigationBar {
                tabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = { selectTab(navController, projectId, tab.route) },
                        icon = {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tabLabel(tab.label)
                            )
                        },
                        label = { Text(tabLabel(tab.label)) }
                    )
                }
            }
        }
    } else {
        Row(modifier = Modifier.fillMaxSize().imePadding()) {
            NavigationRail {
                tabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationRailItem(
                        selected = selected,
                        onClick = { selectTab(navController, projectId, tab.route) },
                        icon = {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label
                            )
                        },
                        label = { Text(tab.label) }
                    )
                }
            }
            Box(modifier = Modifier.weight(1f)) { content() }
        }
    }
}

private fun selectTab(navController: NavController, projectId: String, route: String) {
    navController.navigate(route) {
        popUpTo("project/$projectId/chat") { inclusive = false }
        launchSingleTop = true
    }
}

@Composable
private fun tabLabel(key: String): String = when (key) {
    "files" -> stringResource(R.string.tab_files)
    "terminal" -> stringResource(R.string.tab_terminal)
    else -> stringResource(R.string.tab_chat)
}
