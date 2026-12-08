package com.pocketagent.ui.terminal

import android.util.Log
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.widget.Toast
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.R
import com.pocketagent.terminal.TerminalManager

private data class QuickKey(val label: String, val description: String, val code: String)

private val quickKeys = listOf(
    QuickKey("Esc", "Escape", "\u001b"),
    QuickKey("Tab", "Tab", "\t"),
    QuickKey("Ctrl", "Control", ""),
    QuickKey("←", "Strzałka w lewo", "\u001b[D"),
    QuickKey("→", "Strzałka w prawo", "\u001b[C"),
    QuickKey("↑", "Strzałka w górę", "\u001b[A"),
    QuickKey("↓", "Strzałka w dół", "\u001b[B")
)

@Composable
fun TerminalScreen(
    modifier: Modifier = Modifier,
    manager: TerminalManager = hiltViewModel<TerminalViewModel>().manager
) {
    val sessions by manager.sessions.collectAsStateWithLifecycle()
    val activeId by manager.activeSessionId.collectAsStateWithLifecycle()
    var output by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }

    // Context captured once per screen instance — must stay inside @Composable
    val ctx = LocalContext.current

    val active = sessions.find { it.id == activeId }

    LaunchedEffect(activeId) {
        active?.let { session ->
            session.output.collect { chunk ->
                output += chunk
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Pasek sesji (F-81)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            sessions.forEach { session ->
                TextButton(
                    onClick = { manager.setActive(session.id) },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
            IconButton(
                onClick = { 
                    try { manager.openSession("/") }
                    catch (e: Exception) {
                        Log.e("TerminalScreen", "Failed to open terminal session", e)
                        Toast.makeText(
                            ctx,
                            "Nie można utworzyć sesji: ${e.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.cd_new_terminal_session))
            }
        }

        // Wyjście terminala
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (output.isEmpty()) {
                Text(
                    text = if (sessions.isEmpty()) {
                        stringResource(R.string.terminal_empty_no_sessions)
                    } else {
                        stringResource(R.string.terminal_empty_ready)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                )
            } else {
                Text(
                    text = output,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp)
                )
            }
        }

        // Quick-keys (F-82) — scroll poziomy, żeby nie ucinały się przy większej czcionce
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            quickKeys.forEach { key ->
                TextButton(
                    onClick = { active?.write(key.code) },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(key.label, fontFamily = FontFamily.Monospace)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(stringResource(R.string.terminal_input_hint)) },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                singleLine = true
            )
            IconButton(
                onClick = {
                    active?.write(input + "\n")
                    input = ""
                },
                modifier = Modifier.padding(start = 4.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.cd_send_command))
            }
        }
    }
}
