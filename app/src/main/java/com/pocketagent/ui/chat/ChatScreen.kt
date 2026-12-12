package com.pocketagent.ui.chat

import android.content.ClipboardManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import com.pocketagent.R
import com.pocketagent.ui.components.BorderedCard
import com.pocketagent.ui.components.PillComposer
import com.pocketagent.ui.settings.SettingsViewModel

@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    onModelClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streaming by viewModel.streaming.collectAsStateWithLifecycle()
    val isRunning by viewModel.isRunning.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val modelName by settingsViewModel.model.collectAsStateWithLifecycle()
    val toolResultsCollapsed by settingsViewModel.toolResultsCollapsed.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val all = remember(messages, streaming) {
        val s = streaming
        if (s != null) messages + s else messages
    }

    LaunchedEffect(all.size) {
        if (all.isNotEmpty()) listState.animateScrollToItem(all.size - 1)
    }

    // Prompt z ekranu głównego wysyła ChatViewModel w init (dokładnie raz).
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
    Column(modifier = Modifier.fillMaxHeight().widthIn(max = 840.dp)) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(all, key = { it.id }, contentType = { "message" }) { message ->
                MessageBubble(message, viewModel, toolResultsCollapsed)
            }
        }
        if (error != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = error!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { viewModel.dismissError() }) { Text(stringResource(R.string.ok)) }
            }
        }
        Composer(
            input = input,
            onInputChange = { input = it },
            isRunning = isRunning,
            onSend = {
                viewModel.send(input)
                input = ""
            },
            onStop = { viewModel.stop() },
            onModelClick = onModelClick,
            modelName = modelName,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
    }
}

/**
 * Pill composer czatu na wspólnym [PillComposer] (Figma MessageComposer):
 * gdy agent działa, przycisk wysyłki zastępuje przycisk Stop.
 */
@Composable
private fun Composer(
    input: String,
    onInputChange: (String) -> Unit,
    isRunning: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onModelClick: () -> Unit,
    modelName: String,
    modifier: Modifier = Modifier
) {
    PillComposer(
        value = input,
        onValueChange = onInputChange,
        placeholder = stringResource(R.string.chat_input_hint),
        onSend = onSend,
        sendContentDescription = stringResource(R.string.send),
        modifier = modifier.fillMaxWidth(),
        trailing = if (isRunning) {
            {
                TextButton(onClick = onStop, modifier = Modifier.padding(end = 8.dp)) {
                    Text(stringResource(R.string.stop))
                }
            }
        } else {
            null
        },
        leadingBottomActions = {
            // Mikrofon: miejsce na przyszłe wprowadzanie głosowe (STT); na razie wyszarzony i nieaktywny.
            IconButton(onClick = {}, enabled = false) {
                Icon(Icons.Filled.Mic, contentDescription = stringResource(R.string.cd_voice_input))
            }
            ModelChip(modelName = modelName, onClick = onModelClick)
        }
    )
}

/** Chip bieżącego modelu LLM w dolnym rzędzie pola czatu; klik otwiera Ustawienia. */
@Composable
private fun ModelChip(modelName: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .widthIn(max = 200.dp)
            .clip(CircleShape)
            .border(1.dp, scheme.outline, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = modelName.ifBlank { stringResource(R.string.model) },
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 140.dp)
        )
        Icon(
            imageVector = Icons.Filled.ArrowDropDown,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun copyToClipboard(text: String, context: Context) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("PocketCode", text))
}

private fun shareText(text: String, context: Context) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.share)))
}

/** Przyciski akcji pod odpowiedzią agenta: Kopiuj, Udostępnij, Ponów zapytanie. */
@Composable
private fun ActionButtons(message: UiMessage, viewModel: ChatViewModel, context: Context) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        TextButton(onClick = { copyToClipboard(message.content, context) }) {
            Text(stringResource(R.string.cd_copy))
        }
        TextButton(onClick = { shareText(message.content, context) }) {
            Text(stringResource(R.string.cd_share))
        }
        TextButton(onClick = { viewModel.resendLastUserPrompt() }) {
            Text(stringResource(R.string.cd_resend))
        }
    }
}

@Composable
private fun MessageBubble(message: UiMessage, viewModel: ChatViewModel, toolResultsCollapsed: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val isUser = message.role == "user"
    val isTool = message.role == "tool"

    if (isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(scheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
            }
        }
    } else if (isTool && toolResultsCollapsed && message.content.isNotEmpty()) {
        // Wynik narzędzia zwinięty domyślnie — rozwijany po kliknięciu.
        var expanded by remember(message.id) { mutableStateOf(false) }
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
                Text(
                    text = message.toolCalls.firstOrNull() ?: stringResource(R.string.tool_result),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!expanded) {
                    TextButton(onClick = { expanded = true }) {
                        Text(stringResource(R.string.tool_result_expand))
                    }
                } else {
                    TextButton(onClick = { expanded = false }) {
                        Text(stringResource(R.string.tool_result_collapse))
                    }
                }
            }
            if (expanded) {
                Divider()
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Divider()
            }
        }
    } else if (message.content.isNotEmpty()) {
        // Assistant/tool: Markdown render + przyciski akcji pod odpowiedzią agenta.
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            for (segment in parseMarkdown(message.content)) {
                renderMarkdownSegment(segment)
            }
            if (message.role == "assistant") {
                ActionButtons(message, viewModel, LocalContext.current)
            }
        }
    }

    for (toolLine in message.toolCalls) {
        Text(
            text = toolLine,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = if (isTool) scheme.error else scheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp)
        )
    }
}

@Composable
private fun renderMarkdownSegment(segment: MarkdownSegment) {
    when (segment) {
        is MarkdownSegment.Paragraph -> {
            renderInlineRow(
                segment.inlines,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface
                )
            )
        }
        is MarkdownSegment.Heading -> {
            val style = when (segment.level) {
                1 -> MaterialTheme.typography.headlineLarge
                2 -> MaterialTheme.typography.headlineMedium
                3 -> MaterialTheme.typography.headlineSmall
                else -> MaterialTheme.typography.titleMedium
            }.copy(color = MaterialTheme.colorScheme.onSurface)
            renderInlineRow(
                segment.inlines,
                style = style
            )
        }
        is MarkdownSegment.ListItem -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (segment.checked != null) {
                    Checkbox(
                        checked = segment.checked == true,
                        onCheckedChange = null
                    )
                } else {
                    Text(
                        text = "\u2022",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                renderInlineRow(
                    segment.inlines,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        is MarkdownSegment.CodeBlock -> CodeBlock(segment.code, segment.lang)
        is MarkdownSegment.Table -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                // Nagłówek
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    for (header in segment.headers) {
                        Text(
                            text = header,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                        )
                    }
                }
                // Wiersze danych
                for (row in segment.rows) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        for (cell in row) {
                            Text(
                                text = cell,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                            )
                        }
                    }
                    Divider()
                }
            }
        }
        is MarkdownSegment.HorizontalRule -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
                    .padding(vertical = 4.dp)
            )
        }
        is MarkdownSegment.BlankLine -> {
            // Puste linie nie dodają widocznej przerwy — odstępy reguluje Column
        }
    }
}

@Composable
private fun CodeBlock(code: String, lang: String?) {
    val lines = code.split("\n")
    val lineStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
    BorderedCard(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        if (lang != null) {
            Text(
                text = lang,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(bottom = 4.dp, start = 8.dp).align(Alignment.Start)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.width(40.dp).padding(end = 8.dp),
                horizontalAlignment = Alignment.End
            ) {
                for (i in lines.indices) {
                    Text(
                        text = (i + 1).toString(),
                        style = lineStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.66f)
                    )
                }
            }
            Column {
                for (line in lines) {
                    Text(
                        text = line.ifEmpty { " " },
                        style = lineStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
