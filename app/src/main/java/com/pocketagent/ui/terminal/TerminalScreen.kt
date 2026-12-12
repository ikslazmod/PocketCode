package com.pocketagent.ui.terminal

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import android.widget.Toast
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.R
import com.pocketagent.terminal.TerminalManager
import com.pocketagent.ui.components.BorderedCard
import com.pocketagent.ui.components.PillComposer

private data class QuickKey(val label: String, val description: String, val code: String)

private class PtyGridSize {
    var columns: Int = 0
    var rows: Int = 0
}

private const val MAX_PTY_COLUMNS = 500
private const val MAX_PTY_ROWS = 200
private const val MAX_OUTPUT_CHARS = 10_000

private val quickKeys = listOf(
    QuickKey("Esc", "Escape", "\u001b"),
    QuickKey("Tab", "Tab", "\t"),
    QuickKey("Ctrl", "Control", ""),
    QuickKey("Lewo", "Strzałka w lewo", "\u001b[D"),
    QuickKey("Prawo", "Strzałka w prawo", "\u001b[C"),
    QuickKey("Góra", "Strzałka w górę", "\u001b[A"),
    QuickKey("Dół", "Strzałka w dół", "\u001b[B")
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
    val currentActive by rememberUpdatedState(active)

    val textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val cellSize = remember(textStyle, density, textMeasurer) {
        textMeasurer.measure("M", style = textStyle).size
    }
    val gridSize = remember { PtyGridSize() }

    LaunchedEffect(activeId) {
        val session = currentActive ?: return@LaunchedEffect
        if (gridSize.columns > 0 && gridSize.rows > 0) {
            session.resize(gridSize.columns, gridSize.rows)
        }
        session.output.collect { chunk ->
            output = (output + chunk).takeLast(MAX_OUTPUT_CHARS)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Pasek sesji (F-81) jako pigułki w stylu Figmy
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sessions.forEach { session ->
                val selected = session.id == activeId
                val scheme = MaterialTheme.colorScheme
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .background(if (selected) scheme.primaryContainer else scheme.surface)
                        .border(
                            1.dp,
                            if (selected) scheme.primary else scheme.outline,
                            CircleShape
                        )
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { manager.setActive(session.id) }
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant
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

        // Wyjście terminala w obramowanej karcie (jak CodeBlock w czacie)
        BorderedCard(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(8.dp)
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    val cols = (size.width / cellSize.width).coerceIn(1, MAX_PTY_COLUMNS)
                    val rows = (size.height / cellSize.height).coerceIn(1, MAX_PTY_ROWS)
                    if (gridSize.columns != cols || gridSize.rows != rows) {
                        gridSize.columns = cols
                        gridSize.rows = rows
                        currentActive?.resize(cols, rows)
                    }
                }
        ) {
            if (output.isEmpty()) {
                Text(
                    text = if (sessions.isEmpty()) {
                        stringResource(R.string.terminal_empty_no_sessions)
                    } else {
                        stringResource(R.string.terminal_empty_ready)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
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
                )
            }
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

        PillComposer(
            value = input,
            onValueChange = { input = it },
            placeholder = stringResource(R.string.terminal_input_hint),
            onSend = {
                active?.write(input + "\n")
                input = ""
            },
            sendContentDescription = stringResource(R.string.cd_send_command),
            sendEnabled = true,
            sendIcon = Icons.AutoMirrored.Filled.Send,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
    }
}
