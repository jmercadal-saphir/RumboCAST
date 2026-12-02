package com.jmercadal.rumbo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Tema oscuro siempre: deslumbra menos y el naranja se ve bien a pleno sol. */
private val RumboColors = darkColorScheme(
    primary = Color(0xFFFF8A1F),
    onPrimary = Color(0xFF1A0E00),
    primaryContainer = Color(0xFF4A2600),
    onPrimaryContainer = Color(0xFFFFDCC2),
    secondary = Color(0xFF35C9D6),
    onSecondary = Color(0xFF00363B),
    secondaryContainer = Color(0xFF0D4A50),
    onSecondaryContainer = Color(0xFFB8F2F7),
    background = Color(0xFF0F1113),
    onBackground = Color(0xFFE8E8E8),
    surface = Color(0xFF171A1D),
    onSurface = Color(0xFFE8E8E8),
    surfaceVariant = Color(0xFF24282C),
    onSurfaceVariant = Color(0xFFB9BEC4),
    surfaceContainer = Color(0xFF1C2024),
    surfaceContainerHigh = Color(0xFF23272B),
    error = Color(0xFFFF5A52),
    onError = Color(0xFF1A0000),
)

@Composable
fun RumboTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = RumboColors, content = content)
}
