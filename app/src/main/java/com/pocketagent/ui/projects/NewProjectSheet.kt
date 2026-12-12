package com.pocketagent.ui.projects

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.R
import com.pocketagent.ui.components.BorderedCard

/**
 * Zawartość sheetu `new-project` (Nav Read): pusty projekt (primary), demo
 * oraz klon z GitHuba (F-11/F-12).
 */
@Composable
fun NewProjectSheet(
    viewModel: ProjectsViewModel,
    onCreated: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf<String?>(null) }

    val projectNameEmpty = stringResource(R.string.project_name_empty)
    val projectNameInvalid = stringResource(R.string.project_name_invalid)

    val repoList by viewModel.repoList.collectAsStateWithLifecycle()
    val cloning by viewModel.cloning.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp)
    ) {
        Text(stringResource(R.string.new_project), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))

        BorderedCard(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.project_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                supportingText = {
                    if (nameError != null) {
                        Text(
                            text = nameError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        nameError = projectNameEmpty
                    } else if (trimmed.contains("/") || trimmed.contains("\\") || trimmed.contains("..")) {
                        nameError = projectNameInvalid
                    } else {
                        nameError = null
                        viewModel.createProject(trimmed) { onCreated(it) }
                    }
                },
                enabled = !cloning && nameError == null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            ) { Text(stringResource(R.string.create_empty_project)) }
        }

        Spacer(Modifier.height(16.dp))

        BorderedCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.demo_workspace),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                stringResource(R.string.demo_workspace_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = { viewModel.createDemoProject { onCreated(it) } },
                enabled = !cloning,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) { Text(stringResource(R.string.create_demo)) }
        }

        Spacer(Modifier.height(16.dp))

        BorderedCard(modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.clone_from_github), style = MaterialTheme.typography.titleSmall)
        if (cloning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            Text(
                stringResource(R.string.cloning_progress),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        } else {
            when (val state = repoList) {
                is ProjectsViewModel.RepoListState.Idle -> {
                    OutlinedButton(
                        onClick = { viewModel.loadRepos() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) { Text(stringResource(R.string.show_my_repos)) }
                }
                is ProjectsViewModel.RepoListState.Loading -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
                }
                is ProjectsViewModel.RepoListState.Error -> {
                    Text(
                        stringResource(R.string.repos_error_prefix) + " " + state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    OutlinedButton(
                        onClick = { viewModel.loadRepos() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) { Text(stringResource(R.string.retry)) }
                }
                is ProjectsViewModel.RepoListState.Loaded -> {
                    if (state.repos.isEmpty()) {
                        Text(
                            stringResource(R.string.repos_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 4.dp)
                        ) {
                            items(state.repos, key = { it.id }, contentType = { "repo" }) { repo ->
                                BorderedCard(
                                    onClick = { viewModel.cloneRepo(repo) { onCreated(it) } },
                                    onClickLabel = stringResource(R.string.clone_repo, repo.fullName),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = repo.fullName,
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    val badge = if (repo.isPrivate) {
                                        stringResource(R.string.repo_private)
                                    } else {
                                        stringResource(R.string.repo_public)
                                    }
                                    Text(
                                        text = listOfNotNull(badge, repo.description).joinToString("  |  "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
