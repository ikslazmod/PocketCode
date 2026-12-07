package com.pocketagent.ui.projects

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import com.pocketagent.R

/**
 * Zawartość sheetu `new-project` (Nav Read): jedna akcja primary (pusty projekt),
 * demo jako akcja drugorzędna.
 */
@Composable
fun NewProjectSheet(
    viewModel: ProjectsViewModel,
    onCreated: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp)
    ) {
        Text(stringResource(R.string.new_project), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.project_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { viewModel.createProject(name) { onCreated(it) } },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        ) { Text(stringResource(R.string.create_empty_project)) }

        Spacer(Modifier.height(24.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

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
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        ) { Text(stringResource(R.string.create_demo)) }
    }
}
