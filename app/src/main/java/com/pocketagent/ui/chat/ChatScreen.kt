package com.pocketagent.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.R
import com.pocketagent.ui.components.PillComposer

@Composable
fun ChatScreen(viewModel: ChatViewModel, modifier: Modifier = Modifier) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streaming by viewModel.streaming.collectAsStateWithLifecycle()
    val isRunning by viewModel.isRunning.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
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
                MessageBubble(message)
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
        }
    )
}

@Composable
private fun MessageBubble(message: UiMessage) {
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
    } else if (message.content.isNotEmpty()) {
        // Assistant/tool: plain left-aligned text, code fences as cards (Figma Conversation).
        Column(modifier = Modifier.fillMaxWidth()) {
            MessageContent(message.content)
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

/** Splits content on ``` fences; odd segments are code (also while streaming, unclosed). */
private fun splitCodeFences(content: String): List<Pair<Boolean, String>> {
    val segments = content.split("```")
    return segments.mapIndexed { index, segment ->
        if (index % 2 == 1) {
            val lines = segment.removePrefix("\n").split("\n")
            val body = if (lines.isNotEmpty() && lines.first().matches(Regex("[A-Za-z0-9_+-]+"))) {
                lines.drop(1).joinToString("\n")
            } else {
                segment
            }
            true to body.trimEnd('\n')
        } else {
            false to segment
        }
    }
}

@Composable
private fun MessageContent(content: String) {
    val parts = remember(content) { splitCodeFences(content) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((isCode, text) in parts) {
            if (isCode) {
                CodeBlock(text)
            } else if (text.isNotBlank()) {
                Text(
                    text = text.trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/** Bordered code card with line-number gutter (Figma CodeBlock). */
@Composable
private fun CodeBlock(code: String) {
    val scheme = MaterialTheme.colorScheme
    val lines = code.split("\n")
    val lineStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceContainerLow)
            .border(1.dp, scheme.outline, RoundedCornerShape(16.dp))
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.width(40.dp).padding(end = 8.dp),
            horizontalAlignment = Alignment.End
        ) {
            for (i in lines.indices) {
                Text(
                    text = (i + 1).toString(),
                    style = lineStyle,
                    color = scheme.onSurfaceVariant.copy(alpha = 0.66f)
                )
            }
        }
        Column {
            for (line in lines) {
                Text(
                    text = line.ifEmpty { " " },
                    style = lineStyle,
                    color = scheme.onSurfaceVariant
                )
            }
        }
    }
}
