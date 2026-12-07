package com.pocketagent.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pocketagent.ui.chat.ChatScreen
import com.pocketagent.ui.files.FilesScreen
import com.pocketagent.ui.projects.NewProjectScreen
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
                onSettingsClick = { navController.navigate("settings") },
                onNewProjectClick = { navController.navigate("new-project") }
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

        composable("new-project") {
            NewProjectScreen { projectId ->
                navController.navigate("project/$projectId/chat") {
                    popUpTo("projects")
                }
            }
        }
        composable("settings") { SettingsScreen(viewModel = hiltViewModel()) }
    }
}

@Composable
private fun ProjectTabs(
    navController: NavController,
    backStackEntry: androidx.navigation.NavBackStackEntry,
    content: @Composable () -> Unit
) {
    val projectId = backStackEntry.arguments?.getString("projectId").orEmpty()
    val tabs: List<Triple<String, String, androidx.compose.ui.graphics.vector.ImageVector>> = listOf(
        Triple("project/$projectId/chat", "Czat", Icons.Default.Chat),
        Triple("project/$projectId/files", "Pliki", Icons.Default.Code),
        Triple("project/$projectId/terminal", "Terminal", Icons.Default.Terminal)
    )
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route

    // Column zamiast Scaffold: content rezerwuje miejsce na bottomBar przez weight(1f).
    // imePadding na całej kolumnie — przy otwartej klawiaturze input siada tuż nad nią.
    // Bottom bar chowa się, gdy klawiatura jest widoczna (zabiera tylko miejsce).
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        Box(modifier = Modifier.weight(1f)) { content() }
        if (!keyboardVisible) NavigationBar {
            tabs.forEach { (route, label, icon) ->
                NavigationBarItem(
                    selected = currentRoute == route,
                    onClick = {
                        navController.navigate(route) {
                            popUpTo("project/$projectId/chat") { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    icon = { Icon(icon, contentDescription = label) },
                    label = { Text(label) }
                )
            }
        }
    }
}
