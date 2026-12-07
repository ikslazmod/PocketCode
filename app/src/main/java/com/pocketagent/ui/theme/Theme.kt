package com.pocketagent.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Tokeny per MOBILE-DESIGN.md: jeden akcent (terminal green), jeden ramp neutralny.
object Tokens {
    val AccentLight = Color(0xFF0D9373)   // green-700, kontrast na jasnym
    val AccentDark = Color(0xFF4ADE80)    // green-400, na ciemnym
    val Error = Color(0xFFB3261E)
}

private val DarkColors = darkColorScheme(
    primary = Tokens.AccentDark,
    onPrimary = Color(0xFF052E16),
    secondary = Color(0xFF1F2937),
    onSecondary = Color(0xFFF9FAFB),
    background = Color(0xFF0B0F14),
    onBackground = Color(0xFFF9FAFB),
    surface = Color(0xFF111827),
    onSurface = Color(0xFFF9FAFB),
    surfaceVariant = Color(0xFF1F2937),
    onSurfaceVariant = Color(0xFF9CA3AF),
    error = Tokens.Error
)

private val LightColors = lightColorScheme(
    primary = Tokens.AccentLight,
    onPrimary = Color.White,
    secondary = Color(0xFFE5E7EB),
    onSecondary = Color(0xFF111827),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF111827),
    surface = Color.White,
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFF3F4F6),
    onSurfaceVariant = Color(0xFF6B7280),
    error = Tokens.Error
)

@Composable
fun PocketAgentTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
