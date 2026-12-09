package com.pocketagent.ui.files

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.R
import com.pocketagent.ui.components.BorderedCard
import com.pocketagent.ui.components.StatusPill

/**
 * Ekran Pliki/Git w kartach z obramowaniem (ten sam [BorderedCard] co
 * projekty i ustawienia): gałąź i remote, lista zmian jako wiersze-karty,
 * commit na dole. Bez własnego `statusBarsPadding` - inset konsumuje
 * nagłówek projektu w `ProjectTabs`.
 */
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
    val remoteUrl by viewModel.remoteUrl.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()

    var remoteInput by remember { mutableStateOf("") }

    val context = LocalContext.current

    LaunchedEffect(projectId) { viewModel.load(projectId) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            val text = when (msg) {
                FilesMessage.COMMITTED -> context.getString(R.string.snackbar_committed)
                FilesMessage.PUSHED -> context.getString(R.string.snackbar_pushed)
                FilesMessage.NO_TOKEN -> context.getString(R.string.error_no_github_token)
                FilesMessage.NO_REMOTE -> context.getString(R.string.error_no_remote)
                FilesMessage.REMOTE_SAVED -> context.getString(R.string.snackbar_remote_saved)
                FilesMessage.PULLED -> context.getString(R.string.snackbar_pulled)
                FilesMessage.UP_TO_DATE -> context.getString(R.string.snackbar_up_to_date)
                FilesMessage.FILE_SAVED -> context.getString(R.string.snackbar_file_saved)
            }
            snackbarHostState.showSnackbar(text)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { scaffoldPadding ->
    val editorState = editor
    if (editorState != null) {
        FileEditorPane(
            path = editorState.path,
            content = editorState.content,
            busy = busy,
            error = error,
            onBack = { viewModel.closeFile() },
            onContentChange = { viewModel.onEditorContentChange(it) },
            onSave = { viewModel.saveFile(projectId) },
            modifier = modifier
                .fillMaxSize()
                .padding(scaffoldPadding)
                .padding(16.dp)
        )
    } else {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(scaffoldPadding)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BorderedCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.git_branch, status?.branch ?: "…"),
                style = MaterialTheme.typography.titleMedium
            )

            val currentRemote = remoteUrl
            var editingRemote by remember(currentRemote) { mutableStateOf(currentRemote == null) }
            if (status == null) {
                // Status/remote jeszcze się ładuje — nie pokazujemy formularza "brak remote".
            } else if (currentRemote == null || editingRemote) {
                Text(
                    stringResource(R.string.remote_missing_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
                OutlinedTextField(
                    value = remoteInput,
                    onValueChange = { remoteInput = it },
                    label = { Text(stringResource(R.string.remote_url_label)) },
                    placeholder = { Text(stringResource(R.string.remote_url_placeholder)) },
                    enabled = !busy,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            viewModel.saveRemote(projectId, remoteInput)
                            remoteInput = ""
                        },
                        enabled = !busy && remoteInput.isNotBlank()
                    ) { Text(stringResource(R.string.remote_save)) }
                    if (currentRemote != null) {
                        OutlinedButton(
                            onClick = { editingRemote = false; remoteInput = "" },
                            enabled = !busy
                        ) { Text(stringResource(R.string.cancel)) }
                    }
                }
            } else {
                Text(
                    currentRemote,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clickable(onClickLabel = stringResource(R.string.remote_edit)) {
                            remoteInput = currentRemote
                            editingRemote = true
                        }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.refresh(projectId) },
                    enabled = !busy
                ) { Text(stringResource(R.string.git_refresh)) }
                OutlinedButton(
                    onClick = { viewModel.pull(projectId) },
                    enabled = !busy && currentRemote != null
                ) { Text(stringResource(R.string.git_pull)) }
            }

            if (busy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        }

        val changes = status?.changes ?: emptyList()
        val files = status?.files ?: emptyList()
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 4.dp)
        ) {
            item(key = "changes-header", contentType = { "header" }) {
                Text(
                    stringResource(R.string.git_changes),
                    style = MaterialTheme.typography.titleSmall
                )
            }
            if (changes.isEmpty()) {
                item(key = "no-changes", contentType = { "empty" }) {
                    BorderedCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(R.string.git_no_changes),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(changes, key = { "change:${it.path}:${it.status}" }, contentType = { "git-change" }) { change ->
                    BorderedCard(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(text = change.status.uppercase())
                            Text(
                                text = change.path,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 12.dp)
                            )
                        }
                    }
                }
            }
            item(key = "files-header", contentType = { "header" }) {
                Text(
                    stringResource(R.string.project_files),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            if (files.isEmpty()) {
                item(key = "no-files", contentType = { "empty" }) {
                    BorderedCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(R.string.files_empty),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(files, key = { "file:$it" }, contentType = { "project-file" }) { path ->
                    val isDirectory = path.endsWith("/")
                    BorderedCard(
                        onClick = if (isDirectory) null else { { viewModel.openFile(projectId, path) } },
                        onClickLabel = if (isDirectory) null else stringResource(R.string.file_open),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = path,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        BorderedCard(modifier = Modifier.fillMaxWidth()) {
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
    }
}

/** Edytor pojedynczego pliku projektu: treść mono, zapis do Room nie trafia — prosto na dysk przez repo. */
@Composable
private fun FileEditorPane(
    path: String,
    content: String,
    busy: Boolean,
    error: String?,
    onBack: () -> Unit,
    onContentChange: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, enabled = !busy) {
                Text(stringResource(R.string.files_back))
            }
        }
        Text(
            text = path,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        BorderedCard(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(8.dp)
        ) {
            OutlinedTextField(
                value = content,
                onValueChange = onContentChange,
                enabled = !busy,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxSize()
            )
        }
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (busy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        Button(
            onClick = onSave,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.file_save)) }
    }
}
