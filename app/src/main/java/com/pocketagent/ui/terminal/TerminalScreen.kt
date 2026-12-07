package com.pocketagent.ui.terminal

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.terminal.TerminalManager

@Composable
fun TerminalScreen(
    modifier: Modifier = Modifier,
    manager: TerminalManager = hiltViewModel<TerminalViewModel>().manager
) {
    val sessions by manager.sessions.collectAsStateWithLifecycle()
    val activeId by manager.activeSessionId.collectAsStateWithLifecycle()
    var output by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }

    val active = sessions.find { it.id == activeId }

    LaunchedEffect(activeId) {
        active?.let { session ->
            session.output.collect { chunk ->
                output += chunk
            }
        }
    }

    Column(modifier = modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()) {
        // Pasek sesji (F-81)
        Row(modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(8.dp)) {
            sessions.forEach { session ->
                TextButton(onClick = { manager.setActive(session.id) }) {
                    Text(
                        text = session.title + if (session.id == activeId) " ●" else "",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
            TextButton(onClick = { manager.openSession("/") }) { Text("+") }
        }

        // Wyjście terminala
        Text(
            text = output,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(8.dp)
        )

        // Wejście + quick-keys (F-82)
        Row(modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)) {
            listOf("Esc", "Tab", "Ctrl", "←", "→", "↑", "↓").forEach { key ->
                TextButton(onClick = {
                    val code = when (key) {
                        "Esc" -> "\u001b"
                        "Tab" -> "\t"
                        "Ctrl" -> "" // modifier — w pełnej wersji klawiatura stanowa
                        "←" -> "\u001b[D"
                        "→" -> "\u001b[C"
                        "↑" -> "\u001b[A"
                        "↓" -> "\u001b[B"
                        else -> ""
                    }
                    active?.write(code)
                }) { Text(key) }
            }
        }
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            placeholder = { Text("polecenie…") },
            trailingIcon = {
                TextButton(onClick = {
                    active?.write(input + "\n")
                    input = ""
                }) { Text("⏎") }
            }
        )
    }
}
