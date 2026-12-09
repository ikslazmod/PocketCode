package com.pocketagent.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

/**
 * Karta w stylu Figmy (CodeBlock / Card): obramowanie 1dp [outline],
 * promień 16dp, tło [surface]. Ten sam komponent na wszystkich ekranach.
 */
@Composable
fun BorderedCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var cardModifier = modifier
        .clip(RoundedCornerShape(16.dp))
        .background(scheme.surface)
        .border(1.dp, scheme.outline, RoundedCornerShape(16.dp))
    if (onClick != null) {
        cardModifier = cardModifier.clickable(onClickLabel = onClickLabel, onClick = onClick)
    }
    Column(modifier = cardModifier.padding(contentPadding), content = content)
}

/**
 * Pill composer (Figma MessageComposer): bezramkowy text field w obramowanym
 * pojemniku o promieniu 24dp i okrągły przycisk wysyłki (domyślnie strzałka
 * w górę, jak w Figma). Akcent tylko na przycisk wysyłki, gdy tekst jest
 * gotowy do wysłania. Zastąp [trailing], gdy akcja po prawej ma być inna
 * (np. Stop w czacie).
 */
@Composable
fun PillComposer(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSend: () -> Unit,
    sendContentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    sendEnabled: Boolean = value.isNotBlank(),
    sendIcon: ImageVector = Icons.Filled.ArrowUpward,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    singleLine: Boolean = false,
    maxLines: Int = 5,
    trailing: (@Composable () -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val canSend = enabled && sendEnabled
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(scheme.surface)
            .border(1.dp, scheme.outline, RoundedCornerShape(24.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text(placeholder) },
            enabled = enabled,
            singleLine = singleLine,
            maxLines = maxLines,
            textStyle = textStyle,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                disabledBorderColor = Color.Transparent
            )
        )
        if (trailing != null) {
            trailing()
        } else {
            Box(
                modifier = Modifier.padding(end = 8.dp).size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (canSend) scheme.primary else scheme.surfaceVariant)
                )
                IconButton(
                    onClick = onSend,
                    enabled = canSend,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = sendIcon,
                        contentDescription = sendContentDescription,
                        tint = if (canSend) scheme.onPrimary
                        else scheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }
        }
    }
}

/** Mała etykieta-pigułka (status gita, badge repo) w kontenerze akcentu. */
@Composable
fun StatusPill(text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(scheme.primaryContainer)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onPrimaryContainer
        )
    }
}
