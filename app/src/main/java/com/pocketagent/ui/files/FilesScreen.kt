package com.pocketagent.ui.files

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.R

@Composable
fun FilesScreen(
    projectId: String,
    modifier: Modifier = Modifier,
    viewModel: FilesViewModel = hiltViewModel()
) {
    val status by viewModel.gitStatus.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.commitMessage.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    val context = LocalContext.current

    LaunchedEffect(projectId) { viewModel.load(projectId) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            val text = when (msg) {
                FilesMessage.COMMITTED -> context.getString(R.string.snackbar_committed)
                FilesMessage.PUSHED -> context.getString(R.string.snackbar_pushed)
                FilesMessage.NO_TOKEN -> context.getString(R.string.error_no_github_token)
            }
            snackbarHostState.showSnackbar(text)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { scaffoldPadding ->
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(scaffoldPadding)
            .padding(16.dp)
    ) {
        Text(stringResource(R.string.git_branch, status?.branch ?: "…"), style = MaterialTheme.typography.titleMedium)

        if (busy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        }

        if (status?.changes?.isEmpty() == true) {
            Text(
                stringResource(R.string.git_no_changes),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }

        val changes = status?.changes ?: emptyList()
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(changes, key = { it.path }) { change ->
                Text(
                    text = "${change.status.uppercase()}  ${change.path}",
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        OutlinedTextField(
            value = message,
            onValueChange = { viewModel.commitMessage.value = it },
            label = { Text(stringResource(R.string.commit_message)) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { viewModel.commit(projectId) },
                enabled = !busy && message.isNotBlank()
            ) { Text(stringResource(R.string.commit)) }
            OutlinedButton(
                onClick = { viewModel.commitAndPush(projectId) },
                enabled = !busy && message.isNotBlank()
            ) { Text(stringResource(R.string.commit_push)) }
        }
    }
    }
}
